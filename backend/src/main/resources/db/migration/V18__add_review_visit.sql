-- TSK-BE-044 "같이 다녀왔어요": 리뷰에 함께 간 반려동물의 그때 크기·체중과 실내 출입 여부를 선택으로 남긴다 (ADR-018).
-- 장소의 정책 칸(allowed_sizes 등)은 바꾸지 않고, 장소 상세에서 "방문자 기록"으로 따로 집계한다.
ALTER TABLE reviews
    ADD COLUMN visit_pet_size VARCHAR(20),
    ADD COLUMN visit_pet_weight_kg NUMERIC(4, 1),
    ADD COLUMN visit_indoor VARCHAR(10),
    ADD CONSTRAINT ck_reviews_visit_pet_size CHECK (visit_pet_size IN ('SMALL', 'MEDIUM', 'LARGE')),
    ADD CONSTRAINT ck_reviews_visit_indoor CHECK (visit_indoor IN ('YES', 'NO', 'UNKNOWN')),
    -- 기록은 세 칸이 함께 있거나 함께 없다
    ADD CONSTRAINT ck_reviews_visit_all_or_none CHECK (
        (visit_pet_size IS NULL AND visit_pet_weight_kg IS NULL AND visit_indoor IS NULL)
        OR (visit_pet_size IS NOT NULL AND visit_pet_weight_kg IS NOT NULL AND visit_indoor IS NOT NULL));
