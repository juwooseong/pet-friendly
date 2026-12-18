package com.petspot.api.area.dto;

import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.global.dto.PageResponse;

import java.util.List;

/**
 * 지역 모음 한 페이지 (TSK-BE-051, ADR-022): "서울 강남구 애견동반 카페 23곳".
 *
 * @param indexable 장소가 3곳 이상 — 아니면 화면이 noindex
 * @param summary   동반 조건 요약 (병원·미용은 크기·실내 수가 0)
 * @param otherTypes 같은 지역의 다른 유형 모음(3곳 이상)
 * @param nearby    같은 시도의 같은 유형 모음(3곳 이상, 많은 순) — 시도 모음이면 그 안의 시군구
 */
public record AreaPageResponse(Region sido, Region sigungu, TypeInfo type, String label, boolean indexable,
                               Summary summary, PageResponse<PlaceSearchResponseDto> places,
                               List<AreaListResponse.TypeCount> otherTypes, List<AreaLink> nearby) {

    public record Region(String slug, String name, String label) {
    }

    /** companion: 동반 장소(카페·숙소·공원·문화·쇼핑)인지 — 병원·미용은 false */
    public record TypeInfo(String slug, String category, String label, boolean companion) {
    }

    /**
     * @param smallOnly         소형견만 받는 곳
     * @param largeOk           대형견도 되는 곳
     * @param sizeUnknown       크기 정보가 없는 곳
     * @param indoorOk          실내 동반이 확인된 곳
     * @param recentlyConfirmed 한 달 안에 방문자가 확인한 곳
     */
    public record Summary(long total, long smallOnly, long largeOk, long sizeUnknown, long indoorOk, long recentlyConfirmed) {
    }

    public record AreaLink(String sido, String sigungu, String label, long count) {
    }
}
