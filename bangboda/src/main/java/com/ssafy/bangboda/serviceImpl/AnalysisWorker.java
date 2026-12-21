package com.ssafy.bangboda.serviceImpl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import com.ssafy.bangboda.client.AiAnalysisClient;
import com.ssafy.bangboda.client.AiAnalysisClient.AnalyzeRequest;
import com.ssafy.bangboda.client.AiAnalysisClient.AnalysisSnapshot;
import com.ssafy.bangboda.client.AiAnalysisClient.PhotoFinding;
import com.ssafy.bangboda.client.AiAnalysisClient.AnalyzedItem;
import com.ssafy.bangboda.dao.AiAnalysisDao;

import tools.jackson.databind.ObjectMapper;

@Component
public class AnalysisWorker {

    private static final Logger log =
            LoggerFactory.getLogger(AnalysisWorker.class);

    private final AiAnalysisDao dao;
    private final VisitPhotoService photos;
    private final AiAnalysisClient aiAnalysisClient;
    private final ObjectMapper objectMapper;

    public AnalysisWorker(
            AiAnalysisDao dao,
            VisitPhotoService photos,
            AiAnalysisClient aiAnalysisClient,
            ObjectMapper objectMapper
    ) {
        this.dao = dao;
        this.photos = photos;
        this.aiAnalysisClient = aiAnalysisClient;
        this.objectMapper = objectMapper;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void run(AnalysisRequestedEvent event) {
        Long analysisId = event.analysisId();

        if (dao.markRunning(analysisId) != 1) {
            return;
        }

        try {
            var analysis = dao.findAnalysisById(analysisId);
            if (analysis == null) {
                throw new IllegalStateException("분석 기록을 찾을 수 없습니다.");
            }

            var snapshot = objectMapper.readValue(analysis.getInputSnapshot(), AnalysisSnapshot.class);
            var request = new AnalyzeRequest(snapshot.checklist(), snapshot.memo(),
                    photos.loadForAnalysis(analysis.getVisitId(), snapshot.photoIds()));
            var response = aiAnalysisClient.analyze(request);
            if (response == null || response.items() == null || response.tips() == null) {
                throw new IllegalStateException("AI 분석 응답 형식이 잘못됐습니다.");
            }

            var items = response.items().stream()
                    .map(item -> toStoredItem(item, request.memo()))
                    .toList();
            var result = new StoredResult(items, response.tips(),
                    response.photoFindings() == null ? List.of() : response.photoFindings());

            if (dao.completeAnalysis(analysisId, objectMapper.writeValueAsString(result)) != 1) {
                throw new IllegalStateException("분석 결과를 완료 상태로 저장하지 못했습니다.");
            }
        } catch (RestClientResponseException e) {
            dao.failAnalysis(
                    analysisId,
                    "AI 분석 서버 오류가 발생했습니다. (HTTP " + e.getStatusCode().value() + ")"
            );
        } catch (ResourceAccessException e) {
            dao.failAnalysis(analysisId, "AI 분석 서버에 연결하지 못했거나 응답이 지연됐습니다.");
        } catch (RuntimeException e) {
            log.error("AI 분석 처리 실패. analysisId={}, errorType={}",
                    analysisId, e.getClass().getSimpleName());
            dao.failAnalysis(analysisId, "AI 분석 결과를 처리하지 못했습니다.");
        }
    }

    private StoredItem toStoredItem(AnalyzedItem item, String memo) {
        String quote = item.evidenceQuote();
        Evidence evidence = null;

        if (quote != null && !quote.isBlank() && memo != null) {
            int start = memo.indexOf(quote);
            if (start >= 0) {
                evidence = new Evidence(quote, start, start + quote.length());
            }
        }

        return new StoredItem(
                item.key(), item.aiScore(), quote, item.evidenceType(),
                item.note(), item.mismatch(), evidence
        );
    }

    public record AnalysisRequestedEvent(Long analysisId) {}

    private record StoredResult(List<StoredItem> items, List<String> tips, List<PhotoFinding> photoFindings) {}

    private record StoredItem(
            String key,
            Integer aiScore,
            String evidenceQuote,
            String evidenceType,
            String note,
            boolean mismatch,
            Evidence evidence
    ) {}

    private record Evidence(String quote, int start, int end) {}
}
