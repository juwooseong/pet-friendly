package com.petspot.api.recommend.dto;

import com.petspot.domain.place.dto.PlaceSearchResponseDto;
import com.petspot.domain.recommend.RecommendGroup;
import com.petspot.domain.recommend.RecommendReason;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/** 맞춤 추천 (TSK-BE-050, ROADMAP v2.1.0 "맞춤 추천 설계") */
@Schema(description = "맞춤 추천: 최대 10곳, 장소마다 점수·이유 코드·묶음")
public record RecommendationResponse(
        @Schema(description = "PET 대표 반려동물 기준 / NO_PET 로그인했지만 반려동물 없음 / GUEST 로그인 전", example = "PET") String mode,
        @Schema(description = "대표 반려동물 (mode=PET일 때만)", nullable = true) Pet pet,
        @Schema(description = "오늘 산책 예보 (받지 못하면 null — 날씨 없이 추천)", nullable = true) Weather weather,
        @Schema(description = "후보를 찾은 반경(km). 10km 안에 10곳이 안 되면 30", example = "10") int radiusKm,
        @Schema(description = "10km에서 부족해 30km로 넓혔는지", example = "false") boolean expanded,
        @Schema(description = "추천 장소, 점수 높은 순") List<Item> places
) {

    public record Pet(
            @Schema(example = "콩이") String name,
            @Schema(description = "SMALL·MEDIUM·LARGE", example = "SMALL") String sizeCategory,
            @Schema(example = "6.2", nullable = true) BigDecimal weightKg) {
    }

    public record Weather(
            @Schema(description = "GOOD·NORMAL·BAD·VERY_BAD", example = "BAD") String grade,
            @Schema(example = "나쁨") String gradeLabel) {
    }

    public record Item(
            @Schema(description = "장소 (검색 응답과 같은 모양, distanceKm 포함)") PlaceSearchResponseDto place,
            @Schema(description = "점수 0~100", example = "72") int score,
            @Schema(description = "이유 코드, 화면에 보일 순서(크기 정보 없음이 있으면 맨 앞, 나머지는 점수 큰 순). "
                    + "SIZE_OK·SIZE_UNKNOWN·NEAR·RAINY_INDOOR·GOOD_WALK·FRESH·VISITED·LIKE_TYPE") List<RecommendReason> reasons,
            @Schema(description = "전체 보기 묶음: RAINY_INDOOR·GOOD_WALK·NEAR·RECENT·SIZE_CHECK·MORE") RecommendGroup group) {
    }
}
