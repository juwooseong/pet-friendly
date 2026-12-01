# Sprint 2 — 백엔드 기능 완결 (v1.0)

> 옛 `docs/SPRINTS.md`·`docs/TASKS.md`의 Sprint 2 내용을 옮긴 문서. 기록 속 파일 경로는 당시 기준이다.

## 🚀 Sprint 2: Backend Feature Completion (백엔드 핵심 기능 완결) [COMPLETED] (2026-11-19)

- **Sprint Goal**: 백엔드 도메인 및 API 레이어 완결 (Review, My Page, Dashboard, Integration Test, Swagger 정리).

### 배정된 핵심 파트
1. **Review Service 및 API 완료**:
   - Review CUD API (`POST`, `GET`, `PUT`, `DELETE /api/v1/reviews`)
   - Review 작성/수정/삭제 시 `Place` 평균 평점 (`rating`) 및 리뷰 수 (`reviewCount`) 실시간 동기화
   - 장소당 1인 1리뷰 409 Conflict 처리 및 Soft Delete 적용
2. **My Page API** ✅ 완료 (2026-08-27 문서 반영 — 실제로는 이전에 이미 구현됨):
   - 실제 엔드포인트는 `GET /api/v1/users/me`(사용자 정보 + 대표 반려동물 + 펫/즐겨찾기/리뷰 카운트 통합 응답). 즐겨찾기/내 리뷰/내 반려동물 "목록"은 각 화면이 기존 전용 API(`GET /users/me/favorites`, `GET /users/me/reviews`, `GET /pets`)를 그대로 재사용하는 구조로, 이 API가 목록까지 함께 내려주지는 않음(중복 응답 방지를 위한 의도적 설계로 확인).
3. **Dashboard API** ✅ 완료 (2026-08-27 문서 반영 — 실제로는 이전에 이미 구현됨):
   - `GET /api/v1/dashboard`. 홈 화면(`HomePage.vue`)에서 이미 연동 중이었음.
4. **Integration Test (통합 테스트)** ✅ 완료 (2026-11-19, `Sprint2FullFlowIntegrationTest` — 장소 평점 동기화 검증 보강):
   - 회원가입 ➔ 로그인 ➔ JWT 발급 ➔ Pet 등록 ➔ Favorite 등록 ➔ Review 작성 ➔ Place Rating 변경 ➔ 조회 전체 Flow 검증 E2E Test.
5. **API Documentation** ✅ 완료 (2026-11-19, 에러 응답/예시 자동 명세 + 문서-실제 일치 검증 테스트):
   - Swagger OpenAPI 3.0 명세 정리, API Tag 분류, Request/Response/Error Example 작성.

> [!NOTE]
> **Refactoring Sprint (Sprint 2 종료 후 진행)**:
> `ST_DWithin` 적용, Pagination 최적화, QueryDSL 개선, Domain/Application Layer 정제, Exception 구조 개편, Performance Optimization.

---


## Sprint 2. Backend Feature Completion (백엔드 기능 완결) [COMPLETED] (2026-11-19)

### Feature 2.1 User & Auth Domain [COMPLETED]
- [x] `TSK-BE-009` User Entity (`register` 정적 팩토리, `passwordHash`, `withdrawAt`), UserRepository & Flyway V1~V3
- [x] `TSK-BE-010` User Register API (`POST /api/v1/auth/register`) & DuplicateEmailException (409)
- [x] `TSK-BE-011` User Login API (`POST /api/v1/auth/login`), JwtTokenProvider SHA-256 & InvalidCredentialsException (401)
- [x] `TSK-BE-012` JwtAuthenticationFilter (OncePerRequestFilter), CustomUserDetails/Service & SecurityConfig 연동

