package com.petspot.api.report;

import com.petspot.api.report.dto.AdminReportResponseDto;
import com.petspot.api.report.dto.ReportApproveRequestDto;
import com.petspot.api.report.dto.ReportRejectRequestDto;
import com.petspot.application.report.AdminReportService;
import com.petspot.domain.report.entity.ReportStatus;
import com.petspot.global.config.SwaggerConfig;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.dto.PageResponse;
import com.petspot.global.error.ErrorCode;
import com.petspot.global.security.CustomUserDetails;
import com.petspot.global.swagger.ApiErrorCodes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * 관리자 제보 처리 (TSK-BE-046). /api/v1/admin/**는 ROLE_ADMIN만 (SecurityConfig).
 */
@Tag(name = "Admin Report API", description = "관리자: 정보 수정 제보 확인·승인·거절")
@RestController
@RequestMapping("/api/v1/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

    private final AdminReportService adminReportService;

    @Operation(
            summary = "제보 목록 (관리자)",
            description = "상태별 제보와 장소의 지금 값. 대기 중은 오래된 것부터, 처리된 것은 최근 처리 순. 대기 수는 status=PENDING의 totalElements.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminReportResponseDto>>> list(
            @RequestParam(defaultValue = "PENDING") ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(adminReportService.list(status, page, size)));
    }

    @Operation(
            summary = "제보 승인 (관리자)",
            description = "제보 값(또는 본문에 준 고친 값)을 장소에 반영. POLICY는 정책 출처 ADMIN, INFO는 칸 잠금, CLOSED는 관리자 숨김 — 공공데이터 동기화가 덮어쓰지 않음.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @PostMapping("/{reportId}/approve")
    @ApiErrorCodes({ErrorCode.REPORT_NOT_FOUND, ErrorCode.REPORT_ALREADY_PROCESSED})
    public ResponseEntity<ApiResponse<AdminReportResponseDto>> approve(
            @AuthenticationPrincipal CustomUserDetails admin,
            @PathVariable UUID reportId,
            @Valid @RequestBody(required = false) ReportApproveRequestDto request) {
        return ResponseEntity.ok(ApiResponse.success(adminReportService.approve(admin.getId(), reportId, request)));
    }

    @Operation(
            summary = "제보 거절 (관리자)",
            description = "장소는 바꾸지 않고 사유를 남긴다. 사유는 제보자의 내 제보에 보인다.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @PostMapping("/{reportId}/reject")
    @ApiErrorCodes({ErrorCode.REPORT_NOT_FOUND, ErrorCode.REPORT_ALREADY_PROCESSED})
    public ResponseEntity<ApiResponse<AdminReportResponseDto>> reject(
            @AuthenticationPrincipal CustomUserDetails admin,
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportRejectRequestDto request) {
        return ResponseEntity.ok(ApiResponse.success(adminReportService.reject(admin.getId(), reportId, request.getReason())));
    }
}
