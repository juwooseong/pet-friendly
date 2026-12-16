package com.petspot.application.auth;

import com.petspot.api.auth.dto.AvailabilityResponseDto;
import com.petspot.api.auth.dto.ChangePasswordRequestDto;
import com.petspot.api.auth.dto.ChangePasswordResponseDto;
import com.petspot.api.auth.dto.FindIdRequestDto;
import com.petspot.api.auth.dto.FindIdResponseDto;
import com.petspot.api.auth.dto.UserLoginRequestDto;
import com.petspot.api.auth.dto.UserLoginResponseDto;
import com.petspot.api.auth.dto.UserRegisterRequestDto;
import com.petspot.api.auth.dto.UserRegisterResponseDto;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.entity.UserStatus;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.DuplicateEmailException;
import com.petspot.global.error.exception.DuplicateNicknameException;
import com.petspot.global.error.exception.InvalidCredentialsException;
import com.petspot.global.error.exception.UserNotFoundException;
import com.petspot.global.util.EmailMasker;
import com.petspot.global.util.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 회원가입 및 인증 서비스
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;

    /**
     * 회원가입 비즈니스 로직 수행
     *
     * @param request 회원가입 요청 DTO
     * @return 회원가입 완료 응답 DTO
     */
    @Transactional
    public UserRegisterResponseDto register(UserRegisterRequestDto request) {
        log.info("[AUTH REGISTER] Registration attempt for email: {}", request.getEmail());

        // 1. 이메일 중복 검사
        if (userRepository.existsByEmail(request.getEmail())) {
            log.warn("[AUTH REGISTER FAILED] Duplicate email: {}", request.getEmail());
            throw new DuplicateEmailException();
        }

        // 1-1. 닉네임 중복 검사
        if (userRepository.existsByNickname(request.getNickname())) {
            log.warn("[AUTH REGISTER FAILED] Duplicate nickname: {}", request.getNickname());
            throw new DuplicateNicknameException();
        }

        // 2. 비밀번호 BCrypt 암호화
        String passwordHash = passwordEncoder.encode(request.getPassword());

        // 3. User 정적 팩토리 메서드로 엔티티 생성 (기본값: USER, ACTIVE, LOCAL)
        User newUser = User.register(request.getEmail(), passwordHash, request.getNickname());

        // 4. DB 저장
        User savedUser = userRepository.save(newUser);
        log.info("[AUTH REGISTER SUCCESS] User registered successfully: id={}, email={}", savedUser.getId(), savedUser.getEmail());

        // 5. Response DTO 반환
        return UserRegisterResponseDto.from(savedUser);
    }

    /**
     * 이메일 사용 가능 여부를 확인한다 (회원가입 실시간 중복확인용).
     * 이 결과는 참고용이며, 최종 중복 검사는 {@link #register} 호출 시점에 다시 수행된다.
     *
     * @param email 확인할 이메일
     * @return 사용 가능 여부 응답 DTO
     */
    @Transactional(readOnly = true)
    public AvailabilityResponseDto checkEmailAvailability(String email) {
        boolean available = !userRepository.existsByEmail(email);
        return AvailabilityResponseDto.builder().available(available).build();
    }

    /**
     * 닉네임 사용 가능 여부를 확인한다 (회원가입 실시간 중복확인용).
     * 이 결과는 참고용이며, 최종 중복 검사는 {@link #register} 호출 시점에 다시 수행된다.
     *
     * @param nickname 확인할 닉네임
     * @return 사용 가능 여부 응답 DTO
     */
    @Transactional(readOnly = true)
    public AvailabilityResponseDto checkNicknameAvailability(String nickname) {
        boolean available = !userRepository.existsByNickname(nickname);
        return AvailabilityResponseDto.builder().available(available).build();
    }

    /**
     * 로그인 인증 처리 및 JWT 토큰 발급
     *
     * @param request 로그인 요청 DTO (email, password)
     * @return JWT Access Token·갱신 토큰 응답 DTO
     */
    @Transactional
    public UserLoginResponseDto login(UserLoginRequestDto request) {
        log.info("[AUTH LOGIN] Login attempt for email: {}", request.getEmail());

        // 1. 이메일 기반 회원 존재 여부 확인
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> {
                    log.warn("[AUTH LOGIN FAILED] Email not found: {}", request.getEmail());
                    return new InvalidCredentialsException();
                });

        // 2. 계정 활성화 상태 확인 (ACTIVE 만 로그인 가능)
        if (user.getStatus() != UserStatus.ACTIVE) {
            log.warn("[AUTH LOGIN FAILED] Inactive or withdrawn status: status={}, email={}", user.getStatus(), request.getEmail());
            throw new InvalidCredentialsException();
        }

        // 3. 비밀번호 BCrypt 검증
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("[AUTH LOGIN FAILED] Password mismatch for email: {}", request.getEmail());
            throw new InvalidCredentialsException();
        }

        // 4. JWT Access Token + 갱신 토큰 발급 (TSK-BE-048)
        UserLoginResponseDto response = tokenResponse(user, refreshTokenService.issue(user));

        log.info("[AUTH LOGIN SUCCESS] JWT Token generated for userId: {}", user.getId());

        // 5. Response DTO 반환 (임시 비밀번호 로그인인 경우 강제 비밀번호 변경 필요 여부 및 사용자 정보 포함)
        return response;
    }

    /**
     * 갱신 토큰으로 새 액세스 토큰과 새 갱신 토큰을 발급한다 (TSK-BE-048). 쓴 갱신 토큰은 폐기된다.
     * 응답 모양은 로그인과 같다.
     */
    public UserLoginResponseDto refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        log.info("[AUTH REFRESH SUCCESS] Tokens rotated for userId: {}", rotation.user().getId());
        return tokenResponse(rotation.user(), rotation.refreshToken());
    }

    /** 로그아웃: 이 기기의 갱신 토큰을 폐기한다. 액세스 토큰은 만료될 때까지 남으므로 클라이언트가 지운다 */
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private UserLoginResponseDto tokenResponse(User user, RefreshTokenService.Issued refresh) {
        return UserLoginResponseDto.builder()
                .accessToken(issueAccessToken(user))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .refreshToken(refresh.token())
                .refreshExpiresIn(refresh.expiresInSeconds())
                .requiresPasswordChange(user.isPasswordChangeRequired())
                .user(UserLoginResponseDto.UserSummaryDto.from(user))
                .build();
    }

    /**
     * 닉네임으로 가입된 계정의 마스킹된 이메일을 조회한다 (아이디 찾기)
     *
     * @param request 아이디 찾기 요청 DTO (nickname)
     * @return 마스킹된 이메일 응답 DTO
     */
    @Transactional(readOnly = true)
    public FindIdResponseDto findId(FindIdRequestDto request) {
        log.info("[AUTH FIND ID] Find-id attempt for nickname");

        User user = userRepository.findFirstByNicknameAndStatus(request.getNickname(), UserStatus.ACTIVE)
                .orElseThrow(() -> {
                    log.warn("[AUTH FIND ID FAILED] No matching active user for given nickname");
                    return new UserNotFoundException("일치하는 회원 정보를 찾을 수 없습니다.");
                });

        log.info("[AUTH FIND ID SUCCESS] Matched userId: {}", user.getId());

        return FindIdResponseDto.builder()
                .maskedEmail(EmailMasker.mask(user.getEmail()))
                .build();
    }

    /**
     * 로그인한 사용자의 비밀번호를 변경한다.
     * 강제 변경 상태(passwordChangeRequired)인 사용자는 이 메서드로 상태를 해제한다.
     * 변경하면 이전에 발급한 토큰이 모두 무효화되고(TSK-SEC-001), 요청한 기기에는 새 토큰을 돌려준다.
     *
     * @param userId  현재 로그인한 사용자 ID
     * @param request 비밀번호 변경 요청 DTO (newPassword, confirmPassword)
     * @return 새 Access Token
     */
    @Transactional
    public ChangePasswordResponseDto changePassword(UUID userId, ChangePasswordRequestDto request) {
        log.info("[AUTH CHANGE PASSWORD] Change password attempt for userId: {}", userId);

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            log.warn("[AUTH CHANGE PASSWORD FAILED] New password and confirmation do not match: userId={}", userId);
            throw new IllegalArgumentException("새 비밀번호와 비밀번호 확인이 일치하지 않습니다.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException());

        String newPasswordHash = passwordEncoder.encode(request.getNewPassword());
        user.completePasswordChange(newPasswordHash);

        log.info("[AUTH CHANGE PASSWORD SUCCESS] Password changed for userId: {}", userId);

        String accessToken = issueAccessToken(user);
        // 토큰 버전이 올라 이전 갱신 토큰은 쓸 수 없으므로, 이 기기에는 새 갱신 토큰도 준다 (TSK-BE-048)
        RefreshTokenService.Issued refresh = refreshTokenService.issue(user);
        return new ChangePasswordResponseDto(accessToken, "Bearer", jwtTokenProvider.getExpirationMs() / 1000,
                refresh.token(), refresh.expiresInSeconds());
    }

    private String issueAccessToken(User user) {
        return jwtTokenProvider.generateToken(
                user.getId().toString(),
                user.getEmail(),
                user.getRole().name(),
                user.getTokenVersion()
        );
    }
}