### Feature 2.2 User Profile & Pet Management Domain [COMPLETED]
- [x] `TSK-BE-013` My Profile API (`GET /api/v1/users/me`, `PUT /api/v1/users/me`), UserProfileService & UserNotFoundException (404)
- [x] `TSK-BE-014` Pet Entity, PetGender, PetSizeCategory (체중별 자동 계산), PetRepository & Flyway V4
- [x] `TSK-BE-015` Pet CRUD REST API (`POST`, `GET`, `PUT`, `DELETE /api/v1/pets`), 대표 펫 삭제 승계 & Owner 권한 검증 (403)
- [x] `TSK-BE-016` Representative Pet Switch API (`PATCH /api/v1/pets/{petId}/representative`) & Atomic Transaction

### Feature 2.3 Favorites & Review Domain [COMPLETED]
- [x] `TSK-BE-017` Favorite Entity, FavoriteRepository & Flyway V5 (`favorites` N:M 해소 엔티티)
- [x] `TSK-BE-018` Review Entity (Soft Delete `deleted`), ReviewRepository & Flyway V6 (`reviews` 엔티티)
- [x] `TSK-BE-019` Review Service & REST API (`POST`, `GET`, `PUT`, `DELETE /api/v1/reviews`), Place rating & reviewCount 자동 갱신, 409 Conflict 중복 방지

### Feature 2.4 My Page & Dashboard Summary API [COMPLETED] (2026-08-27 문서 반영 — 실제로는 이전 스프린트에서 이미 구현되어 있었음)
- [x] `TSK-BE-020` [P0] My Page Summary API — **완료 확인 (2026-08-27)**
  - 실제 엔드포인트는 문서에 기재된 `GET /api/v1/users/me/summary`가 아니라 `GET /api/v1/users/me`(`UserController` → `MyPageQueryService`)이며, DoD에 적힌 "즐겨찾기/리뷰/반려동물 목록 일괄 포함" 대신 사용자 정보 + 대표 반려동물(`RepresentativePetDto`) + 각 카운트(`petCount`/`favoriteCount`/`reviewCount`)만 통합 응답하는 설계로 구현되어 있었다(목록 자체는 기존 `GET /pets`, `GET /users/me/favorites`, `GET /users/me/reviews`를 각 화면에서 그대로 재사용, 중복 응답 방지). `TSK-FE-011`(MyPage 연동) 작업 중 이 사실을 확인해 문서를 실제 상태로 갱신.
- [x] `TSK-BE-021` [P0] Dashboard Home API (`GET /api/v1/dashboard`) — **완료 확인 (2026-08-27)**
  - `DashboardController`/`DashboardQueryService`로 이미 구현되어 있었고, `TSK-FE-005`(홈 화면)에서 이미 연동해 사용 중이었다. Sprint 2 체크리스트에 반영되지 않은 문서 누락이었음을 확인해 갱신.

### Feature 2.5 Integration Test & API Documentation [COMPLETED] (2026-11-19)
- [x] `TSK-BE-022` [P0] Full Flow End-to-End Integration Test (`Sprint2FullFlowIntegrationTest`) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **DoD**: 회원가입 ➔ 로그인 ➔ JWT 발급 ➔ Pet 등록 ➔ Favorite 등록 ➔ Review 작성 ➔ Place Rating 변경 ➔ 마이페이지 조회 전체 파이프라인 검증 테스트 통과.
  - 테스트 자체는 2026-08-07에 `Sprint2FullFlowIntegrationTest`로 이미 구현되어 있었으나(문서에는 `BackendE2EFlowIntegrationTest`로 잘못 기재되어 미완료로 남아 있었음), DoD의 "Place Rating 변경" 검증이 빠져 있어 보강 후 완료 처리.
- [x] `TSK-BE-023` [P0] Swagger / OpenAPI 3.0 Documentation Consolidation — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **DoD**: Swagger Tag 정리, Request/Response Example 및 Error Response 명세 작성 완료.

> [!NOTE]
> **Sprint 2 종료 후 Refactoring Sprint 수용 항목 (기술부채)**:
> `ST_DWithin` 적용, Pagination 최적화, QueryDSL 개선, Domain/Application Layer 정제, Exception 개선, Service/Repository 리팩토링, Performance Optimization.

---


## Sprint 2 완료 기록

