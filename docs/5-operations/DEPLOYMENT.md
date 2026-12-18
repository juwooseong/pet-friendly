# 실행·배포 (DEPLOYMENT)

> 2026-12-15부터 **운영은 OCI 서버**(https://petspot.kr, 8장)에서 한다. 1~7장의 로컬 PC Docker Compose는 개발·확인용이며 공공데이터 배치는 끈다. 자동 배포(CD)는 v2.0 후보.

---

## 1. 구성

| 컨테이너 | 이미지 | 호스트 포트 | 역할 |
|---|---|---|---|
| `petspot-web` | Nginx 1.27 + Vue 빌드 결과 (`frontend/Dockerfile`, Node 24로 빌드) | 80 | 화면, `/api`·`/swagger-ui`를 백엔드로 프록시 |
| `petspot-api` | Java 17 JRE + Spring Boot jar (`backend/Dockerfile`) | 8081 | API, 매일 03:00 공공데이터 배치 (`prod` 프로필) |
| `petspot-db` | `postgis/postgis:17-3.5` | 5433 | DB (`petspot_db`, `petspot_test`) |
| `petspot-redis` | `redis:7-alpine` | 6379 | v1.0에서는 사용하지 않음 (v2.0 캐싱 대비) |

**볼륨**: `postgres_data`(DB), `redis_data`, `review_uploads`(리뷰 사진 `/app/uploads` — 컨테이너를 다시 만들어도 남음)

접속: `http://localtest.me` / Swagger: `http://localtest.me/swagger-ui/index.html`
(카카오 지도는 콘솔에 등록된 도메인에서만 동작하고 `localhost`는 등록할 수 없어, 127.0.0.1로 연결되는 `localtest.me`를 쓴다.)

## 2. 처음 실행

```bash
# 1. 환경변수 파일 만들기
cp .env.example .env      # 값 채우기 (아래 표)

# 2. 전체 빌드·실행
docker compose up -d --build

# 3. 상태 확인
docker compose ps
docker logs -f petspot-api
```

첫 실행 시 Flyway가 V1~V15를 적용한다. 장소 데이터는 다음 03:00 배치부터 채워진다 (바로 채우려면 [DATA_PIPELINE.md](../3-data/DATA_PIPELINE.md) 4장 수동 실행, 처음이면 `sync-since` 없이 전체 조회).

## 3. 환경변수 (`.env`, git에 올리지 않음)

| 변수 | 필수 | 설명 |
|---|---|---|
| `DB_USERNAME`, `DB_PASSWORD`, `DB_PORT` | `DB_PASSWORD` 필수 | DB 계정 (기본 사용자 `petspot`, 포트 5433) |
| `JWT_SECRET` | 필수 | JWT 서명 키 (32바이트 이상) |
| `TOUR_API_SERVICE_KEY` | 배치에 필요 | data.go.kr TourAPI 키 (Decoding 키) |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | 비밀번호 찾기에 필요 | SMTP (기본 Gmail 587) |
| `FRONTEND_BASE_URL` | - | 재설정 메일 링크의 사이트 주소 (기본 `http://localtest.me`) |
| `PUBLIC_DATA_BATCH_ENABLED` | - | 매일 배치 (기본 `true`) |
| `VITE_KAKAO_MAP_APP_KEY` | 지도에 필요 | 카카오 JavaScript 키 (**프런트 빌드 시 포함**되므로 바꾸면 `petspot-web` 재빌드) |
| `WEB_PORT`, `API_PORT`, `REDIS_PORT` | - | 호스트 포트 |

## 4. 다시 배포

```bash
git pull
# 프런트만 바뀐 경우 (--no-deps 없으면 백엔드도 재시작됨)
docker compose up -d --build --no-deps petspot-web
# 백엔드만
docker compose up -d --build --no-deps petspot-api
# 전체
docker compose up -d --build
```
DB 마이그레이션은 백엔드가 시작할 때 자동으로 적용된다.

## 5. 로컬 개발 (Docker 없이 앱만)

| 대상 | 명령 | 주소 |
|---|---|---|
| DB | `docker compose up -d petspot-db` | 5433 |
| 백엔드 | `cd backend && ./gradlew bootRun --args="--spring.profiles.active=local"` | 8080 |
| 프런트 | `cd frontend && npm install && npm run dev` | `http://localtest.me:3000` (`/api`는 8080으로 프록시) |

- 로컬 설정은 `backend/src/main/resources/application-local.yml` (git에 올리지 않음): DB 접속, TourAPI 키, 메일.
- 로컬에서는 공공데이터 배치가 꺼져 있다.

## 6. 버전 태그

릴리스할 때 `main`에서 태그를 단다. 절차는 [ROADMAP.md](../6-project/ROADMAP.md) 1장.

```bash
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin v1.0.0
```

## 7. 알려진 사항

- Spring Boot 플러그인 3.2.2는 Gradle 9와 맞지 않는다. Gradle wrapper를 9로 올릴 때는 Spring Boot도 함께 올린다.
- `package-lock.json`이 npm 11 기준이라 프런트 빌드 이미지는 Node 24를 쓴다.
- Docker DB는 처음에 개발 DB를 `pg_dump`로 복사해 만들었고, 이후 두 DB는 따로 움직인다.

## 8. 운영 서버 (OCI)

서버 정보·접속·기본 설정은 [OCI_SERVER.md](OCI_SERVER.md). 운영은 로컬용 `docker-compose.yml` 대신 **`docker-compose.prod.yml`** 을 쓴다.

| 로컬 (`docker-compose.yml`) | 운영 (`docker-compose.prod.yml`) |
|---|---|
| 웹 80, API 8081, DB 5433, Redis 6379를 호스트에 공개 | **Caddy(`petspot-proxy`)의 80·443만** 공개. 나머지는 내부 네트워크 |
| `postgis/postgis:17-3.5` (amd64만 있음) | `imresamu/postgis:17-3.5` (arm64 포함, 같은 구성) |
| http://localtest.me | https://petspot.kr (Caddy가 Let's Encrypt 인증서 자동 발급·갱신, 80 → 443) |
| Swagger 공개 | Swagger·`/v3/api-docs`는 Caddy에서 404 |
| `JAVA_TOOL_OPTIONS` 기본 `-Xmx512m` | 기본 `-Xmx1g` |

```bash
# 서버에서 (처음)
git clone https://github.com/juwooseong/pet-friendly.git && cd pet-friendly
cp .env.prod.example .env && chmod 600 .env     # 값 채우기
docker compose -f docker-compose.prod.yml up -d --build

# 다시 배포
git pull && docker compose -f docker-compose.prod.yml up -d --build
```

- 도메인은 `petspot.kr`(호스팅케이알, 2026-12-17 등록, DNS A `@`·`www` → 서버 예약 공인 IP `129.225.204.237`). `www.petspot.kr`은 `petspot.kr`로 보낸다. 서버 `.env`: `SITE_DOMAIN=petspot.kr`.
- 옛 도메인 DuckDNS `petspot.duckdns.org`(2026-12-15 ~ 12-17)는 내렸다. 도메인을 다시 옮길 때는 서버 `.env`의 `SITE_EXTRA_DOMAINS`(옛 도메인, 검색 제외)·`CORS_EXTRA_ORIGINS`로 옛 주소를 잠시 함께 내보낸다.
- 백업·가동 감시는 [RUNBOOK.md](RUNBOOK.md) 5·6장. 가동 감시는 `.github/workflows/uptime.yml`(매시 7분·37분, 실패하면 GitHub 메일. 정각·30분은 GitHub 예약 실행이 밀려 피함).
- **공공데이터 배치는 한 곳에서만 켠다.** 운영 서버에서 켜면 로컬 `.env`에서 `PUBLIC_DATA_BATCH_ENABLED=false`, `MOIS_BATCH_ENABLED=false` (같은 서비스키의 하루 호출 한도를 나눠 쓰게 됨).
- **웹 방문 통계 Umami** (`TSK-INF-010`, ADR-021)는 [docker-compose.stats.yml](../../docker-compose.stats.yml)로 따로 띄운다(필수 값이 없을 때 운영 compose 배포까지 멈추지 않게). 운영 compose 네트워크 `petspot_default`에 붙어 있어 운영 compose를 먼저 띄운다.
  - 공개는 Caddy의 `https://petspot.kr/stats/p.js`(추적 스크립트)와 `/stats/api/c`(수집)뿐, 그 밖의 `/stats/*`는 404. 이름은 광고 차단기에 덜 막히게 바꿨다(`TRACKER_SCRIPT_NAME`·`COLLECT_API_ENDPOINT`).
  - 관리 화면은 Tailscale 주소에만: `http://100.108.53.29:3100` (`.env`의 `UMAMI_ADMIN_BIND`). 컨테이너 2개, 메모리 상한 512 MB·256 MB(평소 약 110 MB·40 MB).
  - 처음: `.env`에 `UMAMI_DB_PASSWORD`·`UMAMI_APP_SECRET`·`UMAMI_ADMIN_BIND` → `docker compose -f docker-compose.stats.yml up -d` → Caddyfile이 바뀌었으면 `docker compose -f docker-compose.prod.yml up -d --force-recreate --no-deps petspot-proxy`(파일 하나를 묶은 것이라 `git pull` 뒤 `caddy reload`로는 새 파일이 안 보임) → 관리 화면에서 첫 계정 `admin`/`umami`의 비밀번호를 바로 바꾸고, 사이트 `petspot.kr`을 추가해 웹사이트 ID를 받는다(웹 연결 `TSK-FE-050`에 씀). 2026-12-18 실행·비밀번호 변경·등록 완료: `petspot.kr` = `a68be5be-f6a2-481a-b660-f737df0c0727`(비밀값 아님, 페이지에 그대로 들어감). 웹은 `frontend/.env.production`의 `VITE_UMAMI_WEBSITE_ID`·`VITE_UMAMI_DOMAIN`으로 운영 빌드에서만, 그 도메인에서만 스크립트를 넣는다([analytics.ts](../../frontend/src/utils/analytics.ts)). 행동 이벤트: `search`(유형·검색어 유무만), `place-view`, `review-submit`, `report-submit`, `favorite-add`, `share`(방법), `directions` — 장소 id만 함께 보낸다.
  - **서버를 다시 켠 뒤**: Docker가 Tailscale보다 먼저 뜨면 `petspot-umami`가 그 주소에 포트를 묶지 못해 멈춰 있을 수 있다. `docker ps`에 없으면 `docker compose -f docker-compose.stats.yml up -d`.
  - 올리기: 릴리스 노트를 보고 이미지 태그를 바꾼 뒤 같은 명령. DB 구조는 Umami가 시작할 때 스스로 맞춘다(그 전에 백업).
- 카카오 개발자 콘솔 Web 플랫폼(JavaScript SDK 도메인)에 `https://petspot.kr`이 있어야 지도가 뜬다. 앱 지도 탭도 `https://petspot.kr/embed/map`을 연다.
- 서버 `.env`는 운영용 DB 비밀번호·JWT 키를 새로 만든 것이다. 사본은 로컬 `.secrets/oci/server.env`(git 제외).

**첫 배포 (2026-12-15)**
- 로컬 DB를 `pg_dump -Fc`로 떠서 서버 `petspot-db`에 `pg_restore --no-owner --no-privileges`로 복원 (장소 27,943·회원 8·리뷰 2, Flyway V17). `tiger`·`topology` 스키마가 이미 있다는 오류 3건은 PostGIS 초기화와 겹친 것이라 무시해도 된다.
- 리뷰 사진 볼륨은 `tar --numeric-owner`로 옮김 (`petspot_review_uploads`, 소유자 uid 1001 유지).
- 확인: http → https 308, 인증서 발급, 검색·병원 검색·산책 예보·리뷰 사진·SPA 새로고침 200, Swagger 404, 5432·5433·6379·8080·8081 외부에서 닫힘.
- 로컬 `.env`는 `PUBLIC_DATA_BATCH_ENABLED=false`, `MOIS_BATCH_ENABLED=false`로 바꿨다. 이후 로컬 DB는 운영과 따로 움직인다.
