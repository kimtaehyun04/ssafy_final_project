package com.ssafy.bangboda.serviceImpl;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ssafy.bangboda.dao.PlanHouseDao;

import com.ssafy.bangboda.common.ApiException;
import com.ssafy.bangboda.dao.VisitDao;
import com.ssafy.bangboda.dto.VisitUpdateResponse;
import com.ssafy.bangboda.dto.VisitCreateRequest;
import com.ssafy.bangboda.dto.VisitResponse;
import com.ssafy.bangboda.dto.VisitResponse.HouseSummary;
import com.ssafy.bangboda.dto.VisitResponse.PlanSummary;
import com.ssafy.bangboda.model.Visit;
import com.ssafy.bangboda.service.VisitService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
public class VisitServiceImpl implements VisitService {

    private static final List<ChecklistDefinition> DEFAULT_CHECKLIST = List.of(
            new ChecklistDefinition("DEPOSIT_RENT_CHECK", "보증금·월세", "COST"),
            new ChecklistDefinition("STATION_WALK_CHECK", "역까지 도보 시간", "TRANSIT"),
            new ChecklistDefinition("WATER_PRESSURE", "수압·배수", "FACILITY"),
            new ChecklistDefinition("MOLD", "곰팡이·결로", "FACILITY"),
            new ChecklistDefinition("LIGHT", "채광", "LIGHT"),
            new ChecklistDefinition("NOISE_NEIGHBOR", "옆방·층간 소음", "NOISE"),
            new ChecklistDefinition("BOILER_AGE", "보일러 연식", "FACILITY"),
            new ChecklistDefinition("NIGHT_LIGHTING", "밤길 가로등", "FACILITY"),
            new ChecklistDefinition("VENTILATION", "환기", "FACILITY"),
            new ChecklistDefinition("STORAGE", "수납", "FACILITY"),
            new ChecklistDefinition("PEST_TRACES", "벌레 흔적", "FACILITY"),
            new ChecklistDefinition("ENTRANCE_SECURITY", "현관 보안", "FACILITY"),
            new ChecklistDefinition("WASTE_DISPOSAL", "쓰레기 배출", "FACILITY"),
            new ChecklistDefinition("WINDOW_DIRECTION", "창문 방향", "LIGHT"),
            new ChecklistDefinition("NOISE_OUTSIDE", "바깥 소음", "NOISE")
    );

    private static final ChecklistDefinition PET_CHECKLIST_ITEM =
            new ChecklistDefinition("PET_ALLOWED", "반려동물 계약 가능", "FACILITY");

    private final VisitDao visitDao;
    private final PlanHouseDao planHouseDao;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public VisitResponse create(Long memberId, VisitCreateRequest request) {
        var context = visitDao.findPlanHouseContext(request.planHouseId(), memberId);
        if (context == null) {
            if (visitDao.planHouseExists(request.planHouseId())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "내 플랜에 담긴 매물만 기록할 수 있습니다.");
            }
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_HOUSE_NOT_FOUND", "플랜에 담긴 매물을 찾을 수 없습니다.");
        }

        var checklist = objectMapper.createArrayNode();
        for (var definition : DEFAULT_CHECKLIST) {
            checklist.add(createChecklistItem(definition));
        }

        if (context.withPet()) {
            var petItem = createChecklistItem(PET_CHECKLIST_ITEM);
            petItem.put("petOnly", true);
            checklist.add(petItem);
        }

        var visit = new Visit();
        visit.setPlanHouseId(context.planHouseId());
        visit.setVisitedOn(request.visitedOn());
        visit.setChecklist(objectMapper.writeValueAsString(checklist));

        if (visitDao.insert(visit) != 1 || visit.getId() == null) {
            throw new IllegalStateException("방문 기록을 저장하지 못했습니다.");
        }

