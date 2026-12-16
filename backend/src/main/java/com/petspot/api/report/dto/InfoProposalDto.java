package com.petspot.api.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 연락처·운영시간 제보 값 (type=INFO). 바꾸자는 칸만 보낸다 (TSK-BE-045)
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InfoProposalDto {

    @Size(max = 30, message = "전화번호는 30자 이하로 적어 주세요.")
    @Schema(description = "전화번호", example = "02-123-4567", nullable = true)
    private String phone;

    @Size(max = 500, message = "운영시간은 500자 이하로 적어 주세요.")
    @Schema(description = "운영시간", example = "매일 10:00~21:00, 월요일 휴무", nullable = true)
    private String operatingHours;
}
