package com.petspot.api.recommend;

import com.petspot.api.recommend.dto.RecommendationResponse;
import com.petspot.application.recommend.RecommendationService;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 맞춤 추천 (TSK-BE-050). 로그인하지 않아도 된다(그때는 크기 없이 위치·날씨로) */
@Tag(name = "Recommendation API", description = "홈 맞춤 추천")
@Validated
@RestController
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @Operation(
            summary = "맞춤 추천",
            description = "대표 반려동물 크기·체중으로 들어갈 수 있는 곳을 거리·오늘 산책 예보·최신성·방문 기록·즐겨찾기 유형으로 "
                    + "점수를 매겨 최대 10곳(같은 유형 4곳까지). 10km 안에 후보가 10곳보다 적으면 30km. 병원·미용 제외. "
                    + "크기 정보가 없는 곳은 빼지 않고 SIZE_UNKNOWN·SIZE_CHECK 묶음. 로그인 전이면 mode=GUEST(크기 없이), "
                    + "반려동물이 없으면 NO_PET. 산책 예보를 받지 못하면 weather=null로 날씨 없이 추천한다."
    )
    @GetMapping("/api/v1/recommendations")
    public ResponseEntity<ApiResponse<RecommendationResponse>> recommend(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Parameter(description = "위도 (한국 33~39)", example = "37.5563")
            @RequestParam @DecimalMin(value = "33.0", message = "위도는 33~39 사이여야 합니다.")
            @DecimalMax(value = "39.0", message = "위도는 33~39 사이여야 합니다.") double lat,
            @Parameter(description = "경도 (한국 124~132)", example = "126.9229")
            @RequestParam @DecimalMin(value = "124.0", message = "경도는 124~132 사이여야 합니다.")
            @DecimalMax(value = "132.0", message = "경도는 124~132 사이여야 합니다.") double lng) {
        return ResponseEntity.ok(ApiResponse.success(
                recommendationService.recommend(userDetails != null ? userDetails.getId() : null, lat, lng)));
    }
}
