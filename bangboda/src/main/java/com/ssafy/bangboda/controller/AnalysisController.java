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

@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final AnalysisService analysisService;
    private final ObjectMapper objectMapper;

    public AnalysisController(
            AnalysisService analysisService,
            ObjectMapper objectMapper
    ) {
        this.analysisService = analysisService;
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
        String memo = null;

        if ("COMPLETED".equals(analysis.getStatus())) {
            var result = objectMapper.readTree(analysis.getOriginalResult());
            var snapshot = objectMapper.readTree(analysis.getInputSnapshot());

            items = result.get("items");
            tips = result.get("tips");
            memo = snapshot.path("memo").asText("");
        }

        return new AnalysisStatusResponse(
                analysis.getId(),
                analysis.getVisitId(),
                analysis.getStatus(),
                memo,
                items,
                tips,
                analysis.getErrorMessage()
        );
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