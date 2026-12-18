package com.petspot.domain.place.repository;

import com.petspot.domain.place.dto.PlaceSearchCondition;
import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * QueryDSL + PostGIS 공간 검색 커스텀 인터페이스
 */
public interface PlaceRepositoryCustom {

    /**
     * 사용자 중심 위치 기준 반경 거리 N km 내 펫 동반 장소 다중 필터 검색 (리스트)
     */
    List<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition);

    /**
     * 사용자 중심 위치 기준 반경 거리 N km 내 펫 동반 장소 다중 필터 검색 (Spring Pageable 페이징)
     */
    Page<PlaceSearchResponseDto> searchPlaces(PlaceSearchCondition condition, Pageable pageable);

    /**
     * 장소 ID로 상세 정보 단건 조회 (검색과 동일한 Projection DTO 재사용)
     */
    Optional<PlaceSearchResponseDto> findPlaceDetail(UUID placeId);

    /** 맞춤 추천 후보: 한 유형에서 반경 안 가까운 순 (TSK-BE-050). 들어갈 수 없다고 확인된 곳은 뺀다 */
    List<PlaceSearchResponseDto> findRecommendationCandidates(double latitude, double longitude, double radiusKm,
                                                              String category, String sizeCategory,
                                                              Double petWeightKg, int limit);
}
