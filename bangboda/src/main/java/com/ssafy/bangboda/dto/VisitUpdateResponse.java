package com.ssafy.bangboda.dto;

import java.time.LocalDateTime;

public record VisitUpdateResponse(LocalDateTime updatedAt, boolean needsReanalysis) {}
