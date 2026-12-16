package com.petspot.api.review.dto;

import com.petspot.domain.review.entity.VisitIndoor;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * "같이 다녀왔어요" 기록 요청 (TSK-BE-044). 반려동물의 지금 크기·체중을 그대로 저장한다.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewVisitRequestDto {

    @NotNull(message = "같이 다녀온 반려동물을 골라 주세요.")
    @Schema(description = "같이 다녀온 내 반려동물 ID", example = "5b1e7c2a-3d4f-4a6b-9c8d-7e6f5a4b3c2d")
    private UUID petId;

    @Schema(description = "실내에 함께 들어갔는지 (YES·NO·UNKNOWN, 생략하면 UNKNOWN)", example = "YES", nullable = true)
    private VisitIndoor indoor;
}
