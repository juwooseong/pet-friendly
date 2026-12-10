package com.petspot.infrastructure.publicdata.mois;

/**
 * 행정안전부 인허가 조회서비스에서 받는 업종 (TSK-DATA-018 동물병원, TSK-DATA-019 동물미용, ADR-017).
 * 두 서비스는 응답 형식이 같다.
 *
 * @param service      API 서비스 이름 ({@code apis.data.go.kr/1741000/{service}/info})
 * @param category     장소 카테고리
 * @param categoryName 화면에 보이는 카테고리 이름
 */
public enum MoisBusinessType {

    HOSPITAL("animal_hospitals", "HOSPITAL", "동물병원"),
    SALON("pet_grooming", "SALON", "동물미용");

    private final String service;
    private final String category;
    private final String categoryName;

    MoisBusinessType(String service, String category, String categoryName) {
        this.service = service;
        this.category = category;
        this.categoryName = categoryName;
    }

    public String service() {
        return service;
    }

    public String category() {
        return category;
    }

    public String categoryName() {
        return categoryName;
    }
}
