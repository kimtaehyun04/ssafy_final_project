package com.ssafy.bangboda.client;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AiAnalysisClient {

    private final RestClient client;

    public AiAnalysisClient(
            RestClient.Builder builder,
            @Value("${ai.base-url}") String baseUrl
    ) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    public AnalyzeResponse analyze(AnalyzeRequest request) {
        return client.post()
                .uri("/ai/analyze")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(AnalyzeResponse.class);
    }

    public record AnalyzeRequest(List<ChecklistItem> checklist, String memo, List<PhotoInput> photos) {}

    public record PhotoInput(String photoId, String mimeType, String imageBase64) {}

    public record AnalysisSnapshot(List<ChecklistItem> checklist, String memo, List<Long> photoIds) {}

    public record ChecklistItem(
            String key, 
            String name, 
            String category, 
            String observation
    ) {}

    public record AnalyzeResponse(List<AnalyzedItem> items, List<String> tips,
                                  List<PhotoFinding> photoFindings) {}

    public record PhotoFinding(String photoId, String itemKey, String observation,
                               String memoQuote, boolean mismatch, String reason) {}

    public record AnalyzedItem(
            String key,
            Integer aiScore,
            String evidenceQuote,
            String evidenceType,
            String note,
            boolean mismatch
    ) {}
}
