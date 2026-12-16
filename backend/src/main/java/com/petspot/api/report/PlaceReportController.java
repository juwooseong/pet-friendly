package com.petspot.api.report;

import com.petspot.api.report.dto.PlaceReportCreateRequestDto;
import com.petspot.api.report.dto.PlaceReportResponseDto;
import com.petspot.application.report.PlaceReportService;
import com.petspot.global.config.SwaggerConfig;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.error.ErrorCode;
import com.petspot.global.security.CustomUserDetails;
import com.petspot.global.swagger.ApiErrorCodes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 장소 정보 수정 제보 (TSK-BE-045, ADR-018)
 */
@Tag(name = "Place Report API", description = "장소 정보 수정 제보 (관리자가 승인한 것만 반영)")
@RestController
@RequiredArgsConstructor
public class PlaceReportController {

    private final PlaceReportService placeReportService;

    @Operation(
            summary = "장소 정보 수정 제보",
            description = "동반 조건(POLICY)·전화·운영시간(INFO)·폐업·동반 중단(CLOSED)을 제보합니다. 관리자가 승인하기 전에는 장소 정보가 바뀌지 않습니다. "
                    + "같은 장소에 대기 중인 제보는 1건, 하루 10건까지. 동물병원·미용은 INFO·CLOSED만.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @PostMapping("/api/v1/places/{placeId}/reports")
    @ApiErrorCodes({ErrorCode.USER_NOT_FOUND, ErrorCode.PLACE_NOT_FOUND, ErrorCode.DUPLICATE_PENDING_REPORT, ErrorCode.REPORT_DAILY_LIMIT})
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ApiResponse<PlaceReportResponseDto>> submit(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID placeId,
            @Valid @RequestBody PlaceReportCreateRequestDto request) {
        PlaceReportResponseDto result = placeReportService.submit(userDetails.getId(), placeId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result));
    }

    @Operation(
            summary = "내 제보 목록",
            description = "내가 보낸 제보를 최신순으로. 상태는 PENDING(대기)·APPROVED(반영됨)·REJECTED(반영 안 됨, 사유 포함).",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @GetMapping("/api/v1/users/me/reports")
    public ResponseEntity<ApiResponse<List<PlaceReportResponseDto>>> getMyReports(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(placeReportService.getMyReports(userDetails.getId())));
    }
}
