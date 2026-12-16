package com.ssafy.bangboda.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import tools.jackson.databind.JsonNode;

public record VisitResponse(
        Long id,
        Long planHouseId,
        HouseSummary house,
        PlanSummary plan,
        LocalDate visitedOn,
        JsonNode checklist,
        int checkedCount,
        int totalCount,
        List<String> uncheckedNames,
        String memo,
        List<PhotoSummary> photos,
        AnalysisSummary latestAnalysis,
        boolean needsReanalysis,
        LocalDateTime updatedAt
) {
    public record HouseSummary(Long id, String label, String title) {}

    public record PlanSummary(Long id, String name) {}

    public record PhotoSummary(Long id, boolean aiConsent) {}

    public record AnalysisSummary(Long id, String status) {}
}
