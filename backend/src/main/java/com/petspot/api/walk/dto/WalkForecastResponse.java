package com.petspot.api.walk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 산책 예보 (TSK-BE-043): 오늘·내일·모레. 미세먼지 예보를 받지 못한 날은 날씨로만 계산하고 그날 {@code air}가 null,
 * 하나라도 그런 날이 있으면 {@code partial = true}.
 */
@Schema(description = "산책 예보 (오늘·내일·모레)")
public record WalkForecastResponse(
        @Schema(description = "날짜별 예보, 오늘부터") List<Day> days,
        @Schema(description = "미세먼지 예보 권역 (가장 가까운 측정소 기준, 모르면 null)", example = "서울") String airRegion,
        @Schema(description = "기상청 단기예보 발표 시각(한국 시간)") LocalDateTime forecastBaseTime,
        @Schema(description = "미세먼지 예보를 받지 못한 날이 있는지") boolean partial
) {

    public record Day(
            @Schema(description = "날짜", example = "2026-12-10") LocalDate date,
            @Schema(description = "점수 0~100 (07~21시 평균)", example = "82") int score,
            @Schema(description = "등급 GOOD·NORMAL·BAD·VERY_BAD", example = "GOOD") String grade,
            @Schema(description = "등급 이름", example = "좋음") String gradeLabel,
            @Schema(description = "한 줄 안내 (앞에 \"내일은\" 등을 붙여 읽는다)", example = "산책하기 좋은 날이에요.") String message,
            @Schema(description = "자주 나온 감점 이유 (최대 2개)") List<String> reasons,
            @Schema(description = "최저 기온(℃, 시간별 예보 중)", example = "-2") Double minTemperature,
            @Schema(description = "최고 기온(℃, 시간별 예보 중)", example = "7") Double maxTemperature,
            @Schema(description = "가장 높은 강수확률(%)", example = "30") Integer maxPrecipitationProbability,
            @Schema(description = "그날 오는 것: 비·비/눈·눈·소나기, 없으면 null", example = "비") String precipitation,
            @Schema(description = "미세먼지 예보 (받지 못하면 null)") Air air,
            @Schema(description = "좋은 시간 (고를 시간이 없으면 null, 오늘은 지금 이후만)") BestTime bestTime,
            @Schema(description = "준비물 (최대 3개)", example = "[\"우비\", \"발 닦을 수건\"]") List<String> prep,
            @Schema(description = "시간별 (예보가 있는 시간만)") List<Hour> hours
    ) {
    }

    public record Air(
            @Schema(description = "PM10·PM2.5 예보 중 나쁜 등급 1~4", example = "1") int grade,
            @Schema(description = "등급 이름", example = "좋음") String gradeLabel
    ) {
    }

    public record BestTime(
            @Schema(description = "시작 시(0~23)", example = "13") int startHour,
            @Schema(description = "끝 시(이 시각 전까지)", example = "15") int endHour,
            @Schema(description = "그 시간의 등급", example = "GOOD") String grade
    ) {
    }

    public record Hour(
            @Schema(description = "시(0~23)", example = "15") int hour,
            @Schema(description = "점수 0~100", example = "88") int score,
            @Schema(description = "등급", example = "GOOD") String grade,
            @Schema(description = "기온(℃)", example = "6") Double temperature,
            @Schema(description = "강수확률(%)", example = "20") Integer precipitationProbability,
            @Schema(description = "강수 형태: 없음·비·비/눈·눈·소나기", example = "없음") String precipitation,
            @Schema(description = "1시간 강수량(mm, '1mm 미만'은 0.5)", example = "0") Double rainfallMm,
            @Schema(description = "하늘: 맑음·구름많음·흐림", example = "맑음") String sky
    ) {
    }
}
