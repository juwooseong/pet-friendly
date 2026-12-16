package com.petspot.api.report.dto;

import com.petspot.domain.report.entity.PlaceReport;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 제보 응답 (보낸 직후, 내 제보 목록) (TSK-BE-045)
 */
public record PlaceReportResponseDto(
        @Schema(description = "제보 ID") UUID id,
        @Schema(description = "장소 ID") UUID placeId,
        @Schema(description = "장소 이름", example = "멍멍 테라스 카페") String placeName,
        @Schema(description = "제보 종류 (POLICY·INFO·CLOSED)", example = "POLICY") String type,
        @Schema(description = "제보한 값 (POLICY: allowedSizes·maxWeightKg·indoorAllowed·outdoorAllowed·leashFreeZone, INFO: phone·operatingHours, CLOSED: 빈 객체)",
                example = "{\"allowedSizes\":[\"SMALL\",\"MEDIUM\"],\"indoorAllowed\":true}") Map<String, Object> proposed,
        @Schema(description = "설명", nullable = true) String description,
        @Schema(description = "상태: PENDING(대기)·APPROVED(반영됨)·REJECTED(반영 안 됨)", example = "PENDING") String status,
        @Schema(description = "반영하지 않은 이유 (REJECTED일 때)", nullable = true) String rejectReason,
        @Schema(description = "보낸 시각") ZonedDateTime createdAt,
        @Schema(description = "처리 시각 (대기 중이면 null)", nullable = true) ZonedDateTime processedAt) {

    public static PlaceReportResponseDto from(PlaceReport report) {
        return new PlaceReportResponseDto(
                report.getId(),
                report.getPlace().getId(),
                report.getPlace().getName(),
                report.getType().name(),
                report.getProposed(),
                report.getDescription(),
                report.getStatus().name(),
                report.getRejectReason(),
                report.getCreatedAt(),
                report.getProcessedAt());
    }
}
