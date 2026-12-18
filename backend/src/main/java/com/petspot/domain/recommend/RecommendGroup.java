package com.petspot.domain.recommend;

/** 전체 보기 화면의 묶음 (TSK-BE-050). 한 장소는 하나에만 들어간다 */
public enum RecommendGroup {
    /** 비 오는 날, 실내에서 */
    RAINY_INDOOR,
    /** 산책하기 좋은 날, 공원 */
    GOOD_WALK,
    /** 가까운 곳 (1km 안) */
    NEAR,
    /** 최근에 확인된 곳 (방문자 30일 안) */
    RECENT,
    /** 크기 조건 확인이 필요한 곳 */
    SIZE_CHECK,
    /** 그 밖에 맞는 곳 */
    MORE
}
