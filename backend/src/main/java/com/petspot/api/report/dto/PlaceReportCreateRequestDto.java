package com.petspot.api.report.dto;

import com.petspot.domain.report.entity.ReportType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 장소 정보 수정 제보 요청 (TSK-BE-045). 종류에 맞는 값(policy 또는 info)만 쓰고 나머지는 무시한다.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlaceReportCreateRequestDto {

    @NotNull(message = "제보 종류를 골라 주세요.")
    @Schema(description = "제보 종류: POLICY(동반 조건), INFO(전화·운영시간), CLOSED(폐업·동반 중단). 동물병원·미용은 INFO·CLOSED만", example = "POLICY")
    private ReportType type;

    @Valid
    @Schema(description = "type=POLICY일 때 바꾸자는 동반 조건 (하나 이상)", nullable = true)
    private PolicyProposalDto policy;

    @Valid
    @Schema(description = "type=INFO일 때 바꾸자는 전화·운영시간 (하나 이상)", nullable = true)
    private InfoProposalDto info;

    @Size(max = 500, message = "설명은 500자 이하로 적어 주세요.")
    @Schema(description = "설명 (선택, 500자)", example = "지난주에 가 보니 대형견도 받아 주셨어요.", nullable = true)
    private String description;
}
