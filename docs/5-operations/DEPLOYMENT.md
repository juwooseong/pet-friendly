# 실행·배포 (DEPLOYMENT)

> v1.0.0 기준. 현재는 **로컬 PC의 Docker Compose**로 운영한다. 클라우드 배포(CD)는 v2.0 후보. 배포에 쓸 OCI 서버는 준비됨 ([OCI_SERVER.md](OCI_SERVER.md)).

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
