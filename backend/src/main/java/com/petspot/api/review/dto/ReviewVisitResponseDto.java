package com.petspot.api.review.dto;

import com.petspot.domain.review.entity.ReviewVisit;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * 리뷰의 "같이 다녀왔어요" 기록 (TSK-BE-044). 크기·체중은 기록한 때의 값
 */
public record ReviewVisitResponseDto(
        @Schema(description = "함께 간 반려동물 크기 (SMALL·MEDIUM·LARGE)", example = "SMALL") String petSize,
        @Schema(description = "함께 간 반려동물 체중(kg)", example = "5.5") BigDecimal petWeightKg,
        @Schema(description = "실내에 함께 들어갔는지 (YES·NO·UNKNOWN)", example = "YES") String indoor) {

    public static ReviewVisitResponseDto from(ReviewVisit visit) {
        if (visit == null) {
            return null;
        }
        return new ReviewVisitResponseDto(visit.getPetSize().name(), visit.getPetWeightKg(), visit.getIndoor().name());
    }
}