        return toResponse(findOwnedVisit(visit.getId(), memberId));
    }

    @Override
    @Transactional(readOnly = true)
    public VisitResponse get(Long memberId, Long visitId) {
        return toResponse(findOwnedVisit(visitId, memberId));
    }

    @Override
    @Transactional
    public VisitUpdateResponse update(Long memberId, Long visitId, JsonNode request) {
        if (!request.isObject()) {
            throw badRequest("INVALID_VISIT_UPDATE", "방문 수정 요청은 JSON 객체여야 합니다.");
        }

        var visit = lockOwnedVisit(visitId, memberId);
        JsonNode checklist = objectMapper.readTree(visit.getChecklist());
        var items = new HashMap<String, ObjectNode>();
        for (JsonNode item : checklist) {
            items.put(item.path("key").asText(), (ObjectNode) item);
        }

        if (request.has("checklist")) {
            applyChecklistUpdates(items, request.get("checklist"));
            visit.setChecklist(objectMapper.writeValueAsString(checklist));
        }

        if (request.has("memo")) {
            JsonNode memo = request.get("memo");
            if (!memo.isNull() && !memo.isTextual()) {
                throw badRequest("INVALID_MEMO", "메모는 문자열 또는 null이어야 합니다.");
            }
            visit.setMemo(memo.asText(null));
        }

        if (request.has("visitedOn")) {
            try {
                visit.setVisitedOn(LocalDate.parse(request.path("visitedOn").asText("")));
            } catch (DateTimeParseException e) {
                throw badRequest("INVALID_VISITED_ON", "방문일은 yyyy-MM-dd 형식이어야 합니다.");
            }
        }

        if (request.has("nearProperty")) {
            var nearProperty = request.get("nearProperty");
            if (!nearProperty.isBoolean()) {
                throw badRequest("INVALID_NEAR_PROPERTY", "매물 근처 여부는 true 또는 false여야 합니다.");
            }
            visit.setNearProperty(nearProperty.asBoolean());
        }

        visitDao.update(visit);
        var saved = findOwnedVisit(visitId, memberId);
        return new VisitUpdateResponse(saved.getUpdatedAt(), needsReanalysis(visit, items));
    }

    @Override
    @Transactional
    public void delete(Long memberId, Long visitId) {
        lockOwnedVisit(visitId, memberId);
        visitDao.unlinkReviews(visitId);
        visitDao.deleteAnalyses(visitId);
        visitDao.deletePhotos(visitId);
        visitDao.delete(visitId);
    }

    private Visit lockOwnedVisit(Long visitId, Long memberId) {
        var visit = visitDao.lockOwnedById(visitId, memberId);
        if (visit == null) {
            throw inaccessibleVisit(visitId);
        }
        return visit;
    }

    private void applyChecklistUpdates(Map<String, ObjectNode> items, JsonNode updates) {
        if (!updates.isArray()) {
            throw badRequest("INVALID_CHECKLIST", "체크리스트는 배열이어야 합니다.");
        }
        for (JsonNode update : updates) {
            var item = items.get(update.path("key").asText());
            if (item == null) {
                throw badRequest("INVALID_CHECKLIST_KEY", "방문 기록에 없는 체크리스트 항목입니다.");
            }
            boolean infoOnly = item.path("infoOnly").asBoolean(false);
            if (update.has("observation")) {
                var observation = update.get("observation");
                var allowed = infoOnly ? Set.of("CHECKED") : Set.of("GOOD", "SO_SO", "BAD");
                if (!observation.isNull() && (!observation.isTextual() || !allowed.contains(observation.asText()))) {
                    throw badRequest("INVALID_OBSERVATION", "선택할 수 없는 본 상태입니다.");
                }
                item.set("observation", observation);
            }
            if (update.has("confirmedScore")) {
                var score = update.get("confirmedScore");
                if (infoOnly || (!score.isNull() && (!score.isIntegralNumber()
                        || !score.canConvertToInt() || score.asInt() < 1 || score.asInt() > 5))) {
                    throw badRequest("INVALID_CONFIRMED_SCORE", "확정 점수는 1~5 정수 또는 null이어야 합니다.");
                }
                item.set("confirmedScore", score);
            }
        }
    }

    private boolean needsReanalysis(Visit visit, Map<String, ObjectNode> items) {
        String snapshotJson = visitDao.findLatestCompletedSnapshot(visit.getId());
        if (snapshotJson == null) {
            return false;
        }

        var snapshot = objectMapper.readTree(snapshotJson);
        String memo = Objects.requireNonNullElse(visit.getMemo(), "");
        if (!memo.equals(snapshot.path("memo").asText(""))) {
            return true;
        }

        for (JsonNode previous : snapshot.path("checklist")) {
            var current = items.get(previous.path("key").asText());
            if (current == null || !Objects.equals(
                    current.path("observation").asText(null),
                    previous.path("observation").asText(null))) {
                return true;
            }
        }
        return false;
    }

    private ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private Visit findOwnedVisit(Long visitId, Long memberId) {
        var visit = visitDao.findOwnedById(visitId, memberId);
        if (visit == null) {
            throw inaccessibleVisit(visitId);
        }
        return visit;
    }

    private ApiException inaccessibleVisit(Long visitId) {
        if (visitDao.visitExists(visitId)) {
            return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "내 방문 기록만 볼 수 있습니다.");
        }
        return new ApiException(HttpStatus.NOT_FOUND, "VISIT_NOT_FOUND", "방문 기록을 찾을 수 없습니다.");
    }

    private ObjectNode createChecklistItem(ChecklistDefinition definition) {
        var item = objectMapper.createObjectNode();
        item.put("key", definition.key());
        item.put("name", definition.name());
        item.put("category", definition.category());
        item.putNull("observation");
        return item;
    }

    private VisitResponse toResponse(Visit visit) {
        JsonNode checklist = objectMapper.readTree(visit.getChecklist());
        if (!checklist.isArray()) {
            throw new IllegalStateException("방문 체크리스트가 JSON 배열이 아닙니다.");
        }

        var items = new HashMap<String, ObjectNode>();
        int totalCount = 0;
        var uncheckedNames = new ArrayList<String>();

        for (JsonNode item : checklist) {
            items.put(item.path("key").asText(), (ObjectNode) item);
            if (item.path("infoOnly").asBoolean(false)) {
                continue;
            }

            totalCount++;
            JsonNode observation = item.get("observation");
            if (observation == null || observation.isNull()) {
                uncheckedNames.add(item.path("name").asText());
            }
        }

        int order = planHouseDao.countUpTo(visit.getPlanId(), visit.getPlanHouseId());
        String label = String.valueOf((char) ('A' + order - 1));
        return new VisitResponse(
                visit.getId(),
                visit.getPlanHouseId(),
                new HouseSummary(visit.getHouseId(), label, visit.getHouseTitle()),
                new PlanSummary(visit.getPlanId(), visit.getPlanName()),
                visit.getVisitedOn(),
                checklist,
                totalCount - uncheckedNames.size(),
                totalCount,
                uncheckedNames,
                visit.getMemo(),
                visitDao.findPhotos(visit.getId()),
                visitDao.findLatestAnalysis(visit.getId()),
                needsReanalysis(visit, items),
                visit.getUpdatedAt()
        );
    }

    private record ChecklistDefinition(String key, String name, String category) {}
}