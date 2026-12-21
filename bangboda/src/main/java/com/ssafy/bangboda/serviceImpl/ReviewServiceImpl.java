package com.ssafy.bangboda.serviceImpl;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.TreeMap;
import com.ssafy.bangboda.common.ChecklistDefinition;
import com.ssafy.bangboda.dao.HouseDao;
import com.ssafy.bangboda.dto.HouseReviewRow;
import com.ssafy.bangboda.dto.HouseReviewsResponse;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.common.VisitItemScore;
import com.ssafy.bangboda.dao.ReviewDao;
import com.ssafy.bangboda.dto.PublishReviewRequest;
import com.ssafy.bangboda.dto.ReviewIdResponse;
import com.ssafy.bangboda.dto.ReviewVisitListResponse;
import com.ssafy.bangboda.dto.ReviewVisitListResponse.*;
import com.ssafy.bangboda.dto.ReviewVisitRow;
import com.ssafy.bangboda.dto.UpdateReviewRequest;
import com.ssafy.bangboda.model.Review;
import com.ssafy.bangboda.service.ReviewService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {
    private static final Set<String> FILTERS = Set.of("ALL", "PUBLIC", "PRIVATE", "UNAVAILABLE");
    private static final int CONFLICT_SCORE_GAP = 2;
    private final ReviewDao reviewDao;
    private final HouseDao houseDao;

    @Override
    @Transactional(readOnly = true)
    public HouseReviewsResponse getHouseReviews(Long houseId, Long memberId, String sort) {
        if (!"LATEST".equals(sort) && !"ON_SITE".equals(sort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "후기 정렬을 확인해 주세요.");
        }
        if (!houseDao.existsById(houseId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "HOUSE_NOT_FOUND", "매물을 찾을 수 없어요.");
        }

        Map<String, IntSummaryStatistics> scoresByKey = new TreeMap<>();
        List<HouseReviewsResponse.Item> items = new ArrayList<>();
        for (HouseReviewRow row : reviewDao.findPublicByHouseId(houseId, "ON_SITE".equals(sort))) {
            List<HouseReviewsResponse.Rating> ratings = new ArrayList<>();
            JsonNode stored = objectMapper.readTree(row.getPublishedRatings());
            for (String key : stored.propertyNames()) {
                Integer score = integer(stored.path(key));
                if (score == null || score < 1 || score > 5) continue;

                ratings.add(new HouseReviewsResponse.Rating(key, ChecklistDefinition.nameFor(key), score));
                scoresByKey.computeIfAbsent(key, ignored -> new IntSummaryStatistics()).accept(score);
            }

            items.add(new HouseReviewsResponse.Item(
                    row.getId(), YearMonth.from(row.getVisitedOn()).toString(),
                    row.isWrittenNearProperty(), ratings, row.getContent(),
                    memberId != null && memberId.equals(row.getMemberId())));
        }

        List<HouseReviewsResponse.Conflict> conflicts = new ArrayList<>();
        for (var entry : scoresByKey.entrySet()) {
            var scores = entry.getValue();
            if (scores.getCount() >= 2 && scores.getMax() - scores.getMin() >= CONFLICT_SCORE_GAP) {
                String key = entry.getKey();
                conflicts.add(new HouseReviewsResponse.Conflict(
                        key, ChecklistDefinition.nameFor(key), List.of(scores.getMin(), scores.getMax())));
            }
        }
        return new HouseReviewsResponse(conflicts, items);
    }
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public ReviewVisitListResponse list(Long memberId, String filter) {
        if (!FILTERS.contains(filter)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FILTER", "후기 필터를 확인해 주세요.");
        }

        var rows = reviewDao.findVisits(memberId);
        var counts = new HashMap<String, Long>();
        var items = new ArrayList<Item>();
        for (ReviewVisitRow row : rows) {
            String state = row.getReviewId() != null ? "PUBLIC"
                    : row.getCompletedId() != null ? "PRIVATE" : "UNAVAILABLE";
            counts.merge(state, 1L, Long::sum);
            if (!"ALL".equals(filter) && !state.equals(filter)) continue;

            var house = new House(row.getHouseId(), row.getLabel(), row.getHouseTitle(),
                    row.getDeposit(), row.getMonthlyRent());
            PublicReview review = null;
            if (row.getReviewId() != null) {
                List<String> keys = new ArrayList<>();
                objectMapper.readTree(row.getPublishedRatings()).propertyNames().forEach(keys::add);
                review = new PublicReview(row.getReviewId(), keys, row.getComment());
            }
            items.add(new Item(row.getVisitId(), house, row.getPlanName(), row.getVisitedOn(),
                    row.getAnalysisStatus(), fillRate(row), state, review, publishableItems(row)));
        }
        return new ReviewVisitListResponse(new Counts(rows.size(), counts.getOrDefault("PUBLIC", 0L),
                counts.getOrDefault("PRIVATE", 0L), counts.getOrDefault("UNAVAILABLE", 0L)), items);
    }

    @Override
    @Transactional
    public ReviewIdResponse publish(Long memberId, PublishReviewRequest request) {
        if (request.visitId() == null || request.visitId() <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_VISIT_ID", "방문 기록을 선택해 주세요.");
        }
        ReviewVisitRow row = requireVisit(memberId, request.visitId());
        if (row.getReviewId() != null) throw reviewExists();

        var review = new Review();
        review.setMemberId(memberId);
        review.setHouseId(row.getHouseId());
        review.setVisitId(row.getVisitId());
        review.setVisitedOn(row.getVisitedOn());
        review.setWrittenNearProperty(row.isNearProperty());
        applySettings(review, row, request.publishedKeys(), request.comment());
        try {
            reviewDao.insert(review);
        } catch (DuplicateKeyException ex) {
            throw reviewExists();
        }
        return new ReviewIdResponse(review.getId());
    }

    @Override
    @Transactional
    public ReviewIdResponse update(Long memberId, Long reviewId, UpdateReviewRequest request) {
        Review review = reviewDao.findOwned(memberId, reviewId);
        if (review == null) throw reviewNotFound();
        if (review.getVisitId() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "VISIT_UNAVAILABLE", "연결된 방문 기록이 없어요.");
        }

        ReviewVisitRow row = requireVisit(memberId, review.getVisitId());
        applySettings(review, row, request.publishedKeys(), request.comment());
        if (reviewDao.update(review) == 0) throw reviewNotFound();
        return new ReviewIdResponse(reviewId);
    }

    @Override
    @Transactional
    public void unpublish(Long memberId, Long reviewId) {
        if (reviewDao.delete(memberId, reviewId) == 0) throw reviewNotFound();
    }

    private void applySettings(Review review, ReviewVisitRow row, List<String> keys, String comment) {
        if (row.getCompletedId() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "ANALYSIS_NOT_COMPLETED", "AI 정리를 먼저 완료해 주세요.");
        }
        if (comment != null && comment.codePointCount(0, comment.length()) > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COMMENT", "코멘트는 200자까지 입력할 수 있어요.");
        }
        if (keys == null || keys.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PUBLISHED_KEYS", "공개할 항목을 선택해 주세요.");
        }

        Map<String, Integer> available = new HashMap<>();
        for (PublishableItem item : publishableItems(row)) available.put(item.key(), item.score());

        Map<String, Integer> ratings = new LinkedHashMap<>();
        for (String key : keys) {
            Integer score = available.get(key);
            if (score == null || ratings.putIfAbsent(key, score) != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PUBLISHED_KEYS", "공개 가능한 항목을 중복 없이 선택해 주세요.");
            }
        }
        review.setPublishedRatings(objectMapper.writeValueAsString(ratings));
        review.setContent(comment == null || comment.isBlank() ? null : comment.strip());
    }

    private List<PublishableItem> publishableItems(ReviewVisitRow row) {
        if (row.getCompletedId() == null) return List.of();

        Map<String, Integer> aiScores = new HashMap<>();
        if (row.getOriginalResult() != null) {
            for (JsonNode item : objectMapper.readTree(row.getOriginalResult()).path("items")) {
                aiScores.put(item.path("key").asText(), integer(item.path("aiScore")));
            }
        }

        List<PublishableItem> items = new ArrayList<>();
        Integer walk = row.getStationWalkMin();
        if (walk != null && walk >= 0) {
            items.add(new PublishableItem("TRANSIT", "교통", transitScore(walk)));
        }
        for (JsonNode item : objectMapper.readTree(row.getChecklist())) {
            if (item.path("infoOnly").asBoolean(false) || "TRANSIT".equals(item.path("category").asText())) continue;

            String key = item.path("key").asText();
            Integer score = VisitItemScore.resolve(integer(item.path("confirmedScore")),
                    aiScores.get(key), item.path("observation").asText(null));
            if (score != null) items.add(new PublishableItem(key, item.path("name").asText(key), score));
        }
        return items;
    }

    // 후기 교통 점수의 임시 기준. 팀에서 확정한 구간에 맞춰 교체한다.
    private static int transitScore(int minutes) {
        if (minutes <= 5) return 5;
        if (minutes <= 10) return 4;
        if (minutes <= 15) return 3;
        if (minutes <= 20) return 2;
        return 1;
    }

    private int fillRate(ReviewVisitRow row) {
        int total = 0;
        int checked = 0;
        for (JsonNode item : objectMapper.readTree(row.getChecklist())) {
            if (item.path("infoOnly").asBoolean(false)) continue;
            total++;
            if (item.path("observation").asText(null) != null) checked++;
        }
        return total == 0 ? 0 : (int) (checked * 100L / total);
    }

    private static Integer integer(JsonNode value) {
        return value.isIntegralNumber() && value.canConvertToInt() ? value.intValue() : null;
    }

    private ReviewVisitRow requireVisit(Long memberId, Long visitId) {
        ReviewVisitRow row = reviewDao.findVisit(memberId, visitId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "VISIT_NOT_FOUND", "방문 기록을 찾을 수 없어요.");
        }
        return row;
    }

    private static ApiException reviewNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "REVIEW_NOT_FOUND", "후기를 찾을 수 없어요.");
    }

    private static ApiException reviewExists() {
        return new ApiException(HttpStatus.CONFLICT, "REVIEW_EXISTS", "이미 공개한 후기가 있어요.");
    }
}
