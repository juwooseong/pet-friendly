package com.petspot.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 토큰 갱신·로그아웃 요청 (TSK-BE-048) */
@Schema(description = "갱신 토큰 요청")
public record RefreshTokenRequestDto(
        @Schema(description = "로그인·갱신 응답으로 받은 갱신 토큰")
        @NotBlank(message = "갱신 토큰은 필수 입력값입니다.")
        @Size(max = 200, message = "갱신 토큰 형식이 올바르지 않습니다.")
        String refreshToken
) {
}
