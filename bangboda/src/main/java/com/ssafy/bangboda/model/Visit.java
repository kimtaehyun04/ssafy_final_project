package com.ssafy.bangboda.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Visit {

    private Long id;
    private Long planHouseId;
    private Long houseId;
    private String houseTitle;
    private Long planId;
    private String planName;
    private LocalDate visitedOn;
    private String checklist;
    private String memo;
    private boolean nearProperty;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}