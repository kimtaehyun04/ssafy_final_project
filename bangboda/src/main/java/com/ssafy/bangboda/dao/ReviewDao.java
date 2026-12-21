package com.ssafy.bangboda.dao;

import java.util.List;
import com.ssafy.bangboda.dto.HouseReviewRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.ssafy.bangboda.dto.ReviewVisitRow;
import com.ssafy.bangboda.model.Review;

@Mapper
public interface ReviewDao {
    List<HouseReviewRow> findPublicByHouseId(@Param("houseId") Long houseId,
                                            @Param("onSiteFirst") boolean onSiteFirst);

    List<ReviewVisitRow> findVisits(@Param("memberId") Long memberId);
    ReviewVisitRow findVisit(@Param("memberId") Long memberId, @Param("visitId") Long visitId);
    Review findOwned(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);
    int insert(Review review);
    int update(Review review);
    int delete(@Param("memberId") Long memberId, @Param("reviewId") Long reviewId);
}
