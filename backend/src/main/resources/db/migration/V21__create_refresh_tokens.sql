-- TSK-BE-048: 갱신 토큰 (모바일 앱 로그인 유지, ADR-019).
-- 원문 토큰은 클라이언트에만 있고 DB에는 SHA-256 해시만 저장한다. 쓸 때마다 새로 발급하고 이전 것은 폐기(revoked_at)한다.
-- token_version은 발급 당시 users.token_version: 비밀번호를 바꾸면 버전이 올라 이전 갱신 토큰을 쓸 수 없다.
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    token_version INT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    -- 폐기 이유: ROTATED(갱신으로 교체 — 다시 오면 탈취 의심), LOGOUT, REUSED(탈취 의심으로 일괄 폐기), INVALID(비밀번호 변경·탈퇴)
    revoke_reason VARCHAR(20),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 회원별 폐기·만료 정리용
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);
