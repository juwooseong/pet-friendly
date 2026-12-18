# 운영 대응 (RUNBOOK)

> v1.0.0 기준. 무엇이 잘못됐을 때 무엇을 확인하고 어떻게 하는지 정리한다. 구성은 [DEPLOYMENT.md](DEPLOYMENT.md), 배치 구조는 [DATA_PIPELINE.md](../3-data/DATA_PIPELINE.md).

---

## 1. 매일 배치 확인

배치는 매일 03:00 KST에 돈다 (약 2~5분).

```bash
docker logs petspot-api --since 24h 2>&1 | grep "BATCH END"
```

정상 예:
```
[BATCH END] place sync: SyncResult[range=2026-11-30~2026-12-01, calls=2, created=0, changed=0, unchanged=0, hidden=0, ... quotaExceeded=false]
[BATCH END] pet policy: SyncResult[targeted=800, applied=800, notProvided=0, failed=0, stopReason=null]
[BATCH END] image backfill: BackfillResult[targeted=0, ...]
```

| 보이는 것 | 뜻 | 할 일 |
|---|---|---|
| `failed=1~몇 개` | TourAPI 일시 오류 (예: `SERVICETIMEOUT_ERROR`) | 없음. 다음 실행에서 다시 조회한다 |
| `quotaExceeded=true` | 일일 호출 한도 초과 → 정책·사진 단계 건너뜀 | 없음. 다음 날 이어서 진행. 계속되면 `pet-policy-max-calls`를 줄인다 |
| `stopReason=...` | 연속 실패 등으로 중단 | 로그의 `fetch failed` 원인 확인 (키 문제면 4장) |
| `BATCH END` 줄이 없음 | 배치가 안 돌았음 | 2장 |
| `targeted=0` (정책) | 조회할 장소가 없음 | 정상 (모두 조회 완료) |

진행 수치는 [DATA_STATUS.md](../3-data/DATA_STATUS.md) 4장 쿼리로 확인한다.

**동물병원·미용 동기화** (03:30, `TSK-DATA-018`·`TSK-DATA-019`. 끄려면 `.env`에 `MOIS_BATCH_ENABLED=false`):
```bash
docker logs petspot-api --since 24h 2>&1 | grep "MOIS SYNC"
```
정상이면 `HOSPITAL`·`SALON` 두 줄 모두 `complete=true`이고 `created`·`updated`·`hidden`이 몇~몇십 곳이다. `[MOIS SYNC] SALON 실패`처럼 보이면 그 업종만 아무것도 바뀌지 않은 것이라 다음 날 다시 돈다(키 문제면 4장, 같은 data.go.kr 키를 쓴다).

**산책 지수** (`TSK-BE-042`, 배치 없음 — 요청이 올 때 받아 1시간 담아 둠):
```bash
docker logs petspot-api --since 1h 2>&1 | grep -E "WALK INDEX|AIRKOREA"
```
`[AIRKOREA] measurements=674`가 한 시간에 한 번쯤 보이면 정상. `[WALK INDEX] … 받지 못함`이 계속되면 홈 카드가 한쪽 정보로만 나오거나(한쪽 실패) 숨는다(둘 다 실패, 503). 키 문제면 4장(같은 data.go.kr 키).

## 2. 배치가 돌지 않을 때

1. 컨테이너가 떠 있는지: `docker compose ps`
2. 설정 확인: `.env`의 `PUBLIC_DATA_BATCH_ENABLED`가 `false`가 아닌지, 프로필이 `prod`인지
   ```bash
   docker exec petspot-api printenv SPRING_PROFILES_ACTIVE PUBLIC_DATA_BATCH_ENABLED TZ
   ```
3. PC가 03:00에 꺼져 있었으면 그날은 건너뛴다. 다음 실행에서 날짜를 이어서 받으므로 데이터 손실은 없다(31일 이상 밀리면 전체 조회).
4. 지금 한 번 돌리기: [DATA_PIPELINE.md](../3-data/DATA_PIPELINE.md) 4장 (로컬 실행).

## 3. 서비스 장애

| 증상 | 확인 | 조치 |
|---|---|---|
| 화면이 안 열림 | `docker compose ps`, `docker logs petspot-web` | `docker compose up -d` |
| 화면은 열리는데 데이터가 안 옴 | `docker logs petspot-api --tail 200` | DB 연결 오류면 `petspot-db` 상태 확인 후 `docker compose restart petspot-api` |
| 지도가 안 보임 | 브라우저 콘솔의 카카오 오류 | 접속 주소가 카카오 콘솔에 등록된 도메인(`localtest.me`)인지, `VITE_KAKAO_MAP_APP_KEY`로 `petspot-web`을 빌드했는지 |
| 상세 화면이 느림 (첫 조회 1~2초) | 정상 | TourAPI에서 상세를 받는 중 (ADR-010) |
| 비밀번호 재설정 메일이 안 감 | `docker logs petspot-api \| grep -i mail` | `MAIL_*` 확인 (Gmail은 앱 비밀번호 필요) |
| 리뷰 사진 업로드 실패 (413) | 10MB 초과 | 화면은 1600px로 줄여 올리므로 보통 발생하지 않음 |

## 4. TourAPI 서비스키 교체 (`TSK-SEC-002`)

1. data.go.kr 마이페이지 → 활용신청 현황 → 한국관광공사 반려동물 동반여행 서비스 → 키 재발급
2. `.env`의 `TOUR_API_SERVICE_KEY`를 새 키로 교체 (로컬 개발은 `application-local.yml`도). 키가 `%2B`·`%3D`가 섞인 Encoding/Decoding 두 형태로 나오면 **Decoding 키**를, 64자리 16진수 한 가지로 나오면 그대로 쓴다 (2026-12 재발급 키는 16진수 형식)
3. `docker compose up -d --no-deps petspot-api` (환경변수 반영)
4. 다음 날 배치 로그에서 `failed=0` 확인. 바로 확인하려면 장소 상세 화면을 처음 여는 장소로 열어 사진·소개가 오는지 본다.

