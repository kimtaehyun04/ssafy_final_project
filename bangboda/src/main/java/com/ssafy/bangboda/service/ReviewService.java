package com.ssafy.bangboda.service;

import com.ssafy.bangboda.dto.HouseReviewsResponse;
import com.ssafy.bangboda.dto.PublishReviewRequest;
import com.ssafy.bangboda.dto.ReviewIdResponse;
import com.ssafy.bangboda.dto.ReviewVisitListResponse;
import com.ssafy.bangboda.dto.UpdateReviewRequest;

public interface ReviewService {
    HouseReviewsResponse getHouseReviews(Long houseId, Long memberId, String sort);

    ReviewVisitListResponse list(Long memberId, String filter);
    ReviewIdResponse publish(Long memberId, PublishReviewRequest request);
    ReviewIdResponse update(Long memberId, Long reviewId, UpdateReviewRequest request);
    void unpublish(Long memberId, Long reviewId);
}
