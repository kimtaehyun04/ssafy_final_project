package com.ssafy.bangboda.dto;

import java.time.LocalDate;
import java.util.List;

public record ReviewVisitListResponse(Counts counts, List<Item> items) {
    public record Counts(long all, long publicCount, long privateCount, long unavailable) {
        @com.fasterxml.jackson.annotation.JsonProperty("public")
        public long publicCount() { return publicCount; }

        @com.fasterxml.jackson.annotation.JsonProperty("private")
        public long privateCount() { return privateCount; }
    }

    public record House(Long id, String label, String title, Long deposit, Long monthlyRent) {}
    public record PublicReview(Long id, List<String> publishedKeys, String comment) {}
    public record PublishableItem(String key, String name, int score) {}
    public record Item(Long visitId, House house, String planName, LocalDate visitedOn,
                       String analysisStatus, int fillRate, String reviewState,
                       PublicReview review, List<PublishableItem> publishableItems) {}
}
