package com.petspot.api.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 제보 거절 요청 (TSK-BE-046). 사유는 제보자의 "내 제보"에 보인다.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportRejectRequestDto {

    @NotBlank(message = "반영하지 않는 이유를 적어 주세요.")
    @Size(max = 500, message = "이유는 500자 이하로 적어 주세요.")
    @Schema(description = "반영하지 않는 이유 (제보자에게 보임)", example = "업체에 전화로 확인해 보니 소형견만 받는다고 합니다.")
    private String reason;
}
