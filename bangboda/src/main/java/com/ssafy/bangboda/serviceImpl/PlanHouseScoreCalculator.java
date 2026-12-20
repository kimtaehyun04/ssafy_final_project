package com.ssafy.bangboda.serviceImpl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.ssafy.bangboda.common.VisitItemScore;

public final class PlanHouseScoreCalculator {

    public static final int PROVISIONAL_THRESHOLD = 60;

    private static final int SCALE = 8;

    public Evaluation evaluate(
            long planHouseId,
            boolean hasVisit,
            List<ChecklistItem> checklist,
            Map<Category, Integer> weights
    ) {
        if (!hasVisit) {
            return new Evaluation(planHouseId, null, null, Map.of(), false);
        }

        var points = new EnumMap<Category, Integer>(Category.class);
        var scoredCounts = new EnumMap<Category, Integer>(Category.class);

        int total = 0;
        int checked = 0;

        for (ChecklistItem item : checklist) {
            if (item.infoOnly()) {
                continue;
            }

            total++;
            if (item.observation() != null) {
                checked++;
            }

            Integer score = VisitItemScore.resolve(
                    item.confirmedScore(), item.aiScore(), item.observation()
            );
            if (score != null) {
                // Convert each 1–5 score to 0–100 before averaging.
                points.merge(item.category(), (score - 1) * 25, Integer::sum);
                scoredCounts.merge(item.category(), 1, Integer::sum);
            }
        }

        var categoryScores = new EnumMap<Category, BigDecimal>(Category.class);
        for (var entry : points.entrySet()) {
            Category category = entry.getKey();
            categoryScores.put(
                    category,
                    divide(BigDecimal.valueOf(entry.getValue()), scoredCounts.get(category))
            );
        }

        BigDecimal fillRate = total == 0
                ? BigDecimal.ZERO
                : divide(BigDecimal.valueOf(checked * 100L), total);

        // Check the threshold before rounding the percentage for display.
        boolean provisional = total == 0
                || checked * 100L < (long) PROVISIONAL_THRESHOLD * total;

        return new Evaluation(
                planHouseId,
                weightedAverage(categoryScores, weights),
                fillRate,
                Map.copyOf(categoryScores),
                provisional
        );
    }

    public List<RankedEvaluation> rank(
            List<Evaluation> evaluations,
            Map<Category, Integer> weights
    ) {
        List<Integer> weightLevels = weights.values().stream()
                .filter(weight -> weight > 0)
                .distinct()
                .sorted(Comparator.reverseOrder())
                .toList();

        var ranked = evaluations.stream()
                .filter(this::canRank)
                .sorted((left, right) -> compareRanked(left, right, weights, weightLevels))
                .toList();

        var result = new ArrayList<RankedEvaluation>();
        for (int index = 0; index < ranked.size(); index++) {
            result.add(new RankedEvaluation(ranked.get(index), index + 1));
        }

        evaluations.stream()
                .filter(evaluation -> !canRank(evaluation))
                .sorted(Comparator.comparingLong(Evaluation::planHouseId))
                .forEach(evaluation -> result.add(new RankedEvaluation(evaluation, null)));

        return List.copyOf(result);
    }

    private boolean canRank(Evaluation evaluation) {
        return !evaluation.provisional() && evaluation.totalScore() != null;
    }

    private int compareRanked(
            Evaluation left,
            Evaluation right,
            Map<Category, Integer> weights,
            List<Integer> weightLevels
    ) {
        int order = right.totalScore().compareTo(left.totalScore());
        if (order != 0) {
            return order;
        }

        for (int weight : weightLevels) {
            BigDecimal leftScore = averageAtWeight(left, weights, weight);
            BigDecimal rightScore = averageAtWeight(right, weights, weight);

            order = Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder())
                    .compare(leftScore, rightScore);
            if (order != 0) {
                return order;
            }
        }

        order = right.fillRate().compareTo(left.fillRate());
        if (order != 0) {
            return order;
        }

        return Long.compare(left.planHouseId(), right.planHouseId());
    }

    private BigDecimal averageAtWeight(
            Evaluation evaluation,
            Map<Category, Integer> weights,
            int targetWeight
    ) {
        BigDecimal sum = BigDecimal.ZERO;
        int count = 0;

        for (var entry : evaluation.categoryScores().entrySet()) {
            int weight = weights.getOrDefault(entry.getKey(), 0);
            if (weight == targetWeight) {
                sum = sum.add(entry.getValue());
                count++;
            }
        }

        return count == 0 ? null : divide(sum, count);
    }

    private BigDecimal weightedAverage(
            Map<Category, BigDecimal> categoryScores,
            Map<Category, Integer> weights
    ) {
        BigDecimal sum = BigDecimal.ZERO;
        int weightSum = 0;

        for (var entry : categoryScores.entrySet()) {
            int weight = weights.getOrDefault(entry.getKey(), 0);
            sum = sum.add(entry.getValue().multiply(BigDecimal.valueOf(weight)));
            weightSum += weight;
        }

        return weightSum == 0 ? null : divide(sum, weightSum);
    }

    private BigDecimal divide(BigDecimal value, int divisor) {
        return value.divide(BigDecimal.valueOf(divisor), SCALE, RoundingMode.HALF_UP);
    }

    public enum Category {
        COST, TRANSIT, NOISE, LIGHT, FACILITY
    }

    public record ChecklistItem(
            Category category,
            String observation,
            Integer confirmedScore,
            Integer aiScore,
            boolean infoOnly
    ) {}

    public record Evaluation(
            long planHouseId,
            BigDecimal totalScore,
            BigDecimal fillRate,
            Map<Category, BigDecimal> categoryScores,
            boolean provisional
    ) {}

    public record RankedEvaluation(Evaluation evaluation, Integer rank) {}
}