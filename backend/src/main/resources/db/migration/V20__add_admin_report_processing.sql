-- TSK-BE-046 관리자 제보 처리 (ADR-018)
-- 관리자가 숨긴 장소(폐업 제보 승인): 공공데이터 동기화가 다시 보이게 하지 않는다
ALTER TABLE places ADD COLUMN admin_hidden_at TIMESTAMP WITH TIME ZONE;
-- 관리자가 확인한 칸 (예: ["phone", "operatingHours"]): 공공데이터 동기화가 덮어쓰지 않는다.
-- 동반 조건은 기존 규칙대로 pet_policy_source = 'ADMIN'으로 지킨다
ALTER TABLE places ADD COLUMN admin_locked_fields JSONB;
-- 승인으로 바뀐 칸의 이전 값·새 값 {"phone": {"before": "...", "after": "..."}} (되돌리기용)
ALTER TABLE place_reports ADD COLUMN applied_changes JSONB;
