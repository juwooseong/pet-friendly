package com.petspot.api.auth;

import com.petspot.api.auth.dto.AvailabilityResponseDto;
import com.petspot.api.auth.dto.ChangePasswordRequestDto;
import com.petspot.api.auth.dto.ChangePasswordResponseDto;
import com.petspot.api.auth.dto.FindIdRequestDto;
import com.petspot.api.auth.dto.RefreshTokenRequestDto;
import com.petspot.api.auth.dto.FindIdResponseDto;
import com.petspot.api.auth.dto.FindPasswordRequestDto;
import com.petspot.api.auth.dto.ResetPasswordRequestDto;
import com.petspot.api.auth.dto.UserLoginRequestDto;
import com.petspot.api.auth.dto.UserLoginResponseDto;
import com.petspot.api.auth.dto.UserRegisterRequestDto;
import com.petspot.api.auth.dto.UserRegisterResponseDto;
import com.petspot.application.auth.AuthService;
import com.petspot.application.auth.PasswordResetService;
import com.petspot.global.dto.ApiResponse;
import com.petspot.global.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import com.petspot.global.config.SwaggerConfig;
import com.petspot.global.error.ErrorCode;
import com.petspot.global.swagger.ApiErrorCodes;

/**
 * 인증 및 회원가입 REST Controller
 */
