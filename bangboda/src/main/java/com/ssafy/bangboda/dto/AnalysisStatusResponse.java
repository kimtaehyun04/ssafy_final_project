package com.ssafy.bangboda.dto;

import tools.jackson.databind.JsonNode;

public record AnalysisStatusResponse(
        Long id,
        Long visitId,
        String status,
        String memo,
        JsonNode items,
        JsonNode tips,
        JsonNode photoFindings,
        String errorMessage
) {}
