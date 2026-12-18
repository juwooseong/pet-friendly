package com.petspot.api.area;

import com.petspot.api.area.dto.AreaListResponse;
import com.petspot.api.area.dto.AreaPageResponse;
import com.petspot.api.area.dto.PlaceAreaResponse;
import com.petspot.application.area.AreaService;
import com.petspot.global.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** 지역×유형 모음 (TSK-BE-051, ADR-022). 로그인 없이 — 검색엔진이 읽는 공개 페이지의 데이터 */
@Tag(name = "Area API", description = "지역×유형 모음 (검색에 잘 보이기)")
@RestController
@RequiredArgsConstructor
public class AreaController {

    private final AreaService areaService;

    @Operation(summary = "지역 모음 목록",
            description = "장소 주소를 시도·시군구로 나눠 장소가 3곳 이상인 지역×유형만. 옛 시도 이름(강원도·전라북도)과 "
                    + "광주광역시·전라남도(→ 전남광주통합특별시)는 지금 이름으로 모은다. 10분마다 다시 센다.")
    @GetMapping("/api/v1/areas")
    public ResponseEntity<ApiResponse<AreaListResponse>> list() {
        return ResponseEntity.ok(ApiResponse.success(areaService.listAreas()));
    }

    @Operation(summary = "시도 전체 모음", description = "예: /api/v1/areas/seoul/cafe. 장소가 없으면 404 AREA_001")
    @GetMapping("/api/v1/areas/{sido}/{type}")
    public ResponseEntity<ApiResponse<AreaPageResponse>> sido(
            @Parameter(example = "seoul") @PathVariable String sido,
            @Parameter(example = "cafe") @PathVariable String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return ResponseEntity.ok(ApiResponse.success(areaService.getArea(sido, null, type, page, size)));
    }

    @Operation(summary = "시군구 모음",
            description = "예: /api/v1/areas/seoul/gangnam-gu/cafe. 동반 조건 요약, 장소 목록(크기 정보가 있는 곳 → 평점 → 리뷰 수 → 사진), "
                    + "같은 지역 다른 유형, 같은 시도 다른 시군구. indexable=false(3곳 미만)이면 화면이 noindex")
    @GetMapping("/api/v1/areas/{sido}/{sigungu}/{type}")
    public ResponseEntity<ApiResponse<AreaPageResponse>> sigungu(
            @Parameter(example = "seoul") @PathVariable String sido,
            @Parameter(example = "gangnam-gu") @PathVariable String sigungu,
            @Parameter(example = "cafe") @PathVariable String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return ResponseEntity.ok(ApiResponse.success(areaService.getArea(sido, sigungu, type, page, size)));
    }

    @Operation(summary = "장소의 지역 경로",
            description = "상세 화면 \"홈 › 서울 › 강남구 › 카페\"용. 주소를 읽을 수 없으면 data=null. 없는 장소는 404")
    @GetMapping("/api/v1/places/{placeId}/area")
    public ResponseEntity<ApiResponse<PlaceAreaResponse>> placeArea(@PathVariable UUID placeId) {
        return ResponseEntity.ok(ApiResponse.success(areaService.placeArea(placeId).orElse(null)));
    }
}
