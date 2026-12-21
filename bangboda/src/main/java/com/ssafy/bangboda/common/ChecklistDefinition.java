package com.ssafy.bangboda.common;

import java.util.List;

public record ChecklistDefinition(String key, String name, String category) {
    public static final List<ChecklistDefinition> DEFAULT_CHECKLIST = List.of(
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

    public static final ChecklistDefinition PET_CHECKLIST_ITEM =
            new ChecklistDefinition("PET_ALLOWED", "반려동물 계약 가능", "FACILITY");

    public static String nameFor(String key) {
        if ("TRANSIT".equals(key)) return "교통";
        if (PET_CHECKLIST_ITEM.key().equals(key)) return PET_CHECKLIST_ITEM.name();
        for (ChecklistDefinition item : DEFAULT_CHECKLIST) {
            if (item.key().equals(key)) return item.name();
        }
        return key;
    }
}
