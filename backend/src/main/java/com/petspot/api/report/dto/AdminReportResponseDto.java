package com.petspot.api.report.dto;

import com.petspot.domain.place.entity.Place;
import com.petspot.domain.report.entity.PlaceReport;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 관리자 제보 목록 한 건 (TSK-BE-046). 현재 장소 값(current)과 제보 값(proposed)을 나란히 비교할 수 있게 함께 준다.
 */
public record AdminReportResponseDto(
        @Schema(description = "제보 ID") UUID id,
        @Schema(description = "제보 종류 (POLICY·INFO·CLOSED)") String type,
        @Schema(description = "제보한 값") Map<String, Object> proposed,
        @Schema(description = "설명", nullable = true) String description,
        @Schema(description = "상태 (PENDING·APPROVED·REJECTED)") String status,
        @Schema(description = "거절 사유", nullable = true) String rejectReason,
        @Schema(description = "승인으로 바뀐 칸의 이전 값·새 값", nullable = true) Map<String, Map<String, Object>> appliedChanges,
        @Schema(description = "보낸 시각") ZonedDateTime createdAt,
        @Schema(description = "처리 시각", nullable = true) ZonedDateTime processedAt,
        @Schema(description = "제보자 ID") UUID reporterId,
        @Schema(description = "제보자 닉네임") String reporterNickname,
        @Schema(description = "장소의 지금 값") CurrentPlace place) {

    /** 장소의 지금 값 (제보 값과 비교용) */
    public record CurrentPlace(
            UUID id, String name, String category, String categoryName, String address,
            List<String> allowedSizes, BigDecimal maxWeightKg, Boolean indoorAllowed, Boolean outdoorAllowed,
            Boolean leashFreeZone, @Schema(description = "동반 조건 출처 (TOURAPI·KCISA·ADMIN)") String petPolicySource,
            String phone, String operatingHours,
            @Schema(description = "검색에서 숨김 (공공데이터 또는 관리자)") boolean hidden,
            @Schema(description = "관리자가 숨김 (동기화가 되살리지 않음)") boolean adminHidden) {

        static CurrentPlace from(Place p) {
            return new CurrentPlace(p.getId(), p.getName(), p.getCategory(), p.getCategoryName(), p.getAddress(),
                    p.getAllowedSizes(), p.getMaxWeightLimitKg(), p.getIsIndoorAllowed(), p.getIsOutdoorAllowed(),
                    p.getHasOffLeashZone(), p.getPetPolicySource(), p.getPhone(), p.getOperatingHours(),
                    p.getHiddenAt() != null, p.getAdminHiddenAt() != null);
        }
    }

    public static AdminReportResponseDto from(PlaceReport r) {
        return new AdminReportResponseDto(r.getId(), r.getType().name(), r.getProposed(), r.getDescription(),
                r.getStatus().name(), r.getRejectReason(), r.getAppliedChanges(), r.getCreatedAt(), r.getProcessedAt(),
                r.getUser().getId(), r.getUser().getNickname(), CurrentPlace.from(r.getPlace()));
    }
}
