package com.petspot.domain.place.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 장소 상세의 "방문자 기록" 집계 (TSK-BE-044, ADR-018). 공식 동반 조건과 섞지 않고 따로 보여 준다.
 * 삭제한 리뷰의 기록은 빠진다.
 */
public record PlaceVisitSummaryDto(
        @Schema(description = "같이 다녀왔어요 기록 수", example = "4") long count,
        @Schema(description = "크기별 기록 수 (SMALL·MEDIUM·LARGE 모두 들어 있음)", example = "{\"SMALL\":3,\"MEDIUM\":1,\"LARGE\":0}")
        Map<String, Long> sizeCounts,
        @Schema(description = "실내에 함께 들어갔다는 기록 수", example = "2") long indoorYes,
        @Schema(description = "실내에 함께 들어가지 못했다는 기록 수", example = "1") long indoorNo,
        @Schema(description = "다녀간 반려동물 중 가장 무거운 체중(kg). 기록이 없으면 null", example = "12.5", nullable = true)
        BigDecimal maxWeightKg) {

    private static final List<String> SIZES = List.of("SMALL", "MEDIUM", "LARGE");

    /**
     * 크기별로 묶은 집계 행 [크기, 기록 수, 실내 예 수, 실내 아니오 수, 최대 체중]을 합친다
     */
    public static PlaceVisitSummaryDto fromSizeRows(List<Object[]> rows) {
        Map<String, Long> sizeCounts = new LinkedHashMap<>();
        SIZES.forEach(size -> sizeCounts.put(size, 0L));
        long count = 0;
        long indoorYes = 0;
        long indoorNo = 0;
        BigDecimal maxWeight = null;
        for (Object[] row : rows) {
            long sizeCount = ((Number) row[1]).longValue();
            sizeCounts.put(row[0].toString(), sizeCount);
            count += sizeCount;
            indoorYes += ((Number) row[2]).longValue();
            indoorNo += ((Number) row[3]).longValue();
            BigDecimal weight = (BigDecimal) row[4];
            if (weight != null && (maxWeight == null || weight.compareTo(maxWeight) > 0)) {
                maxWeight = weight;
            }
        }
        return new PlaceVisitSummaryDto(count, sizeCounts, indoorYes, indoorNo, maxWeight);
    }
}
