-- TSK-DATA-016 (ADR-016): 장소 데이터 출처 구분
-- TOURAPI = 한국관광공사 TourAPI, KCISA = 한국문화정보원 반려동물 동반 문화시설 CSV, NULL = 직접 등록
ALTER TABLE places ADD COLUMN data_source VARCHAR(20);

UPDATE places SET data_source = 'TOURAPI' WHERE public_data_id IS NOT NULL;

CREATE INDEX idx_places_data_source ON places (data_source);
