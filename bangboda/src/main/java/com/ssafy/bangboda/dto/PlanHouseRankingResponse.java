package com.ssafy.bangboda.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlanHouseRankingResponse(int provisionalThreshold, List<Item> items) {

    public record Item(
            Long planHouseId,
            Integer rank,
            boolean provisional,
            House house,
            String stage,
            Integer totalScore,
            Integer fillRate,
            CategoryScores categoryScores,
            List<String> uncheckedNames,
            LatestVisit latestVisit,
            LatestAnalysis latestAnalysis,
            String nextAction
    ) {}

    public record House(
            Long id, String label, String title, Long deposit, Long monthlyRent,
            BigDecimal area, Integer stationWalkMin
    ) {}

    public record CategoryScores(
            Integer cost, Integer transit, Integer noise, Integer light, Integer facility
    ) {}

    public record LatestVisit(Long id, LocalDate visitedOn, int checked, int total) {}

    public record LatestAnalysis(Long id, String status, boolean needsReanalysis) {}
}