키는 로그·오류 메시지·대화 기록에 원문으로 남기지 않는다.

## 5. 백업과 복구

### 운영 서버 (OCI, 2026-12-15부터)

| 무엇 | 언제 | 어디에 | 보관 |
|---|---|---|---|
| DB(`pg_dump -Fc`) + 리뷰 사진 볼륨(tar) + 방문 통계 DB(Umami `petspot-umami-db`, 떠 있을 때만) | 매일 04:00 (cron, [docker/backup/backup.sh](../../docker/backup/backup.sh)) | 서버 `~/backups` | 7일 |
| 같은 파일 | 같은 때 | OCI Object Storage 버킷 `petspot-backups` (비공개) | 지우지 않음 (하루 약 4 MB, 무료 20 GB) |
| 부트 볼륨 전체 | 매주 일요일 05:00 (UTC, 백업 정책 `petspot-weekly-3`) | OCI 볼륨 백업 | 3주 (무료 백업 5개 안) |

- 업로드는 서버 `.env`의 `BACKUP_PAR_URL`(버킷 **쓰기 전용** 사전 인증 URL, 2031-12-15 만료)로 한다. 서버가 털려도 이 URL로는 백업을 읽거나 지울 수 없다. 만료 전에 OCI 콘솔(버킷 → Pre-Authenticated Requests)에서 새로 만들어 `.env`를 바꾼다.
- 로그: 서버 `~/backups/backup.log` (`backup ok: db …, uploads …, uploaded`). 바로 돌리기: `~/pet-friendly/docker/backup/backup.sh`
- 버킷에서 내려받기: OCI 콘솔 버킷 화면, 또는 `oci os object get --namespace axsthtl1s0su --bucket-name petspot-backups --name <파일> --file <파일>`

```bash
# 운영 서버 복구 (덮어씀 — 주의). 사진은 볼륨에 풀기
docker exec -i petspot-db pg_restore -U petspot -d petspot_db --clean --if-exists < ~/backups/petspot-db-YYYYMMDD-HHMM.dump
docker run --rm -i -v petspot_review_uploads:/u alpine tar xzf - --numeric-owner -C /u < ~/backups/petspot-uploads-YYYYMMDD-HHMM.tgz
# 방문 통계 (Umami)
docker exec -i petspot-umami-db pg_restore -U umami -d umami --clean --if-exists < ~/backups/petspot-umami-YYYYMMDD-HHMM.dump
```

### 로컬 Docker

```bash
# 백업
docker exec petspot-db pg_dump -U petspot -Fc petspot_db > petspot_$(date +%Y%m%d).dump
# 복구 (덮어씀 — 주의)
docker exec -i petspot-db pg_restore -U petspot -d petspot_db --clean < petspot_YYYYMMDD.dump
```
리뷰 사진은 `review_uploads` 볼륨에 있다. 함께 백업하려면 볼륨을 복사한다. 리뷰가 쓰지 않는 사진 파일(삭제·교체된 리뷰의 사진 등)은 매일 04:30 자동으로 지운다(`TSK-BE-040`, 로그 `[REVIEW IMAGE CLEANUP]`).

## 5-1. 관리자 계정과 제보 처리 (`TSK-BE-046`)
관리자는 회원가입으로 만들 수 없다. 운영자가 가입한 계정을 DB에서 지정한다 (ADR-018).
```bash
# 운영 서버
docker exec -it petspot-db psql -U petspot -d petspot_db -c "UPDATE users SET role='ADMIN' WHERE email='관리자 이메일';"
# 해제
docker exec -it petspot-db psql -U petspot -d petspot_db -c "UPDATE users SET role='USER' WHERE email='관리자 이메일';"
```
바꾼 뒤 다시 로그인해야 새 권한이 담긴 토큰을 받는다. 개발 서버 DB(`petspot-dev-db`)에는 `admin@petspot.dev`가 관리자로 지정돼 있다.

- 대기 제보 수: `GET /api/v1/admin/reports?status=PENDING`의 `totalElements`, 또는 `SELECT count(*) FROM place_reports WHERE status='PENDING';`
- 승인한 값은 동기화가 덮어쓰지 않는다: 동반 조건은 `pet_policy_source='ADMIN'`, 전화·운영시간은 `admin_locked_fields`, 폐업은 `admin_hidden_at`.
- 승인을 되돌릴 때: `place_reports.applied_changes`의 `before` 값으로 장소 칸을 되돌리고, 폐업이면 `admin_hidden_at`·`hidden_at`을 비운다(공공데이터에서 숨긴 장소였다면 다음 동기화가 다시 숨김). 잠금을 풀려면 `admin_locked_fields`에서 칸 이름을 뺀다.

## 6. 주기 점검

| 주기 | 할 일 |
|---|---|
| 매일 (선택) | 배치 로그 `BATCH END` 확인 (운영: `ssh oci-arm 'docker logs petspot-api 2>&1 \| grep BATCH'`) |
| 매주 (선택) | 운영 백업 로그 `~/backups/backup.log`(`stats …`가 있는지), GitHub Actions `Uptime` 실패 메일, Umami 화면별 방문 (Tailscale `http://100.108.53.29:3100`) |
| 버전 마감 때 | [DATA_STATUS.md](../3-data/DATA_STATUS.md) 수치 갱신, DB 백업 |
| 2028-09 이전 | TourAPI 활용기간(~2028-09-09) 연장 신청 |
