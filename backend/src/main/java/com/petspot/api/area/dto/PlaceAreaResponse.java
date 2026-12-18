package com.petspot.api.area.dto;

/**
 * 장소 하나의 지역 경로 (TSK-FE-051): 상세 화면 "홈 › 서울 › 강남구 › 카페".
 *
 * @param sigungu 세종처럼 시군구가 없거나 주소에서 못 찾으면 null
 * @param count   이 장소가 속한 모음(시군구×유형, 시군구가 없으면 시도×유형)의 장소 수
 * @param indexable count가 3곳 이상
 */
public record PlaceAreaResponse(AreaPageResponse.Region sido, AreaPageResponse.Region sigungu,
                                AreaPageResponse.TypeInfo type, long count, boolean indexable) {
}
