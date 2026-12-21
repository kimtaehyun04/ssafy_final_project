package com.ssafy.bangboda.dto;

import java.util.List;

public record HouseReviewsResponse(List<Conflict> conflicts, List<Item> items) {
    public record Conflict(String itemKey, String itemName, List<Integer> scores) {}
    public record Rating(String itemKey, String itemName, int score) {}
    public record Item(Long id, String visitedMonth, boolean onSite, List<Rating> ratings,
                       String comment, boolean mine) {}
}