### 2026-11-19 완료 기록: Sprint 2 후속 백로그 정리 (`TSK-BE-032`~`035`)
- **`TSK-BE-032` 리뷰 없는 장소 평점 통일**: `Place` 생성 기본값을 5.0 → `Place.NO_REVIEW_RATING`(0.0)으로 변경해 리뷰 전부 삭제 시 재계산 결과(0.0)와 일치시켰다. Flyway `V8__normalize_place_rating_without_reviews.sql`로 DB 기본값을 0.0으로 바꾸고 `review_count = 0`인 기존 장소의 평점을 0.0으로 정리. 결과적으로 대시보드 인기 장소(평점 내림차순)에 리뷰 없는 장소가 상위로 올라오지 않는다. 프런트엔드는 평점이 0/누락이면 `'5.0'`으로 대체 표시하던 5개 화면(홈/검색/지도/상세/즐겨찾기)을 공통 함수 `utils/rating.ts`의 `formatRating()`으로 바꿔, 리뷰 수가 0이면 "평가 없음"으로 표시한다.
- **`TSK-BE-033` 프로필 수정 닉네임 중복 검사**: `UserProfileService.updateProfile()`에서 닉네임이 바뀌는 경우에만 `existsByNickname`으로 중복을 확인하고 `DuplicateNicknameException`(409)을 던진다. Swagger `@ApiErrorCodes`에 `DUPLICATE_NICKNAME` 추가. **DB UNIQUE 제약은 추가하지 않았다** — 기존 DB에 중복 닉네임이 있으면 마이그레이션이 애플리케이션 기동을 막기 때문(중복 데이터 점검 후 별도 진행 필요, 동시 요청 경합도 그때 해결).
- **`TSK-BE-034` 비밀번호 규칙 통일**: `global/util/PasswordPolicy`(정규식/메시지 상수)를 만들어 회원가입·비밀번호 변경 DTO가 같은 `@Pattern`을 사용. 프런트엔드 `validators.ts`와 같은 정규식임을 양쪽에 주석으로 명시.
- **`TSK-BE-035` 예외 구조 통일**: 비즈니스 예외 12종이 모두 `BusinessException(ErrorCode)`를 상속하도록 바꾸고, `GlobalExceptionHandler`의 예외별 처리기 12개를 `BusinessException` 단일 처리기로 합쳤다(상태 코드는 ErrorCode에서 결정). 서비스 코드에 흩어져 있던 하드코딩 메시지 34곳을 제거해 ErrorCode 메시지를 사용(아이디 찾기 전용 문구 1곳만 유지). 인증 실패(401)/비밀번호 변경 필요(403) 응답 메시지도 ErrorCode를 사용. 이로써 Swagger 에러 예시 문구와 실제 응답 문구가 일치한다. 응답 본문에 에러 코드 필드를 추가하는 것은 API 계약 변경이라 이번에는 하지 않았다.
- **테스트**: `BusinessExceptionMappingTest`(13건: 예외 12종의 상태 코드/메시지 매핑 + 메시지 덮어쓰기), 프로필 닉네임 중복/유지(2건), 회원가입 약한 비밀번호 거부(1건), 통합 테스트에 신규 장소 평점 0.0 검증 추가, 프런트엔드 `rating.spec.ts`(2건).
- **검증**: 백엔드 `./gradlew test` 214 tests 실패/에러 0건(2 skip, 의도된 opt-in), 프런트엔드 Vitest 113/113, `type-check`·`build` 통과.

### 2026-11-19 완료 기록: Sprint 2 마감 — 통합 테스트 보강(`TSK-BE-022`) 및 Swagger 문서 정리(`TSK-BE-023`)
- **`TSK-BE-022` 통합 테스트 보강** (`Sprint2FullFlowIntegrationTest`)
  - 기존 테스트는 리뷰 응답의 평점만 확인하고 장소(Place) 평점 갱신은 검증하지 않았다. 또한 신규 장소의 평점 기본값이 5.0이라 5점 리뷰로는 갱신 여부를 구분할 수 없었다.
  - 리뷰를 3점으로 작성 → `GET /api/v1/places/{id}`로 `rating=3.0, reviewCount=1` 확인 → 리뷰를 4점으로 수정(`PUT /api/v1/reviews/{id}`, 신규 단계) → `rating=4.0` 확인 → 리뷰 삭제 후 `rating=0.0, reviewCount=0` 확인 단계를 추가했다. 마지막 값(0.0)은 현재 동작을 고정한 것으로, 기본값 불일치는 `TSK-BE-032`로 기록.
