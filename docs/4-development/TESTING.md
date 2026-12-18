# 테스트 (TESTING)

> v1.0.0 기준. 테스트 작성 규칙은 [RULES.md](RULES.md) 2.3.

---

## 1. 테스트 종류

| 종류 | 도구 | 위치 | 규모 (2026-12-01, 코드 기준 집계) |
|---|---|---|---|
| 백엔드 단위·통합 | JUnit 5, Spring Boot Test, **실DB**(PostgreSQL+PostGIS) | `backend/src/test` | 58개 테스트 클래스, 테스트 메서드 257개 (매개변수 테스트 펼치면 약 290건) |
| 프런트 단위·컴포넌트 | Vitest, Vue Test Utils, jsdom | `frontend/src/**/*.spec.ts` | 21개 파일, 161건 |
| 모바일 앱 단위·화면 | Jest(`jest-expo`), React Native Testing Library | `mobile/__tests__/*-test.ts(x)` | `TSK-APP-001`부터. 실행·규칙은 [mobile/README.md](../../mobile/README.md) |
| E2E | Playwright (Chromium) | `frontend/e2e/*.e2e.ts` | 리뷰 흐름 (회원가입 → 로그인 → 장소 → 리뷰), 주변 편의 흐름 (동물병원 검색·상세, 산책 예보 카드 — 가짜 응답, TSK-QA-005), 사용자 참여 흐름 (같이 다녀왔어요 → 방문자 기록, 제보 → 관리자 승인·거절 → 상세·내 제보, TSK-QA-006), 믿을 수 있는 정보·맞춤 추천 (오래된 정보 → 그대로예요 → 오늘·방문자 확인, 로그인 전/소형견 회원 추천·전체 보기 묶음, TSK-QA-008), 검색에 잘 보이기 (지역 둘러보기 → 모음 → 상세 지역 경로 → 모음, 3곳 미만·없는 모음 noindex, TSK-QA-009) |
| 로봇 HTML | Node 스크립트 | `frontend/scripts/seo-check.mjs` | 검색 로봇처럼(자바스크립트 없이) 받아 제목·설명·공유 그림 하나씩, 모음·상세 본문(SSI)·구조화 데이터·noindex·사이트맵 색인 확인. nginx가 있어야 해서 운영 배포 뒤 `node scripts/seo-check.mjs`(기본 https://petspot.kr) (TSK-QA-009). 구조화 데이터가 구글에 읽히는지는 사람이 [리치 결과 테스트](https://search.google.com/test/rich-results)에 모음(`/area/seoul/gangnam-gu/cafe`)·상세 주소를 넣어 본다 |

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
- E2E 백엔드는 기상청 주소와 Redis 포트를 닫힌 포트로 받아(`playwright.config.ts`) 산책 예보를 부르지 않는다 — 맞춤 추천이 늘 날씨 없이 같은 결과. 추천 시드는 부산시청 근처 3곳(`e2e/seed.ts`), 위치는 Playwright 위치 권한으로 준다. 지역 모음 시드는 서울 중구 카페 3곳(기존 카페 2곳 + `SEED_AREA_PLACE`, 좌표는 멀리 둬 근처 검색에 안 낌).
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

## 5. 모바일 앱 휴대폰 확인 (TSK-QA-007)

Jest가 못 보는 것(실제 기기·권한·카카오 지도·사진첩·네트워크·하루 지난 토큰)을 사람이 확인한다. **EAS로 만든 APK**(운영 서버)로 한다 — Expo Go는 아이콘·스플래시·권한 창이 달라서 안 된다. 새 APK를 낼 때마다 이 목록을 다시 본다.

| # | 확인 | 기대 |
|---|---|---|
| 1 | 설치하고 처음 연다 | 런처 아이콘(콩이), 스플래시(콩이·나비) 뒤 홈. 마이 탭 맨 아래 "버전 x.y.z (빌드)" |
| 2 | 로그인 → 앱을 완전히 닫음 → **24시간 뒤**(액세스 토큰 만료 뒤) 연다 | 다시 로그인하지 않고 마이·즐겨찾기가 보인다(갱신 토큰으로 이어짐) |
| 3 | 탐색: 키워드·유형·크기 → 장소 → 상세 | 결과와 상세가 웹과 같다. 사진 넘기기·크게 보기, 전화·공유·길찾기 |
| 4 | 상세 → 리뷰 쓰기: 사진 1장(사진첩) + 같이 다녀왔어요 → 저장 | 상세 리뷰에 사진·칩이 보이고, 웹 상세에도 같은 리뷰. 수정에서 사진 빼기·삭제 |
| 5 | 지도 탭: 지도 이동 → 유형 칩 → 마커 → 아래 장소 칸 → 상세 | 카카오 지도가 뜨고, 옮기면 그 지역 장소로 바뀐다 |
| 6 | **위치 권한 거절** → 탐색 "내 근처", 지도 탭, 산책 "내 위치로 보기" | 앱이 멈추지 않고 서울 시청 기준으로 보여 주며 안내한다. 설정에서 허용하면 내 위치로 |
| 7 | 리뷰 사진 고르기 | 권한 창 없이 시스템 사진 선택기(카메라·저장소 권한을 묻지 않음) |
| 8 | 홈 산책 예보 카드 → 자세히 보기 | 오늘·내일·모레, 시간별 막대 |
| 9 | 마이: 반려동물 등록·대표 지정, 즐겨찾기 해제, 제보 보내기 → 내 제보 "확인 중" | 웹 마이페이지와 같은 데이터 |
| 10 | 비행기 모드로 홈·탐색·상세 → 다시 켜고 "다시 시도" | 오류 안내와 다시 시도. 로그인은 풀리지 않는다 |
| 11 | 안드로이드 뒤로 가기(리뷰 쓰기·제보·로그인 화면) | 이전 화면으로, 앱이 갑자기 닫히지 않는다 |
| 12 | 오래된 정보인 장소 상세(예: 문화정보원 카페) → 탐색 목록 (TSK-APP-009) | 상세 위 "오래된 정보" 안내, "마지막 확인 N년 전 · 공식 정보", 목록 카드에 "오래된 정보" 배지 |
| 13 | 상세 "아직 그대로인가요?" → 그대로예요(로그인 전이면 로그인 화면) → 같은 날 한 번 더 / 달라졌어요 | 고마움 문구와 "마지막 확인 오늘 · 방문자 확인", 두 번째는 "오늘 이미 확인" 안내. 달라졌어요는 제보 화면 |
| 14 | 홈 맞춤 추천 (TSK-APP-010): 로그인 전 → 로그인 → 반려동물 등록 | "오늘 가기 좋은 곳"·서울시청 기준·로그인 안내 → 반려동물 등록 안내 → "○○에게 맞는 곳"과 크기·몸무게 요약. 카드를 옆으로 넘겨 5곳, 이유 태그 |
| 15 | 홈 맞춤 추천 "내 위치로 다시 고르기" → 권한 허용/거절, "전체 10곳" → 장소 | 허용하면 내 위치 기준으로 바뀌고 버튼이 사라진다. 거절하면 서울시청 그대로 안내. 전체 화면은 묶음별(빈 묶음 없음), 행을 누르면 상세 |

결과는 [CHANGELOG](../6-project/CHANGELOG.md)에 날짜·빌드 번호와 함께 남긴다.
