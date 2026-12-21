package com.ssafy.bangboda.serviceImpl;

import java.util.ArrayList;
import java.util.Objects;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ssafy.bangboda.client.AiAnalysisClient.AnalysisSnapshot;
import com.ssafy.bangboda.client.AiAnalysisClient.ChecklistItem;
import com.ssafy.bangboda.dao.AiAnalysisDao;
import com.ssafy.bangboda.model.AiAnalysis;
import com.ssafy.bangboda.service.AnalysisService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class AnalysisServiceImpl implements AnalysisService {

    private final AiAnalysisDao dao;
    private final VisitPhotoService photos;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public AnalysisServiceImpl(
            AiAnalysisDao dao,
            VisitPhotoService photos,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.dao = dao;
        this.photos = photos;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public Long requestAnalysis(Long visitId, Long memberId) {
        var visit = dao.findVisitForUpdate(visitId);
        if (visit == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "VISIT_NOT_FOUND");
        }

        var ownerId = (Number) visit.get("memberId");
        if (ownerId == null || !Objects.equals(memberId, ownerId.longValue())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "FORBIDDEN");
        }

        if (dao.findActiveAnalysisId(visitId) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ANALYSIS_IN_PROGRESS");
        }

        var request = createSnapshot(
                visitId,
                (String) visit.get("checklist"),
                (String) visit.get("memo")
        );

        var analysis = new AiAnalysis();
        analysis.setVisitId(visitId);
        analysis.setInputSnapshot(objectMapper.writeValueAsString(request));

        if (dao.insertAnalysis(analysis) != 1 || analysis.getId() == null) {
            throw new IllegalStateException("분석 요청을 저장하지 못했습니다.");
        }

        eventPublisher.publishEvent(
                new AnalysisWorker.AnalysisRequestedEvent(analysis.getId())
        );
        return analysis.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public AiAnalysis getAnalysis(Long analysisId, Long memberId) {
        var analysis = dao.findAnalysisById(analysisId);
        if (analysis == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ANALYSIS_NOT_FOUND");
        }

        var ownerId = dao.findVisitOwnerId(analysis.getVisitId());
        if (ownerId == null || !Objects.equals(memberId, ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "FORBIDDEN");
        }

        return analysis;
    }

    private AnalysisSnapshot createSnapshot(Long visitId, String checklistJson, String memo) {
        JsonNode checklist = objectMapper.readTree(checklistJson);
        if (checklist == null || !checklist.isArray()) {
            throw new IllegalStateException("저장된 방문 체크리스트 형식이 잘못됐습니다.");
        }

        var items = new ArrayList<ChecklistItem>();
        for (JsonNode item : checklist) {
            items.add(new ChecklistItem(
                    requiredText(item, "key"),
                    requiredText(item, "name"),
                    requiredText(item, "category"),
                    item.path("observation").asText(null)
            ));
        }

        return new AnalysisSnapshot(items, memo == null ? "" : memo, photos.consentedIds(visitId));
    }

    private String requiredText(JsonNode item, String field) {
        String value = item.path(field).asText(null);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "저장된 방문 체크리스트에 " + field + " 값이 없습니다."
            );
        }
        return value;
    }
}