- **`TSK-BE-023` Swagger(OpenAPI) 문서 정리**
  - **보안 스킴 버그 수정**: 문서 전역 보안 스킴 이름은 `BearerAuth`, 컨트롤러 API 대부분은 `bearerAuth`(소문자)를 참조하고 있어 Swagger UI에서 Authorize를 눌러도 대부분의 API에 토큰이 전송되지 않았다. `SwaggerConfig.SECURITY_SCHEME_NAME` 상수로 통일하고, 전역 보안을 제거해 공개 API(회원가입/로그인/장소 조회 등)에는 자물쇠가 표시되지 않게 했다.
  - **에러 응답 자동 명세**: `@ApiErrorCodes` 어노테이션(엔드포인트별 비즈니스 에러 선언)과 `ApiErrorResponseCustomizer`(공통 에러 자동 부착)를 추가. 공통 규칙: 입력이 있는 API는 400, 인증 API는 401, 비밀번호 강제 변경 인터셉터 대상 API는 403(`AUTH_004`), 전체 API는 500. 같은 상태 코드의 에러는 하나의 응답으로 묶고 에러 코드별 예시(`{"success":false,"data":null,"error":"...","timestamp":"..."}`)를 표시. 공통 `ErrorResponse` 스키마 등록. `ErrorCode`에 `PASSWORD_CHANGE_REQUIRED`(AUTH_004), `DUPLICATE_NICKNAME`(USER_002) 추가. 인터셉터 제외 경로는 `WebMvcConfig` 상수로 추출해 문서와 실제 설정이 같은 값을 사용.
  - **201 응답 반영**: 실제로 201을 반환하는 생성 API 4개(회원가입/반려동물 등록/즐겨찾기 추가/리뷰 작성)가 문서에는 200으로 표시되던 문제를 `@ResponseStatus(HttpStatus.CREATED)`로 수정.
  - **요청/응답 예시**: 요청·응답 DTO 22개(중첩 DTO 포함)의 139개 필드에 `@Schema(description, example)` 추가. 정책 필드(`allowedSizes`, `maxWeightLimitKg`)에는 ADR-007의 null 의미(미검증)를 명시.
  - **입력 형식 오류 400 처리 (버그 수정)**: 잘못된 UUID 경로 변수(`MethodArgumentTypeMismatchException`)와 깨진 JSON 본문(`HttpMessageNotReadableException`)이 처리기 부재로 500을 반환하던 문제를 `GlobalExceptionHandler`에서 400으로 처리하도록 수정(내부 파서 메시지는 노출하지 않음).
  - **문서-실제 일치 검증 테스트**: `OpenApiDocumentationIntegrationTest`(7건) — 생성된 `/v3/api-docs`를 읽어 보안 스킴 참조, 문서의 인증 표시와 실제 401 동작 일치(전 API를 토큰 없이 실제 호출), 공통/비즈니스 에러 예시, 403 적용 범위, 201 표시, DTO 예시 존재를 검증. `InvalidRequestFormatIntegrationTest`(2건) — 잘못된 UUID/JSON의 400 응답 검증.
- **검증**: 전체 `./gradlew test`: 198 tests, 실패/에러 0건, 2 skip(의도된 opt-in 실 API 테스트).
- **식별된 후속 과제**: `TSK-BE-032`(평점 기본값 불일치), `TSK-BE-033`(프로필 수정 닉네임 중복 미검증, P1), `TSK-BE-034`(회원가입 비밀번호 규칙 불일치), `TSK-BE-035`(ErrorCode 기반 예외 구조 통일).

