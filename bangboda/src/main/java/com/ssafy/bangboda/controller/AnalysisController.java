package com.ssafy.bangboda.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ssafy.bangboda.dto.AnalysisAcceptedResponse;
import com.ssafy.bangboda.dto.AnalysisStatusResponse;
import com.ssafy.bangboda.dto.ErrorResponse;
import com.ssafy.bangboda.service.AnalysisService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

import com.ssafy.bangboda.service.VisitService;

import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@RestController
@RequestMapping("/api")
public class AnalysisController {

	private final AnalysisService analysisService;
	private final VisitService visitService;
	private final ObjectMapper objectMapper;

	public AnalysisController(
	        AnalysisService analysisService,
	        VisitService visitService,
	        ObjectMapper objectMapper
	) {
	    this.analysisService = analysisService;
	    this.visitService = visitService;
	    this.objectMapper = objectMapper;
	}

    @PostMapping("/visits/{visitId}/analyses")
    public ResponseEntity<AnalysisAcceptedResponse> requestAnalysis(
            @PathVariable("visitId") Long visitId,
            @AuthenticationPrincipal Long memberId
    ) {
        Long analysisId = analysisService.requestAnalysis(visitId, memberId);

        return ResponseEntity.accepted()
                .body(new AnalysisAcceptedResponse(analysisId, "PENDING"));
    }

    @GetMapping("/analyses/{analysisId}")
    public AnalysisStatusResponse getAnalysis(
            @PathVariable("analysisId") Long analysisId,
            @AuthenticationPrincipal Long memberId
    ) {
        var analysis = analysisService.getAnalysis(analysisId, memberId);

        JsonNode items = objectMapper.createArrayNode();
        JsonNode tips = objectMapper.createArrayNode();
        JsonNode photoFindings = objectMapper.createArrayNode();
        String memo = null;

        if ("COMPLETED".equals(analysis.getStatus())) {
            JsonNode result = objectMapper.readTree(analysis.getOriginalResult());
            JsonNode snapshot = objectMapper.readTree(analysis.getInputSnapshot());
            var visit = visitService.get(memberId, analysis.getVisitId());

            items = mergeScores(result.path("items"), visit.checklist());
            tips = result.get("tips");
            if (result.path("photoFindings").isArray()) photoFindings = result.get("photoFindings");
            memo = snapshot.path("memo").asText("");
        }

        return new AnalysisStatusResponse(
                analysis.getId(),
                analysis.getVisitId(),
                analysis.getStatus(),
                memo,
                items,
                tips,
                photoFindings,
                analysis.getErrorMessage()
        );
    }
    
    private ArrayNode mergeScores(JsonNode aiItems, JsonNode checklist) {
        Map<String, JsonNode> checklistByKey = new HashMap<>();
        for (JsonNode item : checklist) {
            checklistByKey.put(item.path("key").asText(), item);
        }

        ArrayNode responseItems = objectMapper.createArrayNode();

        for (JsonNode aiItem : aiItems) {
            ObjectNode responseItem = ((ObjectNode) aiItem).deepCopy();

            String key = aiItem.path("key").asText();
            JsonNode currentItem = checklistByKey.get(key);

            Integer confirmedScore = currentItem == null
                    ? null
                    : readScore(currentItem.path("confirmedScore"));
            Integer aiScore = readScore(aiItem.path("aiScore"));
            String observation = currentItem == null
                    ? null
                    : currentItem.path("observation").asText(null);

            Integer finalScore = confirmedScore;
            if (finalScore == null) {
                finalScore = aiScore != null ? aiScore : observationScore(observation);
            }

            if (currentItem != null) {
                responseItem.put("name", currentItem.path("name").asText(null));
                responseItem.put("category", currentItem.path("category").asText(null));
            }

            responseItem.put("observation", observation);
            responseItem.put("confirmedScore", confirmedScore);
            responseItem.put("finalScore", finalScore);
            responseItems.add(responseItem);
        }

        return responseItems;
    }

    private Integer readScore(JsonNode node) {
        return node.isIntegralNumber() && node.canConvertToInt() ? node.asInt() : null;
    }

    private Integer observationScore(String observation) {
        if (observation == null) {
            return null;
        }

        return switch (observation) {
            case "GOOD" -> 4;
            case "SO_SO" -> 3;
            case "BAD" -> 1;
            default -> null;
        };
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleAnalysisError(
            ResponseStatusException e
    ) {
        String code = e.getReason();
        String message = switch (code == null ? "" : code) {
            case "VISIT_NOT_FOUND" -> "방문 기록을 찾을 수 없습니다.";
            case "ANALYSIS_NOT_FOUND" -> "분석 기록을 찾을 수 없습니다.";
            case "FORBIDDEN" -> "이 기록에 접근할 권한이 없습니다.";
            case "ANALYSIS_IN_PROGRESS" -> "이미 분석이 진행 중입니다.";
            default -> "분석 요청을 처리하지 못했습니다.";
        };

        if (code == null) {
            code = HttpStatus.valueOf(e.getStatusCode().value()).name();
        }

        return ResponseEntity.status(e.getStatusCode())
                .body(new ErrorResponse(code, message));
    }
}
