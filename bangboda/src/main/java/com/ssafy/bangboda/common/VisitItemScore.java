package com.ssafy.bangboda.common;

public final class VisitItemScore {

    private VisitItemScore() {}

    public static Integer resolve(
            Integer confirmedScore,
            Integer aiScore,
            String observation
    ) {
        if (isValid(confirmedScore)) {
            return confirmedScore;
        }

        if (isValid(aiScore)) {
            return aiScore;
        }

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

    private static boolean isValid(Integer score) {
        return score != null && score >= 1 && score <= 5;
    }
}