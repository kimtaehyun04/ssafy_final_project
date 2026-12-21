package com.ssafy.bangboda.dto;

import java.util.List;

public record UpdateReviewRequest(List<String> publishedKeys, String comment) {}
