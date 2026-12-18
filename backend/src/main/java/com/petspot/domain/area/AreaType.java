package com.petspot.domain.area;

import java.util.Arrays;
import java.util.Optional;

/** 모음 페이지 유형 (TSK-BE-051). 주소의 slug와 화면 이름. 병원·미용은 동반 장소가 아니라 "애견동반"을 붙이지 않는다 */
public enum AreaType {
    CAFE("cafe", "CAFE", "카페", true),
    HOTEL("hotel", "HOTEL", "숙소", true),
    PARK("park", "PARK", "공원", true),
    CULTURE("culture", "CULTURE", "문화시설", true),
    SHOPPING("shopping", "SHOPPING", "쇼핑", true),
    HOSPITAL("hospital", "HOSPITAL", "동물병원", false),
    SALON("salon", "SALON", "애견미용", false);

    private final String slug;
    private final String category;
    private final String label;
    private final boolean companion;

    AreaType(String slug, String category, String label, boolean companion) {
        this.slug = slug;
        this.category = category;
        this.label = label;
        this.companion = companion;
    }

    public String slug() {
        return slug;
    }

    public String category() {
        return category;
    }

    public String label() {
        return label;
    }

    /** 반려동물 동반 장소인지 (병원·미용이 아님) — 동반 조건 요약과 "애견동반" 말을 쓴다 */
    public boolean companion() {
        return companion;
    }

    public static Optional<AreaType> fromSlug(String slug) {
        return Arrays.stream(values()).filter(t -> t.slug.equals(slug)).findFirst();
    }

    public static Optional<AreaType> fromCategory(String category) {
        return Arrays.stream(values()).filter(t -> t.category.equals(category)).findFirst();
    }
}
