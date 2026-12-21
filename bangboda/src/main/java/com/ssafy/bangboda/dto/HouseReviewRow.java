package com.ssafy.bangboda.dto;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HouseReviewRow {
    private Long id;
    private Long memberId;
    private LocalDate visitedOn;
    private String publishedRatings;
    private String content;
    private boolean writtenNearProperty;
}
