package com.petspot.api.report.dto;

import com.petspot.domain.pet.entity.PetSizeCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 동반 조건 제보 값 (type=POLICY). 바꾸자는 칸만 보낸다 (TSK-BE-045)
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyProposalDto {

    @Schema(description = "허용 크기 (SMALL·MEDIUM·LARGE). 빈 목록은 받지 않는다(동반 중단은 CLOSED로)", example = "[\"SMALL\", \"MEDIUM\"]", nullable = true)
    private List<PetSizeCategory> allowedSizes;

    @DecimalMin(value = "0.1", message = "최대 체중은 0.1kg 이상이어야 합니다.")
    @DecimalMax(value = "100.0", message = "최대 체중은 100kg 이하여야 합니다.")
    @Schema(description = "최대 체중(kg)", example = "15", nullable = true)
    private BigDecimal maxWeightKg;

    @Schema(description = "실내 동반 가능", example = "true", nullable = true)
    private Boolean indoorAllowed;

    @Schema(description = "야외 동반 가능", example = "true", nullable = true)
    private Boolean outdoorAllowed;

    @Schema(description = "목줄 없이 다닐 수 있는 구역(목줄 프리존)이 있음", example = "false", nullable = true)
    private Boolean leashFreeZone;
}
