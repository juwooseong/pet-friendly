package com.petspot.api.walk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 산책 지수 응답 (TSK-BE-042). 날씨나 미세먼지 중 한쪽을 받지 못하면 그 항목은 null이고 {@code partial = true}.
 */
@Schema(description = "산책 지수")
public record WalkIndexResponse(
        @Schema(description = "점수 0~100", example = "85") int score,
        @Schema(description = "등급 GOOD·NORMAL·BAD·VERY_BAD", example = "GOOD") String grade,
        @Schema(description = "등급 이름", example = "좋음") String gradeLabel,
        @Schema(description = "한 줄 안내", example = "산책하기 좋은 날이에요.") String message,
        @Schema(description = "감점 이유 (큰 것부터)", example = "[\"쌀쌀해요. 체온을 잘 지켜 줘요.\"]") List<String> reasons,
        @Schema(description = "날씨·미세먼지 중 한쪽만으로 계산했는지") boolean partial,
        @Schema(description = "기상청 초단기실황 (받지 못하면 null)") Weather weather,
        @Schema(description = "가장 가까운 측정소의 미세먼지 (받지 못하면 null)") Air air
) {

    public record Weather(
            @Schema(description = "기온(℃)", example = "7.5") Double temperature,
            @Schema(description = "1시간 강수량(mm)", example = "0") Double rainfallMm,
            @Schema(description = "강수 형태: 없음·비·비/눈·눈·빗방울·빗방울눈날림·눈날림", example = "없음") String precipitation,
            @Schema(description = "풍속(m/s)", example = "3") Double windSpeed,
            @Schema(description = "습도(%)", example = "73") Integer humidity,
            @Schema(description = "관측 기준 시각(한국 시간)") LocalDateTime observedAt
    ) {
    }

    public record Air(
            @Schema(description = "측정소 이름", example = "중구") String stationName,
            @Schema(description = "측정소까지 거리(km)", example = "1.2") Double distanceKm,
            @Schema(description = "미세먼지 PM10(㎍/㎥)", example = "25") Integer pm10,
            @Schema(description = "초미세먼지 PM2.5(㎍/㎥)", example = "12") Integer pm25,
            @Schema(description = "PM10·PM2.5 중 나쁜 등급 1~4", example = "1") Integer grade,
            @Schema(description = "등급 이름", example = "좋음") String gradeLabel,
            @Schema(description = "측정 시각 (에어코리아 표기 yyyy-MM-dd HH:mm)", example = "2026-12-09 11:00") String measuredAt
    ) {
    }
}
