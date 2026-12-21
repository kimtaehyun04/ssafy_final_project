package com.ssafy.bangboda.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.ssafy.bangboda.dto.PublishReviewRequest;
import com.ssafy.bangboda.dto.ReviewIdResponse;
import com.ssafy.bangboda.dto.UpdateReviewRequest;
import com.ssafy.bangboda.service.ReviewService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping
    public ResponseEntity<ReviewIdResponse> publish(@AuthenticationPrincipal Long memberId,
                                                  @RequestBody PublishReviewRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewService.publish(memberId, request));
    }

    @PutMapping("/{reviewId}")
    public ReviewIdResponse update(@AuthenticationPrincipal Long memberId,
                                   @PathVariable Long reviewId, @RequestBody UpdateReviewRequest request) {
        return reviewService.update(memberId, reviewId, request);
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Void> unpublish(@AuthenticationPrincipal Long memberId, @PathVariable Long reviewId) {
        reviewService.unpublish(memberId, reviewId);
        return ResponseEntity.noContent().build();
    }
}
