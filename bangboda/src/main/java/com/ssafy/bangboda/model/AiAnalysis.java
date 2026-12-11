package com.ssafy.bangboda.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AiAnalysis {

    private Long id;
    private Long visitId;
    private String status;
    private String inputSnapshot;
    private String originalResult;
    private String errorMessage;
}