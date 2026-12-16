-- TSK-BE-045 정보 수정 제보 (ADR-018). 관리자가 승인한 것만 장소에 반영한다 (승인·반영은 TSK-BE-046).
CREATE TABLE place_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    place_id UUID NOT NULL REFERENCES places(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL CHECK (type IN ('POLICY', 'INFO', 'CLOSED')),
    -- 제보한 값 (종류별로 바꾸자는 칸만). CLOSED는 빈 객체
    proposed JSONB NOT NULL DEFAULT '{}'::jsonb,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    processed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    processed_at TIMESTAMP WITH TIME ZONE,
    reject_reason VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 같은 장소에 대기 중인 제보는 한 사람당 1건 (동시에 보내도 DB가 막는다)
CREATE UNIQUE INDEX uk_place_reports_pending_user_place ON place_reports(user_id, place_id) WHERE status = 'PENDING';
-- 내 제보 목록·하루 제한
CREATE INDEX idx_place_reports_user_created ON place_reports(user_id, created_at DESC);
-- 관리자 상태별 목록 (TSK-BE-046)
CREATE INDEX idx_place_reports_status_created ON place_reports(status, created_at);
