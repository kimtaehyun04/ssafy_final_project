package com.ssafy.bangboda.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.ssafy.bangboda.model.AiAnalysis;
import java.util.Map;

@Mapper
public interface AiAnalysisDao {
	
	Map<String, Object> findVisitForUpdate(@Param("visitId") Long visitId);

	Long findActiveAnalysisId(@Param("visitId") Long visitId);

	Long findVisitOwnerId(@Param("visitId") Long visitId);

    int insertAnalysis(AiAnalysis analysis);

    AiAnalysis findAnalysisById(@Param("analysisId") Long analysisId);
    
    int markRunning(@Param("analysisId") Long analysisId);

    int completeAnalysis(
            @Param("analysisId") Long analysisId,
            @Param("originalResult") String originalResult
    );
    
    int failAnalysis(
            @Param("analysisId") Long analysisId,
            @Param("errorMessage") String errorMessage
    );
}