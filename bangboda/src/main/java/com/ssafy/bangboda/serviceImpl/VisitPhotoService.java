package com.ssafy.bangboda.serviceImpl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import com.ssafy.bangboda.client.AiAnalysisClient.PhotoInput;
import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.dao.AiAnalysisDao;
import com.ssafy.bangboda.dao.VisitPhotoDao;
import com.ssafy.bangboda.dao.VisitPhotoDao.Photo;
import com.ssafy.bangboda.dto.VisitResponse.PhotoSummary;

@Service
public class VisitPhotoService {
    private static final Logger log = LoggerFactory.getLogger(VisitPhotoService.class);
    private static final int MAX_PHOTOS = 4;
    private static final int MAX_BYTES = 3 * 1024 * 1024;
    private final VisitPhotoDao dao;
    private final AiAnalysisDao analyses;
    private final Path root;

    public VisitPhotoService(VisitPhotoDao dao, AiAnalysisDao analyses,
            @Value("${VISIT_PHOTO_DIR:./var/visit-photos}") String directory) {
        this.dao = dao;
        this.analyses = analyses;
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    @Transactional
    public PhotoSummary upload(Long memberId, Long visitId, MultipartFile file, boolean aiConsent) {
        lockOwnedVisit(memberId, visitId);
        if (dao.findAll(visitId).size() >= MAX_PHOTOS) {
            throw new ApiException(HttpStatus.CONFLICT, "PHOTO_LIMIT", "방문당 사진은 최대 4장입니다.");
        }
        if (file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHOTO", "사진은 3 MiB 이하여야 합니다.");
        }

        try {
            byte[] data = file.getBytes();
            String extension = extension(data);
            String key = UUID.randomUUID() + extension;
            Path path = pathFor(key);
            Files.createDirectories(root);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) removeFile(path);
                }
            });
            Files.write(path, data, java.nio.file.StandardOpenOption.CREATE_NEW);
            var photo = new Photo();
            photo.setVisitId(visitId);
            photo.setStorageKey(key);
            photo.setAiConsent(aiConsent);
            if (dao.insert(photo) != 1 || photo.getId() == null) {
                throw new IllegalStateException("사진 ID를 저장하지 못했습니다.");
            }
            return new PhotoSummary(photo.getId(), aiConsent);
        } catch (IOException error) {
            throw new UncheckedIOException("사진을 저장하지 못했습니다.", error);
        }
    }

    @Transactional
    public void delete(Long memberId, Long visitId, Long photoId) {
        lockOwnedVisit(memberId, visitId);
        Photo photo = findPhoto(visitId, photoId);
        dao.delete(visitId, photoId);
        removeAfterCommit(List.of(photo));
    }

    @Transactional
    public PhotoContent read(Long memberId, Long visitId, Long photoId) {
        lockOwnedVisit(memberId, visitId);
        return readContent(findPhoto(visitId, photoId));
    }

    private Photo findPhoto(Long visitId, Long photoId) {
        return dao.findAll(visitId).stream().filter(row -> row.getId().equals(photoId))
                .findFirst().orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND", "해당 방문의 사진을 찾을 수 없습니다."));
    }

    public List<Long> consentedIds(Long visitId) {
        return dao.findAll(visitId).stream().filter(Photo::isAiConsent).map(Photo::getId).toList();
    }

    public List<PhotoInput> loadForAnalysis(Long visitId, List<Long> photoIds) {
        if (photoIds == null || photoIds.isEmpty()) return List.of();
        return dao.findAll(visitId).stream()
                .filter(photo -> photo.isAiConsent() && photoIds.contains(photo.getId()))
                .map(this::readPhoto).toList();
    }

    public void removeFilesAfterVisitDelete(Long visitId) {
        removeAfterCommit(dao.findAll(visitId));
    }

    private void lockOwnedVisit(Long memberId, Long visitId) {
        var visit = analyses.findVisitForUpdate(visitId);
        if (visit == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "VISIT_NOT_FOUND", "방문 기록을 찾을 수 없습니다.");
        }
        Number owner = (Number) visit.get("memberId");
        if (owner == null || !Objects.equals(memberId, owner.longValue())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "내 방문 사진만 관리할 수 있습니다.");
        }
    }

    private PhotoInput readPhoto(Photo photo) {
        PhotoContent content = readContent(photo);
        return new PhotoInput(photo.getId().toString(), content.mimeType(),
                Base64.getEncoder().encodeToString(content.bytes()));
    }

    private PhotoContent readContent(Photo photo) {
        try {
            byte[] data = Files.readAllBytes(pathFor(photo.getStorageKey()));
            String mime = ".png".equals(extension(data)) ? "image/png" : "image/jpeg";
            return new PhotoContent(mime, data);
        } catch (IOException error) {
            throw new UncheckedIOException("분석할 사진 파일을 읽지 못했습니다.", error);
        }
    }

    public record PhotoContent(String mimeType, byte[] bytes) {}

    private Path pathFor(String key) {
        if (!key.matches("[0-9a-f-]{36}\\.(jpg|png)")) {
            throw new IllegalStateException("지원하지 않는 사진 저장 경로입니다.");
        }
        return root.resolve(key);
    }

    private static String extension(byte[] data) {
        if (data.length >= 3 && data[0] == (byte) 0xff && data[1] == (byte) 0xd8
                && data[2] == (byte) 0xff) return ".jpg";
        byte[] png = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        if (data.length >= png.length && java.util.Arrays.equals(data, 0, png.length, png, 0, png.length)) {
            return ".png";
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHOTO_TYPE", "JPEG 또는 PNG 사진을 올려 주세요.");
    }

    private void removeAfterCommit(List<Photo> photos) {
        var paths = photos.stream().map(Photo::getStorageKey).map(this::pathFor).toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                paths.forEach(VisitPhotoService.this::removeFile);
            }
        });
    }

    private void removeFile(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException error) {
            log.warn("방문 사진 파일 삭제 실패. file={}", path.getFileName());
        }
    }
}
