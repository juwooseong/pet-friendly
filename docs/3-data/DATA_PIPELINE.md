# 공공데이터 수집 파이프라인 (DATA_PIPELINE)

> v1.0.0 기준. 코드: `backend/src/main/java/com/petspot/infrastructure/publicdata/`. 운영 중 확인·대응은 [RUNBOOK.md](../5-operations/RUNBOOK.md).

---

## 1. 전체 흐름

```mermaid
flowchart TD
    Cron["매일 03:00 KST<br/>TourDataBatch"] --> S1
    S1["1단계 장소 동기화<br/>petTourSyncList2<br/>마지막 동기화 날짜 ~ 오늘"] --> S2
    S2["2단계 반려동물 정책<br/>detailPetTour2<br/>최대 800곳"] --> S3
    S3["3단계 사진 보강<br/>detailCommon2·detailImage2<br/>대표 사진 없는 장소 최대 100곳"]
    S1 -->|신규·변경| DB[(places)]
    S1 -->|showflag=0| Hide["hidden_at 기록<br/>(삭제 안 함)"]
    S2 --> DB
    S3 --> DB
    View["사용자가 상세 화면을 처음 열 때<br/>PlaceDetailEnrichmentService"] -->|detailCommon2·Intro2·Image2| DB
```

## 2. 단계별 설명

### 1단계 장소 동기화 — `TourPlaceSyncService` (ADR-014, `TSK-DATA-012`)
- `public_data_sync_state`의 마지막 날짜부터 오늘까지 **날짜별로** 바뀐 장소를 받는다. 마지막 날은 하루 겹쳐 받는다(겹쳐도 안전).
- 노출 장소: 등록·갱신. TourAPI 수정 시각이 새로우면 정책·상세 조회 시각을 비워 다시 받게 한다.
- 숨김 장소(`showflag=0`): `hidden_at` 기록 → 검색·지도·홈·정책 조회에서 제외. 리뷰·즐겨찾기 때문에 지우지 않고, 다시 노출되면 복구.
- 모든 날짜를 받았을 때만 진행 날짜를 옮긴다. 진행 날짜가 없거나 31일 넘게 밀리면 전체 목록을 받는다(약 101회 호출).
- 일일 한도 초과면 2·3단계를 건너뛴다.

### 2단계 반려동물 정책 — `TourPetPolicySyncService` (ADR-009, `TSK-DATA-010`·`011`)
- 정책을 아직 조회하지 않았거나 정보가 바뀐 장소를 **쇼핑이 아닌 장소 먼저, 최근 등록 순**으로 최대 800곳 조회.
- `TourApiPetPolicyParser`가 문장을 해석해 허용 크기·체중 제한·실내외 등을 채우고, 원문과 해석 결과를 `pet_policy_detail`에 보존.
- 근거가 없으면 `null` 유지 (ADR-007). 관리자 입력 정책(`pet_policy_source=ADMIN`)은 덮어쓰지 않는다.
- 실패한 장소는 조회 시각을 남기지 않아 다음 실행에서 다시 시도한다.

### 3단계 사진 보강 — `TourPlaceImageBackfillService` (`TSK-DATA-013`)
- 대표 사진이 없고 상세를 아직 받지 않은 장소의 상세를 미리 받는다(쇼핑 아닌 장소 먼저, 최대 100곳).
- 상세 사진 첫 장을 대표 사진으로 쓴다. http 주소는 https로.

### 상세 지연 적재 — `PlaceDetailEnrichmentService` (ADR-010)
- 상세 화면을 처음 열 때 소개·운영시간·부가 정보·사진을 받아 저장하고 `detail_synced_at`을 기록한다.
- 외부 호출은 조회 트랜잭션 밖에서 하고, 저장만 별도 트랜잭션으로 한다. 실패해도 상세 조회는 정상 응답한다.

## 3. 설정 (`application.yml` → `public-data.batch`)

| 설정 | 기본 | 설명 |
|---|---|---|
| `enabled` | 로컬 `false`, Docker(prod) `true` | 매일 자동 실행. Docker에서 끄려면 `.env`에 `PUBLIC_DATA_BATCH_ENABLED=false` |
| `cron` | `0 0 3 * * *` | 매일 03:00 (KST) |
| `sync-place-list` | `true` | `false`면 1단계 건너뜀 |
| `sync-since` | `""` | 첫 실행 기준일 `yyyyMMdd` (비우면 전체) |
| `pet-policy-max-calls` | `800` | 하루 정책 조회 수. `0`이면 정책 단계 생략 |
| `image-backfill-max-places` | `100` | 사진 보강 장소 수 |
| `pet-policy-call-delay-ms` | `100` | 정책 호출 간격 |

## 4. 수동 1회 실행 (로컬)

```bash
cd backend
./gradlew bootRun --args="--spring.profiles.active=local --spring.main.web-application-type=none \
  --spring.devtools.restart.enabled=false \
  --public-data.batch.run-on-startup=true --public-data.batch.exit-after-run=true"
```
- 장소 동기화 없이 정책만: `--public-data.batch.sync-place-list=false`
- 정책 없이 동기화만: `--public-data.batch.pet-policy-max-calls=0`
- **주의**: `--spring.devtools.restart.enabled=false`를 빼면 실행 중 DevTools 재시작으로 배치가 두 번 돈다 (2026-11-19 실제로 약 900회 중복 호출).

## 5. 적재 이력

| 날짜 | 내용 | 결과 |
|---|---|---|
| 2026-09-14 | 최소 파이프라인 검증 (5건) | 정책 필드 `null` 유지, 중복 방지 확인 |
| 2026-11-19 | 전국 초기 적재 (`areaBasedList2`) | 9,630곳, 좌표 결측 0, 실패 0. 정책 812곳 |
| 2026-11-23 | 정책 순서 변경 후 비쇼핑 우선 조회 | 쇼핑 아닌 장소 991곳 완료 |
| 2026-11-23 | 증분 동기화 전환, Docker 배치 켬 | 11/19~23 변경 12곳 재조회 표시 |
| 2026-11-24 ~ | 매일 자동 실행 | 하루 800곳 정책 조회 (쇼핑) |
