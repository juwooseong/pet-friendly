# 테스트 (TESTING)

> v1.0.0 기준. 테스트 작성 규칙은 [RULES.md](RULES.md) 2.3.

---

## 1. 테스트 종류

| 종류 | 도구 | 위치 | 규모 (2026-12-01, 코드 기준 집계) |
|---|---|---|---|
| 백엔드 단위·통합 | JUnit 5, Spring Boot Test, **실DB**(PostgreSQL+PostGIS) | `backend/src/test` | 58개 테스트 클래스, 테스트 메서드 257개 (매개변수 테스트 펼치면 약 290건) |
| 프런트 단위·컴포넌트 | Vitest, Vue Test Utils, jsdom | `frontend/src/**/*.spec.ts` | 21개 파일, 161건 |
| 모바일 앱 단위·화면 | Jest(`jest-expo`), React Native Testing Library | `mobile/__tests__/*-test.ts(x)` | `TSK-APP-001`부터. 실행·규칙은 [mobile/README.md](../../mobile/README.md) |
| E2E | Playwright (Chromium) | `frontend/e2e/*.e2e.ts` | 리뷰 흐름 (회원가입 → 로그인 → 장소 → 리뷰), 주변 편의 흐름 (동물병원 검색·상세, 산책 예보 카드 — 가짜 응답, TSK-QA-005), 사용자 참여 흐름 (같이 다녀왔어요 → 방문자 기록, 제보 → 관리자 승인·거절 → 상세·내 제보, TSK-QA-006) |

- **공간 쿼리·정렬은 실DB 통합 테스트**로 검증한다. Hibernate 6에서 `ST_DWithin` 템플릿 파싱 오류를 실DB 테스트로만 잡을 수 있었던 경험에서 정한 규칙이다 (`TSK-QA-001`).
- TourAPI는 실제 응답을 저장한 fixture로 오프라인 테스트한다. 실제 호출 테스트는 키가 있을 때만 도는 opt-in (기본 skip 2건).

## 2. 테스트 DB 분리

| DB | 용도 |
|---|---|
| `petspot_db` | 개발·운영 데이터 (테스트가 건드리지 않음) |
| `petspot_test` | 백엔드 테스트 (`docker/postgres/init-postgis.sql`이 생성) |
| `petspot_e2e` | E2E (`frontend/e2e/prepare-db.mjs`가 생성, 실행마다 비우고 시드) |

모두 `petspot-db` 컨테이너(호스트 5433)에 있다. **테스트 전에 `docker compose up -d petspot-db`가 떠 있어야 한다.**

## 3. 실행 방법

```bash
# 백엔드 전체
cd backend && ./gradlew test
# 특정 테스트만
./gradlew test --tests "*PlaceSearchSizeAndDistanceIntegrationTest"

# 프런트 단위 테스트 (npx vitest 대신 반드시 npm test — 아래 주의)
cd frontend && npm test
# 타입 검사 + 빌드
npm run build

# 모바일 앱 (타입 검사·린트·Jest)
cd mobile && npm run typecheck && npm run lint && npm test

# E2E (백엔드 8090, 프런트 3100을 자동으로 띄움)
npm run e2e

# OCI 서버: 8090은 상시 개발 백엔드가, petspot-db는 운영 DB가 쓰고 있으므로 반드시 둘 다 바꾼다
E2E_DB_CONTAINER=petspot-dev-db E2E_BACKEND_PORT=8190 npm run e2e
```

- E2E 관리자는 회원가입 뒤 E2E DB에서 역할을 `ADMIN`으로 바꿔 만든다 (운영 RUNBOOK 5-1과 같은 방식).
- Playwright Chromium은 시스템 라이브러리가 필요하다. 새 Linux 서버에서는 한 번 `sudo npx playwright install-deps chromium` 후 `npx playwright install chromium`.

**주의**
- Windows에서 소문자 드라이브 경로(`d:\`)로 열면 `npx vitest`가 실패한다. `npm test`는 실제 경로 표기로 바꿔 실행하므로 문제없다 (`TSK-QA-004`).
- 바꾼 부분에 해당하는 테스트만 돌리고, 같은 테스트를 두 번 돌리지 않는다. 전체 확인은 CI가 한다.

## 4. CI (GitHub Actions)

`.github/workflows/ci.yml` — `main`·`feature/**` push, `main` PR, 수동 실행 시 4개 작업 병렬:

| 작업 | 내용 |
|---|---|
| Backend tests | `.github/scripts/start-db.sh`로 같은 PostGIS 이미지·이름·포트로 DB 실행 → `./gradlew test` |
| Frontend tests & build | `npm ci` → `npm test` → `npm run build` |
| Mobile app (Expo) | `npm ci` → `npm run typecheck` → `npm run lint` → `npm test` |
| E2E (Playwright) | DB 실행 → 백엔드 컴파일 → `npm run e2e` |

실패하면 테스트 리포트·Playwright 리포트를 아티팩트로 7일 보관한다.
