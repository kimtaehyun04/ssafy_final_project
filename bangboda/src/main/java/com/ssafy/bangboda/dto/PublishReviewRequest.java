package com.ssafy.bangboda.dto;

import java.util.List;

public record PublishReviewRequest(Long visitId, List<String> publishedKeys, String comment) {}
