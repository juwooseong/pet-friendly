# 데이터 현황 (DATA_STATUS)

> **기준: 2026-12-01** (Docker 운영 DB `petspot_db`). 버전을 마감하거나 큰 적재 후에 수치를 갱신한다. 조회 쿼리는 아래 4장.

---

## 1. 장소

| 항목 | 수 |
|---|---|
| 노출 장소 | **9,596곳** |
| 숨김 장소 (TourAPI가 숨김) | 35곳 |
| 장소 동기화 진행 날짜 | 2026-12-01 |

## 2. 유형별 정책·사진

| 유형 | 장소 | 정책 조회 완료 | 크기 정보 있음 | 사진 없음 |
|---|---|---|---|---|
| 관광지·레포츠 (`PARK`) | 829 | 829 | 754 | 36 |
| 음식점·카페 (`CAFE`) | 70 | 70 | 9 | 27 |
| 숙박 (`HOTEL`) | 47 | 47 | 18 | **39** |
| 문화시설 (`CULTURE`) | 24 | 24 | 20 | 3 |
| 쇼핑 (`SHOPPING`) | 8,626 | 5,500 | 18 | 9 |
| **합계** | **9,596** | **6,470** | **819** | **114** |

- **정책**: 쇼핑 아닌 장소는 모두 조회 완료. 쇼핑 남은 3,126곳은 하루 800곳씩 2026-12-05 완료 예상 (`TSK-DATA-011`).
- **크기 정보**: 819곳 (대형견 허용 확인 720곳). 쇼핑은 정책 문구가 거의 없어 5,500곳 중 18곳.
- **체중 제한** 있는 곳 75곳, **실내 출입** 정보 있는 곳 34곳.
- **사진**: 9,482곳에 대표 사진. 없는 114곳은 TourAPI에 상세 사진도 없음 — 다른 출처 필요 (BACKLOG v1.1 후보).
- **사진 라이선스** (전체 장소 기준): 공공누리 제3유형 8,939곳, 제1유형 565곳, 유형 없음 127곳.

## 3. 사용자 데이터

| 항목 | 수 |
|---|---|
| 회원 | 8 (개발·테스트 계정) |
| 리뷰 | 2 |

## 4. 수치 조회 쿼리

```sql
-- 유형별 정책·사진
SELECT category,
       count(*)                                         AS total,
       count(pet_policy_synced_at)                      AS policy_done,
       count(allowed_sizes)                             AS with_size,
       count(*) FILTER (WHERE image_url IS NULL)        AS no_image
FROM places
WHERE public_data_id IS NOT NULL AND hidden_at IS NULL
GROUP BY category ORDER BY total DESC;

-- 숨김 장소, 동기화 진행 날짜
SELECT count(*) FROM places WHERE hidden_at IS NOT NULL;
SELECT last_synced_date FROM public_data_sync_state;
```

실행: `docker exec -it petspot-db psql -U petspot -d petspot_db`
