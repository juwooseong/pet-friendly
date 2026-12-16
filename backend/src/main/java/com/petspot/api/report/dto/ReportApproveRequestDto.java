package com.petspot.api.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 제보 승인 요청 (TSK-BE-046). 비우면 제보한 값 그대로, 값을 주면 고친 값으로 반영한다(제보 종류에 맞는 쪽만).
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportApproveRequestDto {

    @Valid
    @Schema(description = "POLICY 제보를 고쳐서 승인할 때의 값 (생략하면 제보 값 그대로)", nullable = true)
    private PolicyProposalDto policy;

    @Valid
    @Schema(description = "INFO 제보를 고쳐서 승인할 때의 값 (생략하면 제보 값 그대로)", nullable = true)
    private InfoProposalDto info;
}
