# 데이터 현황 (DATA_STATUS)

> **기준: 2026-12-08** (Docker 운영 DB `petspot_db`, v1.0.0 마감, v1.1.0 문화정보원 적재는 1-1장). 버전을 마감하거나 큰 적재 후에 수치를 갱신한다. 조회 쿼리는 아래 4장.

---

## 1. 장소

| 항목 | 수 |
|---|---|
| 노출 장소 | **9,595곳** |
| 숨김 장소 (TourAPI가 숨김) | 36곳 |
| 장소 동기화 진행 날짜 | 2026-12-08 |

### 1-1. 한국문화정보원 장소 (v1.1.0 `TSK-DATA-016`, 2026-12-08 적재)

위 1~2장 수치는 TourAPI 장소 기준(v1.0.0 마감 시점)이다. 문화정보원 CSV(20250324)로 새 장소 **2,162곳**을 더했고, TourAPI 장소 157곳은 비어 있던 정책 칸을 채웠다(그 결과 TourAPI 크기 정보 있음 824 → 830곳). 노출 장소 합계 **11,757곳**.

| 유형 | 장소 | 크기 정보 있음 | 사진 없음 |
|---|---|---|---|
| 음식점·카페 (`CAFE`) | 810 | 804 | 810 |
| 관광지·레포츠 (`PARK`) | 736 | 736 | 736 |
| 숙박 (`HOTEL`) | 406 | 406 | 406 |
| 문화시설 (`CULTURE`) | 210 | 210 | 210 |
| **합계** | **2,162** | **2,156** | **2,162** |

- 문화정보원 데이터에는 사진이 없다 → 상세는 정적 지도(`TSK-FE-035`), 리뷰 사진이 있으면 방문자 사진으로 표시(`TSK-BE-039`·`TSK-FE-036`).
- 주차: 가능 1,841곳, 불가 321곳.

## 2. 유형별 정책·사진

| 유형 | 장소 | 정책 조회 완료 | 크기 정보 있음 | 사진 없음 |
|---|---|---|---|---|
| 관광지·레포츠 (`PARK`) | 829 | 829 | 754 | 36 |
| 음식점·카페 (`CAFE`) | 70 | 70 | 9 | 27 |
| 숙박 (`HOTEL`) | 46 | 46 | 18 | **38** |
| 문화시설 (`CULTURE`) | 24 | 24 | 20 | 3 |
| 쇼핑 (`SHOPPING`) | 8,626 | 8,626 | 23 | 9 |
| **합계** | **9,595** | **9,595** | **824** | **113** |

- **정책**: 노출 장소 모두 조회 완료 (`TSK-DATA-011`, 2026-12-05 완료). 이후 배치는 TourAPI가 수정한 장소만 다시 조회한다.
- **크기 정보**: 824곳 (대형견 허용 확인 723곳). 쇼핑은 정책 문구가 거의 없어 8,626곳 중 23곳.
- **체중 제한** 있는 곳 77곳, **실내 출입** 정보 있는 곳 34곳.
- **사진**: 9,482곳에 대표 사진. 없는 113곳은 TourAPI에 상세 사진도 없음 — 다른 출처 필요 (BACKLOG v1.1 후보).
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
-- 출처별로 보려면 SELECT·GROUP BY에 data_source 추가 (TOURAPI / KCISA)

-- 숨김 장소, 동기화 진행 날짜
SELECT count(*) FROM places WHERE hidden_at IS NOT NULL;
SELECT last_synced_date FROM public_data_sync_state;
```

실행: `docker exec -it petspot-db psql -U petspot -d petspot_db`
