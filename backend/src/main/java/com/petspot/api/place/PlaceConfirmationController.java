package com.petspot.api.place;

import com.petspot.api.place.dto.PlaceConfirmationResponseDto;
import com.petspot.application.place.PlaceConfirmationService;
import com.petspot.global.config.SwaggerConfig;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.error.ErrorCode;
import com.petspot.global.security.CustomUserDetails;
import com.petspot.global.swagger.ApiErrorCodes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * 정보 최신성: "아직 그대로예요" 확인 (TSK-BE-049)
 */
@Tag(name = "Place API", description = "장소 검색·상세")
@RestController
@RequiredArgsConstructor
public class PlaceConfirmationController {

    private final PlaceConfirmationService placeConfirmationService;

    @Operation(
            summary = "장소 정보가 아직 그대로예요",
            description = "다녀와 보니 장소 정보가 그대로라고 확인합니다. 마지막 확인일이 오늘로 바뀝니다. "
                    + "한 장소에 하루 한 번(같은 날 다시 누르면 바꾸지 않고 alreadyConfirmedToday=true), 하루 30곳까지. "
                    + "달라졌다면 이 API 대신 정보 수정 제보(POST /api/v1/places/{placeId}/reports)를 보냅니다.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @PostMapping("/api/v1/places/{placeId}/confirmations")
    @ApiErrorCodes({ErrorCode.USER_NOT_FOUND, ErrorCode.PLACE_NOT_FOUND, ErrorCode.CONFIRM_DAILY_LIMIT})
    public ResponseEntity<ApiResponse<PlaceConfirmationResponseDto>> confirm(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable UUID placeId) {
        return ResponseEntity.ok(ApiResponse.success(placeConfirmationService.confirm(userDetails.getId(), placeId)));
    }
}
