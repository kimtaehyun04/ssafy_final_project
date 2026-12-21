package com.ssafy.bangboda.model;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Review {
    private Long id;
    private Long memberId;
    private Long houseId;
    private Long visitId;
    private LocalDate visitedOn;
    private String publishedRatings;
    private String content;
    private boolean writtenNearProperty;
}
