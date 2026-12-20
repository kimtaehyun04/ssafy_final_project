package com.ssafy.bangboda.serviceImpl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ssafy.bangboda.dto.PlanResponse;
import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.dao.PlanDao;
import com.ssafy.bangboda.dto.PlanRequest;
import com.ssafy.bangboda.dto.RequiredConditions;
import com.ssafy.bangboda.dto.Weights;
import com.ssafy.bangboda.model.Plan;
import com.ssafy.bangboda.service.PlanService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper; // ⚠ com.fasterxml 아님! Boot 4는 tools.jackson

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import com.ssafy.bangboda.dto.PlanHouseEvaluationRow;
import com.ssafy.bangboda.dto.PlanHouseRankingResponse;
import com.ssafy.bangboda.serviceImpl.PlanHouseScoreCalculator.Category;
import com.ssafy.bangboda.serviceImpl.PlanHouseScoreCalculator.ChecklistItem;
import com.ssafy.bangboda.serviceImpl.PlanHouseScoreCalculator.Evaluation;
import com.ssafy.bangboda.serviceImpl.PlanHouseScoreCalculator.RankedEvaluation;

import tools.jackson.databind.JsonNode;
import java.util.List;
import com.ssafy.bangboda.dto.PlanListRow;
import com.ssafy.bangboda.dto.PlanSummaryResponse;

import com.ssafy.bangboda.dao.HouseDao;
import com.ssafy.bangboda.dao.PlanHouseDao;
import com.ssafy.bangboda.dto.SaveHouseResponse;
import com.ssafy.bangboda.model.PlanHouse;

import com.ssafy.bangboda.dto.HouseItem;
import com.ssafy.bangboda.dto.HouseSearchCondition;
import com.ssafy.bangboda.dto.PageResponse;
import com.ssafy.bangboda.service.HouseService;

@Service
@RequiredArgsConstructor
public class PlanServiceImpl implements PlanService {

	private final PlanDao planDao; // DB 일꾼
	private final ObjectMapper objectMapper; // 상자 ↔ JSON 글자 변환기 (스프링이 꽂아 줌)

	private final PlanHouseDao planHouseDao; // 담기 장부 일꾼
	private final HouseDao houseDao; // 매물 일꾼 (있는지 확인용)
	private final HouseService houseService; // #15: 매물 검색(#5)을 그대로 빌려 씀
	// #10 플랜 만들기

	@Override
	@Transactional
	public Long create(Long memberId, PlanRequest request) {
		validate(request); // 1. 검사 (틀리면 여기서 400 에러로 멈춤)
		Plan plan = toPlan(request); // 2. 주문서 → 재료 상자
		plan.setMemberId(memberId); // 주인은 프론트가 아니라 토큰에서 꺼낸 번호로!
		planDao.insert(plan); // 3. 저장 (useGeneratedKeys 덕분에 plan.id가 채워짐)
		return plan.getId(); // 새 번호 돌려주기 → { "id": 3 }
	}

	// #9 내 플랜 목록
	@Override
	public List<PlanSummaryResponse> getMyPlans(Long memberId) {
		List<PlanListRow> rows = planDao.findListByMemberId(memberId); // DB에서 목록 꺼내기
		List<PlanSummaryResponse> result = new ArrayList<>();
		for (PlanListRow row : rows) { // 한 줄씩 응답 모양으로 바꾸기
			RequiredConditions cond = objectMapper.readValue(row.getRequiredConditions(), RequiredConditions.class);
			result.add(new PlanSummaryResponse(row.getId(), row.getName(), Boolean.TRUE.equals(row.getWithPet()),
					makeSummary(cond, row), row.getHouseCount(), row.getVisitedCount(), row.getAnalyzedCount(), null,
					null)); // top, nextTodo는 나중에
		}
		return result;
	}

	// 요약 문구 만들기: 값이 있는 것만 " · "로 이어 붙임
	private String makeSummary(RequiredConditions c, PlanListRow row) {
		List<String> parts = new ArrayList<>();
		if (c.depositMax() != null)
			parts.add("보증금 " + c.depositMax() + " 이하");
		if (c.rentMax() != null)
			parts.add("월세 " + c.rentMax() + " 이하");
		if (row.getMoveInDate() != null)
			parts.add(row.getMoveInDate().getMonthValue() + "월 입주 예정");
		return String.join(" · ", parts); // ["보증금 1000 이하", "월세 70 이하"] → "보증금 1000 이하 · 월세 70 이하"
	}

