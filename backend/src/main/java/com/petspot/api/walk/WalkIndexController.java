package com.petspot.api.walk;

import com.petspot.api.walk.dto.WalkForecastResponse;
import com.petspot.api.walk.dto.WalkIndexResponse;
import com.petspot.application.walk.WalkForecastService;
import com.petspot.application.walk.WalkIndexService;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.error.ErrorCode;
import com.petspot.global.swagger.ApiErrorCodes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 산책 지수(TSK-BE-042)·산책 예보(TSK-BE-043) REST Controller. 로그인 없이 부를 수 있다.
 */
@Tag(name = "Walk Index API", description = "오늘 산책 지수 (기상청 초단기실황 + 에어코리아 미세먼지), 산책 예보 (단기예보 + 미세먼지 예보)")
@RestController
@Validated
@RequiredArgsConstructor
public class WalkIndexController {

    private final WalkIndexService walkIndexService;
    private final WalkForecastService walkForecastService;

    @Operation(
            summary = "산책 지수 조회",
            description = "위치의 기온·강수·바람(기상청 초단기실황)과 가장 가까운 측정소의 미세먼지(에어코리아)로 0~100점, "
                    + "4단계 등급(GOOD·NORMAL·BAD·VERY_BAD), 한 줄 안내와 감점 이유를 돌려줍니다. "
                    + "한쪽 정보를 받지 못하면 있는 정보로만 계산하고 partial=true. 둘 다 받지 못하면 503. "
                    + "날씨는 격자별, 미세먼지는 전국 단위로 서버에서 1시간 담아 둡니다."
    )
    @GetMapping("/api/v1/walk-index")
    @ApiErrorCodes({ErrorCode.WALK_INDEX_UNAVAILABLE})
    public ResponseEntity<ApiResponse<WalkIndexResponse>> getWalkIndex(
            @Parameter(description = "위도 (한국 33~39)", example = "37.5665")
            @RequestParam @DecimalMin(value = "33.0", message = "위도는 33~39 사이여야 합니다.")
            @DecimalMax(value = "39.0", message = "위도는 33~39 사이여야 합니다.") double lat,
            @Parameter(description = "경도 (한국 124~132)", example = "126.9780")
            @RequestParam @DecimalMin(value = "124.0", message = "경도는 124~132 사이여야 합니다.")
            @DecimalMax(value = "132.0", message = "경도는 124~132 사이여야 합니다.") double lng) {
        return ResponseEntity.ok(ApiResponse.success(walkIndexService.getWalkIndex(lat, lng)));
    }

    @Operation(
            summary = "산책 예보 조회 (오늘·내일·모레)",
            description = "기상청 단기예보(격자, 시간별 기온·강수·바람)와 에어코리아 미세먼지 예보(가장 가까운 측정소의 권역)로 "
                    + "시간마다 산책 지수와 같은 감점표로 점수를 내고, 날마다 07~21시 평균 점수·등급·자주 나온 이유·좋은 시간(이어진 두 시간, "
                    + "오늘은 지금 이후)·준비물을 돌려줍니다. 미세먼지 예보가 없는 날은 날씨로만 계산하고 partial=true. "
                    + "날씨 예보를 받지 못하면 503. 서버에서 날씨 3시간·미세먼지 예보 1시간 담아 둡니다."
    )
    @GetMapping("/api/v1/walk-forecast")
    @ApiErrorCodes({ErrorCode.WALK_INDEX_UNAVAILABLE})
    public ResponseEntity<ApiResponse<WalkForecastResponse>> getWalkForecast(
            @Parameter(description = "위도 (한국 33~39)", example = "37.5665")
            @RequestParam @DecimalMin(value = "33.0", message = "위도는 33~39 사이여야 합니다.")
            @DecimalMax(value = "39.0", message = "위도는 33~39 사이여야 합니다.") double lat,
            @Parameter(description = "경도 (한국 124~132)", example = "126.9780")
            @RequestParam @DecimalMin(value = "124.0", message = "경도는 124~132 사이여야 합니다.")
            @DecimalMax(value = "132.0", message = "경도는 124~132 사이여야 합니다.") double lng) {
        return ResponseEntity.ok(ApiResponse.success(walkForecastService.getForecast(lat, lng)));
    }
}
