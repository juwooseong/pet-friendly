package com.petspot.domain.place.dto;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

/** 지역 모음 집계용 장소 한 줄 (TSK-BE-051): 주소로 지역을 정하고, 동반 조건으로 요약·정렬한다 */
public record AreaPlaceRow(UUID id, String address, String category, List<String> allowedSizes, Boolean indoorAllowed,
                           ZonedDateTime lastConfirmedAt, BigDecimal rating, Integer reviewCount, Boolean hasImage) {
}
