package com.petspot.domain.recommend;

/** 맞춤 추천 이유 코드 (TSK-BE-050). 문구는 화면이 만든다 */
public enum RecommendReason {
    /** 대표 반려동물 크기가 공식 허용 크기에 있음 */
    SIZE_OK,
    /** 공식 정보에 크기가 없음 — "크기 조건 확인 필요" */
    SIZE_UNKNOWN,
    /** 거리 (화면은 distanceKm로 "1.2km") */
    NEAR,
    /** 산책 예보가 나쁨 이하이고 실내 동반이 확인된 곳 */
    RAINY_INDOOR,
    /** 산책 예보가 좋음이고 공원 */
    GOOD_WALK,
    /** 방문자가 30일 안에 "아직 그대로예요"·방문 기록·제보로 확인 */
    FRESH,
    /** 같이 다녀왔어요 기록이 있음 */
    VISITED,
    /** 즐겨찾기를 가장 많이 한 유형과 같음 */
    LIKE_TYPE
}
