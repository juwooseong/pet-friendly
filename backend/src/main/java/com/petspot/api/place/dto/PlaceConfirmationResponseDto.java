package com.petspot.api.place.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.ZonedDateTime;

/** "아직 그대로예요" 확인 결과 (TSK-BE-049) */
@Schema(description = "정보 확인 결과: 갱신된 마지막 확인일")
public record PlaceConfirmationResponseDto(
        @Schema(description = "마지막 확인일 (공식 기준일과 방문자 확인일 중 늦은 때)") ZonedDateTime lastCheckedAt,
        @Schema(description = "OFFICIAL 또는 VISITOR", example = "VISITOR") String lastCheckedBy,
        @Schema(description = "오래된 정보(마지막 확인일이 1년보다 전)", example = "false") boolean stale,
        @Schema(description = "오늘 이미 확인한 장소라 이번에는 바꾸지 않았음", example = "false") boolean alreadyConfirmedToday
) {
}
