package com.petspot.application.auth;

import com.petspot.domain.user.entity.RefreshToken;
import com.petspot.domain.user.entity.User;
import com.petspot.domain.user.entity.UserStatus;
import com.petspot.domain.user.repository.RefreshTokenRepository;
import com.petspot.domain.user.repository.UserRepository;
import com.petspot.global.error.exception.InvalidRefreshTokenException;
import com.petspot.global.util.SecureTokens;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.ZonedDateTime;

/**
 * 갱신 토큰 발급·회전·폐기 (TSK-BE-048, ADR-019).
 * <ul>
 *   <li>쓸 때마다 폐기하고 새로 발급한다(회전). 이미 폐기된 토큰이 다시 오면 탈취로 보고 그 회원의 갱신 토큰을 모두 폐기한다.</li>
 *   <li>비밀번호 변경·재설정으로 회원의 토큰 버전이 오르면 이전 갱신 토큰은 쓸 수 없다. 활성 회원만 갱신할 수 있다.</li>
 * </ul>
 * 로그아웃한 토큰이 다시 오면 401만 돌려준다(탈취로 보지 않음).
 * 클라이언트는 갱신 요청을 한 번에 하나씩 보내야 한다: 같은 토큰으로 두 번 갱신하면 두 번째는 탈취로 처리된다.
 */
@Slf4j
@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final Duration ttl;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository,
                               UserRepository userRepository,
                               @Value("${app.auth.refresh-token-ttl-days:30}") long ttlDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.ttl = Duration.ofDays(ttlDays);
    }

    /** 발급한 갱신 토큰 원문과 만료까지 남은 초 */
    public record Issued(String token, long expiresInSeconds) {
    }

    /** 갱신 결과: 회원과 새 갱신 토큰 */
    public record Rotation(User user, Issued refreshToken) {
    }

    /** 로그인·비밀번호 변경 때 새 갱신 토큰을 발급한다 (그 회원의 만료된 토큰은 정리) */
    @Transactional
    public Issued issue(User user) {
        ZonedDateTime now = ZonedDateTime.now();
        refreshTokenRepository.deleteExpiredByUserId(user.getId(), now);
        String raw = SecureTokens.newToken(TOKEN_BYTES);
        refreshTokenRepository.save(RefreshToken.issue(
                user.getId(), SecureTokens.sha256(raw), user.getTokenVersion(), now, now.plus(ttl)));
        return new Issued(raw, ttl.toSeconds());
    }

    /**
     * 갱신 토큰을 확인하고 폐기한 뒤 새 토큰을 발급한다.
     * 거절하면서 한 폐기(탈취 의심 시 전체 폐기 포함)는 되돌리지 않는다.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken) {
        ZonedDateTime now = ZonedDateTime.now();
        RefreshToken token = refreshTokenRepository.findByTokenHashForUpdate(SecureTokens.sha256(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (token.isRevoked()) {
            // 갱신으로 교체된 토큰이 다시 왔다 = 누군가 이전 토큰을 갖고 있다 → 이 회원의 갱신 토큰을 모두 폐기
            if (token.wasRotated()) {
                int revoked = refreshTokenRepository.revokeAllByUserId(token.getUserId(), now, RefreshToken.RevokeReason.REUSED);
                log.warn("[AUTH REFRESH REUSED] Rotated refresh token reused, revoked all {} tokens: userId={}", revoked, token.getUserId());
            }
            throw new InvalidRefreshTokenException();
        }
        if (token.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(token.getUserId()).orElse(null);
        if (user == null || user.getStatus() != UserStatus.ACTIVE || user.getTokenVersion() != token.getTokenVersion()) {
            token.revoke(now, RefreshToken.RevokeReason.INVALID);
            log.info("[AUTH REFRESH REJECTED] Inactive user or password changed: userId={}", token.getUserId());
            throw new InvalidRefreshTokenException();
        }

        token.revoke(now, RefreshToken.RevokeReason.ROTATED);
        return new Rotation(user, issue(user));
    }

    /** 로그아웃: 그 갱신 토큰만 폐기한다. 없거나 이미 폐기된 토큰이어도 조용히 끝낸다 */
    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(SecureTokens.sha256(rawToken))
                .ifPresent(token -> token.revoke(ZonedDateTime.now(), RefreshToken.RevokeReason.LOGOUT));
    }
}
