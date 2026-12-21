package com.ssafy.bangboda.dto;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewVisitRow {
    private Long visitId;
    private Long houseId;
    private String houseTitle;
    private String label;
    private Long deposit;
    private Long monthlyRent;
    private Integer stationWalkMin;
    private String planName;
    private LocalDate visitedOn;
    private boolean nearProperty;
    private String checklist;
    private String analysisStatus;
    private Long completedId;
    private String originalResult;
    private Long reviewId;
    private String publishedRatings;
    private String comment;
}
