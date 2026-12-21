package com.ssafy.bangboda.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ssafy.bangboda.serviceImpl.VisitPhotoService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/visits/{visitId}/photos")
@RequiredArgsConstructor
public class VisitPhotoController {
    private final VisitPhotoService photos;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public UploadedPhoto upload(@AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId, @RequestParam("file") MultipartFile file,
            @RequestParam(name = "aiConsent", defaultValue = "false") boolean aiConsent) {
        var photo = photos.upload(memberId, visitId, file, aiConsent);
        return new UploadedPhoto(photo.id(),
                "/api/visits/" + visitId + "/photos/" + photo.id(), photo.aiConsent());
    }

    @GetMapping("/{photoId}")
    public ResponseEntity<byte[]> read(@AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId, @PathVariable("photoId") Long photoId) {
        var photo = photos.read(memberId, visitId, photoId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(photo.mimeType())).body(photo.bytes());
    }

    @DeleteMapping("/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long memberId,
            @PathVariable("visitId") Long visitId, @PathVariable("photoId") Long photoId) {
        photos.delete(memberId, visitId, photoId);
    }

    public record UploadedPhoto(Long id, String url, boolean aiConsent) {}
}
