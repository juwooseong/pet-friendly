-- TSK-BE-049: 정보 최신성.
-- 마지막 확인일 = 공식 정보 기준일(public_data_modified_at)과 방문자 확인일(last_confirmed_at) 중 늦은 날 (응답에서 계산).
-- 방문자 확인일은 승인된 제보 반영, 같이 다녀왔어요 기록이 있는 리뷰, "아직 그대로예요" 확인 중 가장 늦은 때.
ALTER TABLE places ADD COLUMN last_confirmed_at TIMESTAMP WITH TIME ZONE;

-- "아직 그대로예요" 확인: 한 회원이 한 장소에 하루(한국 날짜) 한 번
CREATE TABLE place_confirmations (
    id UUID PRIMARY KEY,
    place_id UUID NOT NULL REFERENCES places (id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    confirmed_on DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT uk_place_confirmations_user_place_day UNIQUE (user_id, place_id, confirmed_on)
);

-- 회원별 하루 확인 수 (하루 상한)
CREATE INDEX idx_place_confirmations_user_day ON place_confirmations (user_id, confirmed_on);

-- 지금까지의 승인된 제보·방문 기록으로 채운다
UPDATE places p
SET last_confirmed_at = s.confirmed_at
FROM (
    SELECT place_id, MAX(confirmed_at) AS confirmed_at
    FROM (
        SELECT place_id, processed_at AS confirmed_at
        FROM place_reports
        WHERE status = 'APPROVED' AND processed_at IS NOT NULL
        UNION ALL
        SELECT place_id, created_at
        FROM reviews
        WHERE deleted = FALSE AND visit_pet_size IS NOT NULL
    ) u
    GROUP BY place_id
) s
WHERE p.id = s.place_id;
