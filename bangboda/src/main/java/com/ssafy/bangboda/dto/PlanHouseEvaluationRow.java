package com.ssafy.bangboda.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlanHouseEvaluationRow {

    private Long planHouseId;
    private LocalDateTime savedAt;

    private Long houseId;
    private String houseTitle;
    private Long deposit;
    private Long monthlyRent;
    private BigDecimal area;
    private Integer stationWalkMin;

    private Long visitId;
    private LocalDate visitedOn;
    private String checklist;
    private String memo;

    private Long latestAnalysisId;
    private String latestAnalysisStatus;

    private Long completedAnalysisId;
    private String completedInputSnapshot;
    private String completedOriginalResult;
}