	// #11 플랜 하나 보기
	@Override
	public PlanResponse getPlan(Long memberId, Long planId) {
		Plan plan = findMyPlan(memberId, planId); // 있나? 내 거 맞나? 확인 후 꺼내기

		// 재료 상자(Plan) → 응답 그릇(PlanResponse)
		return new PlanResponse(plan.getId(), plan.getName(), Boolean.TRUE.equals(plan.getWithPet()),
				plan.getMoveInDate(),
				// JSON 글자 → 상자 (create 때와 반대 방향)
				objectMapper.readValue(plan.getRequiredConditions(), RequiredConditions.class),
				objectMapper.readValue(plan.getWeights(), Weights.class), plan.getCreatedAt());
	}

	// #12 플랜 수정
	@Override
	@Transactional
	public void update(Long memberId, Long planId, PlanRequest request) {
		findMyPlan(memberId, planId); // 1. 내 플랜인지 확인
		validate(request); // 2. 검사 (만들기와 같은 규칙)
		Plan plan = toPlan(request); // 3. 주문서 → 재료 상자
		plan.setId(planId); // 어느 플랜을 고칠지 번호 붙이기 (XML의 WHERE id)
		planDao.update(plan); // 4. 저장
	}

	// #13 플랜 삭제
	@Override
	@Transactional
	public void delete(Long memberId, Long planId) {
		findMyPlan(memberId, planId); // 내 플랜인지 확인
		planDao.deleteById(planId); // 지우면 CASCADE로 담은 매물·방문 기록도 같이 삭제
	}

    private final PlanHouseScoreCalculator scoreCalculator = new PlanHouseScoreCalculator();

    @Override
    @Transactional(readOnly = true)
    public PlanHouseRankingResponse getHouseRankings(Long memberId, Long planId, String sort) {
        Plan plan = findMyPlan(memberId, planId);
        if (!"RECOMMEND".equals(sort) && !"RECENT".equals(sort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "정렬은 RECOMMEND 또는 RECENT만 사용할 수 있습니다.");
        }

        Weights savedWeights = objectMapper.readValue(plan.getWeights(), Weights.class);
        Map<Category, Integer> weights = Map.of(
                Category.COST, savedWeights.cost(),
                Category.TRANSIT, savedWeights.transit(),
                Category.NOISE, savedWeights.noise(),
                Category.LIGHT, savedWeights.light(),
                Category.FACILITY, savedWeights.facility()
        );

        List<PlanHouseEvaluationRow> rows = planHouseDao.findEvaluationRows(planId);
        var evaluations = new ArrayList<Evaluation>();
        var inputs = new HashMap<Long, RankingInput>();

        for (int index = 0; index < rows.size(); index++) {
            var row = rows.get(index);
            var input = readRankingInput(row, toLabel(index + 1));
            inputs.put(row.getPlanHouseId(), input);
            evaluations.add(scoreCalculator.evaluate(
                    row.getPlanHouseId(), row.getVisitId() != null, input.checklist(), weights
            ));
        }

        var ranked = scoreCalculator.rank(evaluations, weights);
        if ("RECENT".equals(sort)) {
            ranked = ranked.stream()
                    .sorted(Comparator.comparingLong(
                            (RankedEvaluation item) -> item.evaluation().planHouseId()
                    ).reversed())
                    .toList();
        }

        var items = ranked.stream()
                .map(item -> toRankingItem(item, inputs.get(item.evaluation().planHouseId())))
                .toList();
        return new PlanHouseRankingResponse(PlanHouseScoreCalculator.PROVISIONAL_THRESHOLD, items);
    }

    private RankingInput readRankingInput(PlanHouseEvaluationRow row, String label) {
        var checklist = new ArrayList<ChecklistItem>();
        var uncheckedNames = new ArrayList<String>();
        var observations = new HashMap<String, String>();
        var aiScores = new HashMap<String, Integer>();

        if (row.getCompletedOriginalResult() != null) {
            JsonNode result = objectMapper.readTree(row.getCompletedOriginalResult());
            for (JsonNode item : result.path("items")) {
                aiScores.put(item.path("key").asText(), readScore(item.path("aiScore")));
            }
        }

        int total = 0;
        if (row.getVisitId() != null) {
            for (JsonNode item : objectMapper.readTree(row.getChecklist())) {
                String key = item.path("key").asText();
                String observation = item.path("observation").asText(null);
                observations.put(key, observation);
                if (item.path("infoOnly").asBoolean(false)) {
                    continue;
                }

                total++;
                if (observation == null) {
                    uncheckedNames.add(item.path("name").asText(key));
                }
                checklist.add(new ChecklistItem(
                        Category.valueOf(item.path("category").asText()),
                        observation,
                        readScore(item.path("confirmedScore")),
                        aiScores.get(key),
                        false
                ));
            }
        }

        boolean needsReanalysis = rankingNeedsReanalysis(row, observations);
        return new RankingInput(row, label, checklist, uncheckedNames,
                total - uncheckedNames.size(), total, needsReanalysis);
    }