@Tag(name = "Auth API", description = "회원가입 및 JWT 인증 API")
@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @Operation(
            summary = "신규 회원가입",
            description = "이메일, 비밀번호, 닉네임을 입력받아 신규 회원을 등록합니다."
    )
    @PostMapping("/register")
    @ApiErrorCodes({ErrorCode.DUPLICATE_EMAIL, ErrorCode.DUPLICATE_NICKNAME})
    @ResponseStatus(HttpStatus.CREATED) // 실제 응답 코드(201)를 Swagger 문서에 반영
    public ResponseEntity<ApiResponse<UserRegisterResponseDto>> register(
            @Valid @RequestBody UserRegisterRequestDto request) {

        log.info("POST /api/v1/auth/register called with email: {}", request.getEmail());

        UserRegisterResponseDto result = authService.register(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result));
    }

    @Operation(
            summary = "이메일 사용 가능 여부 확인 (실시간 중복확인)",
            description = "회원가입 화면에서 이메일 중복 여부를 실시간으로 확인합니다. " +
                    "이 응답은 참고용이며, 최종 중복 검사는 실제 회원가입(POST /register) 시점에 다시 수행됩니다."
    )
    @GetMapping("/check-email")
    public ResponseEntity<ApiResponse<AvailabilityResponseDto>> checkEmail(
            @RequestParam
            @NotBlank(message = "이메일은 필수 입력값입니다.")
            @Email(message = "올바른 이메일 형식이 아닙니다.")
            String email) {

        log.info("GET /api/v1/auth/check-email called");

        AvailabilityResponseDto result = authService.checkEmailAvailability(email);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @Operation(
            summary = "닉네임 사용 가능 여부 확인 (실시간 중복확인)",
            description = "회원가입 화면에서 닉네임 중복 여부를 실시간으로 확인합니다. " +
                    "이 응답은 참고용이며, 최종 중복 검사는 실제 회원가입(POST /register) 시점에 다시 수행됩니다."
    )
    @GetMapping("/check-nickname")
    public ResponseEntity<ApiResponse<AvailabilityResponseDto>> checkNickname(
            @RequestParam
            @NotBlank(message = "닉네임은 필수 입력값입니다.")
            @Size(min = 2, max = 50, message = "닉네임은 2자 이상 50자 이하이어야 합니다.")
            String nickname) {

        log.info("GET /api/v1/auth/check-nickname called");

        AvailabilityResponseDto result = authService.checkNicknameAvailability(nickname);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @Operation(
            summary = "로그인 및 JWT 토큰 발급",
            description = "이메일과 비밀번호를 검증하여 JWT Access Token을 발급합니다."
    )
    @PostMapping("/login")
    @ApiErrorCodes({ErrorCode.INVALID_CREDENTIALS})
    public ResponseEntity<ApiResponse<UserLoginResponseDto>> login(
            @Valid @RequestBody UserLoginRequestDto request) {

        log.info("POST /api/v1/auth/login called with email: {}", request.getEmail());

        UserLoginResponseDto result = authService.login(request);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @Operation(
            summary = "토큰 갱신",
            description = "로그인·갱신 응답의 갱신 토큰으로 새 액세스 토큰과 새 갱신 토큰을 받습니다(응답은 로그인과 같음). "
                    + "쓴 갱신 토큰은 폐기되므로 응답의 새 갱신 토큰을 저장하세요. 같은 갱신 토큰을 두 번 쓰면 탈취로 보고 "
                    + "이 계정의 갱신 토큰을 모두 폐기하니, 갱신 요청은 한 번에 하나씩 보내세요. "
                    + "만료·폐기되었거나 비밀번호를 바꾼 뒤면 401(AUTH_007) — 다시 로그인합니다."
    )
    @PostMapping("/refresh")
    @ApiErrorCodes({ErrorCode.INVALID_REFRESH_TOKEN})
    public ResponseEntity<ApiResponse<UserLoginResponseDto>> refresh(
            @Valid @RequestBody RefreshTokenRequestDto request) {

        log.info("POST /api/v1/auth/refresh called");

        return ResponseEntity.ok(ApiResponse.success(authService.refresh(request.refreshToken())));
    }

    @Operation(
            summary = "로그아웃",
            description = "이 기기의 갱신 토큰을 폐기합니다. 없거나 이미 폐기된 토큰이어도 성공으로 응답합니다. "
                    + "액세스 토큰은 서버에 저장하지 않으므로 클라이언트가 지웁니다."
    )
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @Valid @RequestBody RefreshTokenRequestDto request) {

        log.info("POST /api/v1/auth/logout called");

        authService.logout(request.refreshToken());

        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @Operation(
            summary = "아이디(이메일) 찾기",
            description = "가입 시 등록한 닉네임으로 계정을 조회하여 마스킹된 이메일 주소를 반환합니다. 일치하는 계정이 없으면 404를 반환합니다."
    )
    @PostMapping("/find-id")
    @ApiErrorCodes({ErrorCode.USER_NOT_FOUND})
    public ResponseEntity<ApiResponse<FindIdResponseDto>> findId(
            @Valid @RequestBody FindIdRequestDto request) {

        log.info("POST /api/v1/auth/find-id called");

        FindIdResponseDto result = authService.findId(request);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @Operation(
            summary = "비밀번호 찾기 (재설정 링크 발송)",
            description = "가입된 이메일이면 30분 동안 한 번 쓸 수 있는 비밀번호 재설정 링크를 메일로 보냅니다. "
                    + "요청만으로는 비밀번호가 바뀌지 않습니다. 계정 존재 여부와 무관하게 항상 동일한 성공 응답을 반환하며, "
                    + "같은 계정은 15분에 3회까지만 발송합니다(초과해도 같은 응답)."
    )
    @PostMapping("/find-password")
    public ResponseEntity<ApiResponse<Void>> findPassword(
            @Valid @RequestBody FindPasswordRequestDto request) {

        log.info("POST /api/v1/auth/find-password called");

        passwordResetService.requestReset(request.getEmail());

        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @Operation(
            summary = "비밀번호 재설정",
            description = "비밀번호 찾기 메일 링크의 토큰으로 새 비밀번호를 설정합니다. 링크는 1회용이며, "
                    + "성공하면 이 계정의 기존 로그인(토큰)이 모두 무효화됩니다."
    )
    @PostMapping("/reset-password")
    @ApiErrorCodes({ErrorCode.INVALID_PASSWORD_RESET_TOKEN})
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDto request) {

        log.info("POST /api/v1/auth/reset-password called");

        passwordResetService.resetPassword(request);

        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @Operation(
            summary = "비밀번호 변경",
            description = "현재 로그인한 사용자의 비밀번호를 변경합니다. 임시 비밀번호로 로그인한 사용자는 다른 API 이용 전 반드시 호출해야 합니다. "
                    + "변경하면 이전에 발급한 토큰은 모두 무효화되므로, 이후 요청에는 응답의 새 토큰을 사용합니다.",
            security = @SecurityRequirement(name = SwaggerConfig.SECURITY_SCHEME_NAME)
    )
    @PatchMapping("/password")
    @ApiErrorCodes({ErrorCode.USER_NOT_FOUND})
    public ResponseEntity<ApiResponse<ChangePasswordResponseDto>> changePassword(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody ChangePasswordRequestDto request) {

        log.info("PATCH /api/v1/auth/password called by userId: {}", userDetails.getId());

        return ResponseEntity.ok(ApiResponse.success(authService.changePassword(userDetails.getId(), request)));
    }
}
