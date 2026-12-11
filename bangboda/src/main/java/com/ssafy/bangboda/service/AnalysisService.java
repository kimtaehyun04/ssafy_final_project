package com.ssafy.bangboda.service;

import com.ssafy.bangboda.model.AiAnalysis;

public interface AnalysisService {

    Long requestAnalysis(Long visitId, Long memberId);

    AiAnalysis getAnalysis(Long analysisId, Long memberId);
}