    private Integer readScore(JsonNode node) {
        return node.isIntegralNumber() && node.canConvertToInt() ? node.asInt() : null;
    }

    private boolean rankingNeedsReanalysis(PlanHouseEvaluationRow row, Map<String, String> observations) {
        if (row.getCompletedInputSnapshot() == null) {
            return false;
        }

        var snapshot = objectMapper.readTree(row.getCompletedInputSnapshot());
        if (!Objects.requireNonNullElse(row.getMemo(), "").equals(snapshot.path("memo").asText(""))) {
            return true;
        }

        for (JsonNode previous : snapshot.path("checklist")) {
            String key = previous.path("key").asText();
            if (!observations.containsKey(key)
                    || !Objects.equals(observations.get(key), previous.path("observation").asText(null))) {
                return true;
            }
        }
        return false;
    }

    private PlanHouseRankingResponse.Item toRankingItem(RankedEvaluation ranked, RankingInput input) {
        var row = input.row();
        var evaluation = ranked.evaluation();
        boolean visited = row.getVisitId() != null;
        String stage = !visited ? "SAVED" : row.getCompletedAnalysisId() == null ? "VISITED" : "ANALYZED";

        var house = new PlanHouseRankingResponse.House(
                row.getHouseId(), input.label(), row.getHouseTitle(), row.getDeposit(),
                row.getMonthlyRent(), row.getArea(), row.getStationWalkMin()
        );

        Map<Category, BigDecimal> scores = evaluation.categoryScores();
        var categories = visited ? new PlanHouseRankingResponse.CategoryScores(
                displayScore(scores.get(Category.COST)),
                displayScore(scores.get(Category.TRANSIT)),
                displayScore(scores.get(Category.NOISE)),
                displayScore(scores.get(Category.LIGHT)),
                displayScore(scores.get(Category.FACILITY))
        ) : null;

        var visit = visited ? new PlanHouseRankingResponse.LatestVisit(
                row.getVisitId(), row.getVisitedOn(), input.checked(), input.total()
        ) : null;

        var analysis = row.getLatestAnalysisId() == null ? null
                : new PlanHouseRankingResponse.LatestAnalysis(
                        row.getLatestAnalysisId(), row.getLatestAnalysisStatus(), input.needsReanalysis()
                );

        Integer fillRate = null;
        if (visited) {
            fillRate = input.total() == 0 ? 0 : (int) (100L * input.checked() / input.total());
        }

        String nextAction = switch (stage) {
            case "SAVED" -> "RECORD_VISIT";
            case "VISITED" -> "ANALYZE";
            default -> evaluation.provisional() ? "REVISIT" : "VIEW_ANALYSIS";
        };
        if ("PENDING".equals(row.getLatestAnalysisStatus()) || "RUNNING".equals(row.getLatestAnalysisStatus())) {
            nextAction = "VIEW_ANALYSIS";
        }

        return new PlanHouseRankingResponse.Item(
                row.getPlanHouseId(), ranked.rank(), evaluation.provisional(), house, stage,
                displayScore(evaluation.totalScore()), fillRate, categories, input.uncheckedNames(),
                visit, analysis, nextAction
        );
    }

