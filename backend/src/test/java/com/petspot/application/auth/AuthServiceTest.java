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
import com.petspot.domain.user.entity.UserRole;
import com.petspot.domain.user.entity.UserStatus;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.DuplicateEmailException;
import com.petspot.global.error.exception.InvalidCredentialsException;
import com.petspot.global.error.exception.UserNotFoundException;
import com.petspot.global.util.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        given(refreshTokenService.issue(any())).willReturn(new RefreshTokenService.Issued("raw-refresh", 2592000L));
    }

    @Test
    @DisplayName("정상 회원가입 요청 시 이메일 중복 체크, 비밀번호 암호화 및 User 저장 성공")
    void register_Success() {
        // given
        UserRegisterRequestDto request = UserRegisterRequestDto.builder()
                .email("newuser@petspot.com")
                .password("password1234!")
                .nickname("신규유저")
                .build();

        given(userRepository.existsByEmail("newuser@petspot.com")).willReturn(false);
        given(passwordEncoder.encode("password1234!")).willReturn("bcrypt_encoded_hash");

        User mockSavedUser = User.register("newuser@petspot.com", "bcrypt_encoded_hash", "신규유저");

        given(userRepository.save(any(User.class))).willReturn(mockSavedUser);

        // when
        UserRegisterResponseDto response = authService.register(request);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("newuser@petspot.com");
        assertThat(response.getNickname()).isEqualTo("신규유저");
        assertThat(response.getRole()).isEqualTo(UserRole.USER);

        verify(userRepository).existsByEmail("newuser@petspot.com");
        verify(passwordEncoder).encode("password1234!");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("이미 존재(중복)하는 이메일로 회원가입 시 DuplicateEmailException 예외 발생")
    void register_DuplicateEmail_ThrowsException() {
        // given
        UserRegisterRequestDto request = UserRegisterRequestDto.builder()
                .email("existing@petspot.com")
                .password("password1234!")
                .nickname("기존유저")
                .build();

        given(userRepository.existsByEmail("existing@petspot.com")).willReturn(true);

        // when & then
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessage("이미 사용 중인 이메일입니다.");

        verify(userRepository).existsByEmail("existing@petspot.com");
    }

    @Test
    @DisplayName("이미 존재(중복)하는 닉네임으로 회원가입 시 DuplicateNicknameException 예외 발생")
    void register_DuplicateNickname_ThrowsException() {
        // given
        UserRegisterRequestDto request = UserRegisterRequestDto.builder()
                .email("newuser2@petspot.com")
                .password("password1234!")
                .nickname("중복닉네임")
                .build();

        given(userRepository.existsByEmail("newuser2@petspot.com")).willReturn(false);
        given(userRepository.existsByNickname("중복닉네임")).willReturn(true);

        // when & then
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(com.petspot.global.error.exception.DuplicateNicknameException.class)
                .hasMessage("이미 사용 중인 닉네임입니다.");

        verify(userRepository).existsByNickname("중복닉네임");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("존재하는 이메일로 가용성 확인 시 available=false 반환")
    void checkEmailAvailability_ExistingEmail_ReturnsFalse() {
        // given
        given(userRepository.existsByEmail("existing@petspot.com")).willReturn(true);

        // when
        AvailabilityResponseDto response = authService.checkEmailAvailability("existing@petspot.com");

        // then
        assertThat(response.isAvailable()).isFalse();
    }

    @Test
    @DisplayName("존재하지 않는 이메일로 가용성 확인 시 available=true 반환")
    void checkEmailAvailability_NewEmail_ReturnsTrue() {
        // given
        given(userRepository.existsByEmail("new@petspot.com")).willReturn(false);

        // when
        AvailabilityResponseDto response = authService.checkEmailAvailability("new@petspot.com");

        // then
        assertThat(response.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("존재하는 닉네임으로 가용성 확인 시 available=false 반환")
    void checkNicknameAvailability_ExistingNickname_ReturnsFalse() {
        // given
        given(userRepository.existsByNickname("기존닉네임")).willReturn(true);

        // when
        AvailabilityResponseDto response = authService.checkNicknameAvailability("기존닉네임");

        // then
        assertThat(response.isAvailable()).isFalse();
    }

    @Test
    @DisplayName("존재하지 않는 닉네임으로 가용성 확인 시 available=true 반환")
    void checkNicknameAvailability_NewNickname_ReturnsTrue() {
        // given
        given(userRepository.existsByNickname("신규닉네임")).willReturn(false);

        // when
        AvailabilityResponseDto response = authService.checkNicknameAvailability("신규닉네임");

        // then
        assertThat(response.isAvailable()).isTrue();
    }

    @Test
    @DisplayName("정상 이메일 및 비밀번호 로그인 시 JWT Access Token 발급 성공")
    void login_Success() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("active@petspot.com")
                .password("password1234!")
                .build();

        User activeUser = User.register("active@petspot.com", "bcrypt_pwd_hash", "활성유저");

        given(userRepository.findByEmail("active@petspot.com")).willReturn(Optional.of(activeUser));
        given(passwordEncoder.matches("password1234!", "bcrypt_pwd_hash")).willReturn(true);
        given(jwtTokenProvider.generateToken(any(), any(), any(), anyInt())).willReturn("mock.jwt.access.token");
        given(jwtTokenProvider.getExpirationMs()).willReturn(86400000L);
        given(refreshTokenService.issue(activeUser)).willReturn(new RefreshTokenService.Issued("raw-refresh", 2592000L));

        // when
        UserLoginResponseDto response = authService.login(request);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("mock.jwt.access.token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(86400L);
        // 갱신 토큰도 함께 발급 (TSK-BE-048)
        assertThat(response.getRefreshToken()).isEqualTo("raw-refresh");
        assertThat(response.getRefreshExpiresIn()).isEqualTo(2592000L);
    }

    @Test
    @DisplayName("존재하지 않는 회원 이메일로 로그인 시 InvalidCredentialsException 발생")
    void login_NonExistentUser_ThrowsException() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("none@petspot.com")
                .password("password1234!")
                .build();

        given(userRepository.findByEmail("none@petspot.com")).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("비밀번호 불일치 시 InvalidCredentialsException 발생")
    void login_PasswordMismatch_ThrowsException() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("active@petspot.com")
                .password("wrongpassword")
                .build();

        User activeUser = User.register("active@petspot.com", "bcrypt_pwd_hash", "활성유저");

        given(userRepository.findByEmail("active@petspot.com")).willReturn(Optional.of(activeUser));
        given(passwordEncoder.matches("wrongpassword", "bcrypt_pwd_hash")).willReturn(false);

        // when & then
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("탈퇴한 회원(WITHDRAWN) 로그인 시 InvalidCredentialsException 발생")
    void login_WithdrawnUser_ThrowsException() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("withdrawn@petspot.com")
                .password("password1234!")
                .build();

        User withdrawnUser = User.register("withdrawn@petspot.com", "bcrypt_pwd_hash", "탈퇴유저");
        withdrawnUser.withdraw();

        given(userRepository.findByEmail("withdrawn@petspot.com")).willReturn(Optional.of(withdrawnUser));

        // when & then
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("비활성 회원(INACTIVE) 로그인 시 InvalidCredentialsException 발생")
    void login_InactiveUser_ThrowsException() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("inactive@petspot.com")
                .password("password1234!")
                .build();

        User inactiveUser = User.register("inactive@petspot.com", "bcrypt_pwd_hash", "비활성유저");
        inactiveUser.changeStatus(UserStatus.INACTIVE);

        given(userRepository.findByEmail("inactive@petspot.com")).willReturn(Optional.of(inactiveUser));

        // when & then
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    @Test
    @DisplayName("임시 비밀번호로 로그인한 사용자는 requiresPasswordChange=true 로 응답한다")
    void login_TemporaryPasswordUser_RequiresPasswordChangeTrue() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("temp@petspot.com")
                .password("TempPassw0rd!")
                .build();

        User tempPasswordUser = User.register("temp@petspot.com", "bcrypt_temp_hash", "임시유저");
        tempPasswordUser.issueTemporaryPassword("bcrypt_temp_hash");

        given(userRepository.findByEmail("temp@petspot.com")).willReturn(Optional.of(tempPasswordUser));
        given(passwordEncoder.matches("TempPassw0rd!", "bcrypt_temp_hash")).willReturn(true);
        given(jwtTokenProvider.generateToken(any(), any(), any(), anyInt())).willReturn("mock.jwt.access.token");
        given(jwtTokenProvider.getExpirationMs()).willReturn(86400000L);

        // when
        UserLoginResponseDto response = authService.login(request);

        // then
        assertThat(response.isRequiresPasswordChange()).isTrue();
    }

    @Test
    @DisplayName("일반 비밀번호로 로그인한 사용자는 requiresPasswordChange=false 로 응답한다")
    void login_NormalUser_RequiresPasswordChangeFalse() {
        // given
        UserLoginRequestDto request = UserLoginRequestDto.builder()
                .email("active@petspot.com")
                .password("password1234!")
                .build();

        User activeUser = User.register("active@petspot.com", "bcrypt_pwd_hash", "활성유저");

        given(userRepository.findByEmail("active@petspot.com")).willReturn(Optional.of(activeUser));
        given(passwordEncoder.matches("password1234!", "bcrypt_pwd_hash")).willReturn(true);
        given(jwtTokenProvider.generateToken(any(), any(), any(), anyInt())).willReturn("mock.jwt.access.token");
        given(jwtTokenProvider.getExpirationMs()).willReturn(86400000L);

        // when
        UserLoginResponseDto response = authService.login(request);

        // then
        assertThat(response.isRequiresPasswordChange()).isFalse();
    }

    @Test
    @DisplayName("가입된 닉네임으로 아이디 찾기 요청 시 마스킹된 이메일을 반환한다")
    void findId_Success_ReturnsMaskedEmail() {
        // given
        FindIdRequestDto request = FindIdRequestDto.builder()
                .nickname("뽀삐아빠")
                .build();

        User user = User.register("jjoodaeng2@gmail.com", "bcrypt_pwd_hash", "뽀삐아빠");

        given(userRepository.findFirstByNicknameAndStatus("뽀삐아빠", UserStatus.ACTIVE))
                .willReturn(Optional.of(user));

        // when
        FindIdResponseDto response = authService.findId(request);

        // then
        assertThat(response.getMaskedEmail()).isEqualTo("j*********@gmail.com");
    }

    @Test
    @DisplayName("일치하는 닉네임이 없으면 UserNotFoundException 발생")
    void findId_NicknameNotFound_ThrowsException() {
        // given
        FindIdRequestDto request = FindIdRequestDto.builder()
                .nickname("존재하지않는닉네임")
                .build();

        given(userRepository.findFirstByNicknameAndStatus("존재하지않는닉네임", UserStatus.ACTIVE))
                .willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.findId(request))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("정상 비밀번호 변경 요청 시 새 비밀번호로 갱신되고 강제 변경 상태가 해제된다")
    void changePassword_Success() {
        // given
        User user = User.register("active@petspot.com", "old_bcrypt_hash", "활성유저");
        user.issueTemporaryPassword("temp_bcrypt_hash");
        UUID userId = user.getId();

        ChangePasswordRequestDto request = ChangePasswordRequestDto.builder()
                .newPassword("NewPassw0rd!")
                .confirmPassword("NewPassw0rd!")
                .build();

        given(userRepository.findById(userId)).willReturn(Optional.of(user));
        given(passwordEncoder.encode("NewPassw0rd!")).willReturn("new_bcrypt_hash");
        given(refreshTokenService.issue(user)).willReturn(new RefreshTokenService.Issued("new-refresh", 2592000L));

        // when
        ChangePasswordResponseDto response = authService.changePassword(userId, request);

        // then
        assertThat(user.getPasswordHash()).isEqualTo("new_bcrypt_hash");
        assertThat(user.isPasswordChangeRequired()).isFalse();
        // 이전 갱신 토큰은 버전이 달라 못 쓰므로 새 갱신 토큰을 준다 (TSK-BE-048)
        assertThat(response.refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    @DisplayName("새 비밀번호와 확인 비밀번호가 일치하지 않으면 IllegalArgumentException 발생")
    void changePassword_Mismatch_ThrowsException() {
        // given
        UUID userId = UUID.randomUUID();
        ChangePasswordRequestDto request = ChangePasswordRequestDto.builder()
                .newPassword("NewPassw0rd!")
                .confirmPassword("Different1!")
                .build();

        // when & then
        assertThatThrownBy(() -> authService.changePassword(userId, request))
                .isInstanceOf(IllegalArgumentException.class);

        verify(userRepository, never()).findById(any());
    }

    @Test
    @DisplayName("존재하지 않는 사용자 ID로 비밀번호 변경 시 UserNotFoundException 발생")
    void changePassword_UserNotFound_ThrowsException() {
        // given
        UUID userId = UUID.randomUUID();
        ChangePasswordRequestDto request = ChangePasswordRequestDto.builder()
                .newPassword("NewPassw0rd!")
                .confirmPassword("NewPassw0rd!")
                .build();

        given(userRepository.findById(userId)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.changePassword(userId, request))
                .isInstanceOf(UserNotFoundException.class);
    }
}
