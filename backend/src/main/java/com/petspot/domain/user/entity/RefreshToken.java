package com.petspot.domain.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * 갱신 토큰 (TSK-BE-048, ADR-019).
 * <p>원문은 클라이언트만 갖고 DB에는 SHA-256 해시만 저장한다. 한 번 쓰면 폐기하고 새 토큰을 발급한다(회전).
 * 로그아웃한 토큰이 다시 오는 것은 탈취로 보지 않는다(재시도일 수 있음). 발급 당시 회원의 토큰 버전을 함께 저장해, 비밀번호를 바꾸면(버전 증가) 이전 갱신 토큰은 쓸 수 없다.
 */
@Entity
@Table(name = "refresh_tokens")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    @Column(name = "expires_at", nullable = false)
    private ZonedDateTime expiresAt;

    /** 회전·로그아웃·탈취 의심으로 폐기된 시각. null이면 아직 쓸 수 있을 수 있다. */
    @Column(name = "revoked_at")
    private ZonedDateTime revokedAt;

    /** 폐기 이유. 갱신으로 교체된(ROTATED) 토큰이 다시 오면 탈취로 본다 */
    @Enumerated(EnumType.STRING)
    @Column(name = "revoke_reason", length = 20)
    private RevokeReason revokeReason;

    public enum RevokeReason {
        /** 갱신으로 새 토큰에 자리를 넘김 */
        ROTATED,
        /** 로그아웃 */
        LOGOUT,
        /** 교체된 토큰이 다시 와서 탈취로 보고 일괄 폐기 */
        REUSED,
        /** 비밀번호 변경·탈퇴로 더 쓸 수 없음 */
        INVALID
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private ZonedDateTime createdAt;

    private RefreshToken(UUID userId, String tokenHash, int tokenVersion, ZonedDateTime now, ZonedDateTime expiresAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.tokenVersion = tokenVersion;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    public static RefreshToken issue(UUID userId, String tokenHash, int tokenVersion, ZonedDateTime now, ZonedDateTime expiresAt) {
        return new RefreshToken(userId, tokenHash, tokenVersion, now, expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(ZonedDateTime now) {
        return !now.isBefore(expiresAt);
    }

    /** 갱신으로 교체된 토큰인가 (다시 오면 탈취 의심) */
    public boolean wasRotated() {
        return revokeReason == RevokeReason.ROTATED;
    }

    public void revoke(ZonedDateTime now, RevokeReason reason) {
        if (revokedAt == null) {
            revokedAt = now;
            revokeReason = reason;
        }
    }
}
