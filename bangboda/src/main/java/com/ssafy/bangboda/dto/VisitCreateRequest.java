package com.ssafy.bangboda.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record VisitCreateRequest(
        @NotNull Long planHouseId,
        @NotNull LocalDate visitedOn
) {}