    private Integer displayScore(BigDecimal score) {
        return score == null ? null : score.setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    private record RankingInput(
            PlanHouseEvaluationRow row,
            String label,
            List<ChecklistItem> checklist,
            List<String> uncheckedNames,
            int checked,
            int total,
            boolean needsReanalysis
    ) {}

	// #16 플랜에 매물 담기
	@Override
	@Transactional
	public SaveHouseResponse saveHouse(Long memberId, Long planId, Long houseId) {
		findMyPlan(memberId, planId); // 1. 내 플랜인가?

		// 2. 매물이 진짜 있나?
		if (houseId == null || !houseDao.existsById(houseId)) {
			throw new ApiException(HttpStatus.NOT_FOUND, "HOUSE_NOT_FOUND", "매물을 찾을 수 없어요.");
		}

		// 3. 이미 담았나?
		if (planHouseDao.exists(planId, houseId)) {
			throw new ApiException(HttpStatus.CONFLICT, "ALREADY_SAVED", "이미 담은 매물이에요."); // 409
		}

		// 4. 저장
		PlanHouse ph = new PlanHouse();
		ph.setPlanId(planId);
		ph.setHouseId(houseId);
		planHouseDao.insert(ph); // ph.id에 새 번호가 채워짐

		// 5. 몇 번째인지 세서 라벨 붙이기 (3번째 → "C")
		int order = planHouseDao.countUpTo(planId, ph.getId());
		return new SaveHouseResponse(ph.getId(), toLabel(order));
	}

	// #17 플랜에서 매물 빼기
	@Override
	@Transactional
	public void removeHouse(Long memberId, Long planId, Long houseId) {
		findMyPlan(memberId, planId); // 내 플랜인가?

		// 지운 줄이 0 = 이 플랜에 담긴 적 없는 매물
		if (planHouseDao.delete(planId, houseId) == 0) {
			throw new ApiException(HttpStatus.NOT_FOUND, "HOUSE_NOT_FOUND", "이 플랜에 담긴 매물이 아니에요.");
		}
	}

	// #15 이 플랜 조건에 맞는 매물
	@Override
	public PageResponse<HouseItem> getMatchingHouses(Long memberId, Long planId, String sort, int page, int size) {
		Plan plan = findMyPlan(memberId, planId); // 내 플랜인가?
		RequiredConditions c = objectMapper.readValue(plan.getRequiredConditions(), RequiredConditions.class);

		// 플랜 필수 조건 → 매물 검색 조건 상자로 옮겨 담기
		HouseSearchCondition cond = new HouseSearchCondition();
		cond.setKeyword(c.region());       // "역삼동" → 지역 검색어
		cond.setDepositMax(c.depositMax());
		cond.setRentMax(c.rentMax());
		cond.setAreaMin(c.areaMin());
		cond.setSort(sort);
		cond.setPage(page);
		cond.setSize(size);
		cond.setPlanId(planId);            // 담겼는지·라벨도 같이 알려 줘
		return houseService.search(cond);  // #5와 똑같은 검색
	}

	// 순서 → 알파벳: 1 → "A", 2 → "B", 3 → "C" ('A'에 순서-1을 더함)
	private String toLabel(int order) {
		return String.valueOf((char) ('A' + order - 1));
	}
	
	// 있나? 내 거 맞나? 확인하고 플랜 돌려주기 (보기·수정·삭제·담기에서 공통으로 씀)
	private Plan findMyPlan(Long memberId, Long planId) {
		Plan plan = planDao.findById(planId);
		if (plan == null) { // 그 번호의 플랜이 없음
			throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "플랜을 찾을 수 없어요.");
		}
		if (!plan.getMemberId().equals(memberId)) { // 주인이 내가 아님
			throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "내 플랜만 볼 수 있어요.");
		}
		return plan;
	}

	// 검사: 명세 #10 규칙
	private void validate(PlanRequest r) {
		// 이름: 앞뒤 공백 자르고 1~50자
		String name = (r.name() == null) ? "" : r.name().trim();
		if (name.isEmpty() || name.length() > 50) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PLAN", "플랜 이름은 1~50자로 입력해 주세요.");
		}

		// 필수 조건: 상자는 꼭 있어야 하고, 안의 값은 null(상관없음)이거나 0 이상
		RequiredConditions c = r.requiredConditions();
		if (c == null || isNegative(c.depositMax()) || isNegative(c.rentMax()) || isNegative(c.areaMin())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PLAN", "금액·면적은 0 이상이어야 해요.");
		}

		// 가중치: 5개 다 있어야 함
		Weights w = r.weights();
		if (w == null || w.cost() == null || w.transit() == null || w.noise() == null || w.light() == null
				|| w.facility() == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEIGHTS", "가중치 5개를 모두 입력해 주세요.");
		}

		// 가중치: 각각 0 이상 + 합계 100
		int[] all = { w.cost(), w.transit(), w.noise(), w.light(), w.facility() };
		int sum = 0;
		for (int v : all) {
			if (v < 0) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEIGHTS", "가중치는 0 이상이어야 해요.");
			}
			sum += v;
		}
		if (sum != 100) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEIGHTS", "가중치 합계는 100이어야 해요.");
		}
	}

	// null이면 "상관없음"이라 통과, 숫자가 있으면 음수인지 확인
	private boolean isNegative(Integer v) {
		return v != null && v < 0;
	}

	// 주문서(PlanRequest) → 재료 상자(Plan). 만들기·수정 둘 다 씀
	private Plan toPlan(PlanRequest r) {
		Plan plan = new Plan();
		plan.setName(r.name().trim());
		plan.setWithPet(Boolean.TRUE.equals(r.withPet())); // null이 오면 false로
		plan.setMoveInDate(r.moveInDate());
		// 상자 → JSON 글자 (DB의 JSON 칸에 넣으려고)
		plan.setRequiredConditions(objectMapper.writeValueAsString(r.requiredConditions()));
		plan.setWeights(objectMapper.writeValueAsString(r.weights()));
		return plan;
	}
}
