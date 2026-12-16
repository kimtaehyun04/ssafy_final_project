package com.ssafy.bangboda.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.bangboda.dto.VisitResponse.AnalysisSummary;
import com.ssafy.bangboda.dto.VisitResponse.PhotoSummary;
import com.ssafy.bangboda.model.Visit;

@Mapper
public interface VisitDao {

    PlanHouseContext findPlanHouseContext(
            @Param("planHouseId") Long planHouseId,
            @Param("memberId") Long memberId
    );

    boolean planHouseExists(@Param("planHouseId") Long planHouseId);

    boolean visitExists(@Param("visitId") Long visitId);

    List<PhotoSummary> findPhotos(@Param("visitId") Long visitId);

    AnalysisSummary findLatestAnalysis(@Param("visitId") Long visitId);

    int insert(Visit visit);

    Visit findOwnedById(
            @Param("visitId") Long visitId,
            @Param("memberId") Long memberId
    );

    Visit lockOwnedById(@Param("visitId") Long visitId, @Param("memberId") Long memberId);

    int update(Visit visit);

    String findLatestCompletedSnapshot(@Param("visitId") Long visitId);

    int unlinkReviews(@Param("visitId") Long visitId);

    int deleteAnalyses(@Param("visitId") Long visitId);

    int deletePhotos(@Param("visitId") Long visitId);

    int delete(@Param("visitId") Long visitId);

    record PlanHouseContext(Long planHouseId, boolean withPet) {}
}