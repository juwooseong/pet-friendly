package com.petspot.api.area.dto;

import java.util.List;

/**
 * 지역 모음 목록 (TSK-BE-051): 장소가 {@code minPlaces}곳 이상인 지역×유형만. 시도 전체 모음과 시군구 모음.
 */
public record AreaListResponse(int minPlaces, List<SidoItem> sidos) {

    public record SidoItem(String slug, String name, String label, List<TypeCount> types, List<SigunguItem> sigungus) {
    }

    public record SigunguItem(String slug, String name, String label, List<TypeCount> types) {
    }

    /** 유형별 장소 수: type은 주소 slug(cafe), category는 장소 유형(CAFE) */
    public record TypeCount(String type, String category, String label, long count) {
    }
}
