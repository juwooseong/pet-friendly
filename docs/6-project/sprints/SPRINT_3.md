# Sprint 3 — 프런트엔드 MVP & 디자인 개편 (v1.0)

> 옛 `docs/SPRINTS.md`·`docs/TASKS.md`의 Sprint 3 내용과, 같은 기간에 처리한 보안·구조 개선 작업을 옮긴 문서. 기록 속 파일 경로는 당시 기준이다.

## 🚀 Sprint 3: Frontend MVP (Vue 3 프론트엔드 실서비스 구축) [COMPLETED] (2026-11-24)

- **Sprint Goal**: Vue 3 + Vite + TailwindCSS 기반 프론트엔드 구축 및 Spring Boot 백엔드 API와의 100% 완전한 연동을 통해 실사용 가능한 MVP 서비스 완성.
- **기술 스택**: Vue 3 (Composition API), Vite, Pinia, Vue Router 4, Axios, TailwindCSS, Spring Boot API 연동, JWT Auth, 반응형 UI.
- **진행 현황 (2026-11-24 완료)**: 9개 화면과 확장 스코프, 디자인 개편·캐릭터까지 완료. 상세 Task 체크리스트는 `docs/TASKS.md`의 Sprint 3 섹션 참조.
- **스코프 확장**: 원래 9개 화면 계획에 더해 계정 복구(아이디/비밀번호 찾기, 임시 비밀번호 강제 변경) 기능이 Sprint 3 범위로 추가되어 완료됨.

### Frontend 설계 문서 수립 항목
- [x] Frontend Architecture Spec / Common Layout / UI 컴포넌트 7종
- [x] Vue Router 4 Routing Specification (`/map` 라우트 포함 전체 등록 완료, 2026-08-27)
- [x] Pinia Global Store 기본 구조 (`authStore`, `petStore`, `placeStore`) + `favoriteStore`, 스토어 경유 데이터 조회 (`TSK-FE-015`, 2026-11-23 완료)
- [x] Axios Interceptor & Auth Token Manager (401 처리, 에러 메시지 추출)
- [ ] Component Tree Taxonomy / API Endpoint Mapping Table 문서화

### 9개 구현 화면 명세 및 진행 상태
1. **로그인 (`/login`)** ✅ 완료: JWT 저장, LocalStorage 관리, 자동 로그인, 로그아웃, CORS/에러 필드 버그 수정 완료, 로그인 응답 `user` 누락 크래시 버그 수정, 아이디/비밀번호 찾기 이동 버튼 연결
2. **회원가입 (`/signup`)** ✅ 사실상 완료: Form Validation, 비밀번호 확인/패턴 검증, 필수값 자동 포커스, Caps Lock 감지, 비밀번호 한글 입력 차단, 이메일/닉네임 중복 시 인라인 에러 표시 완료 / 실시간 중복 확인만 미구현
3. **홈 (`/`)** ✅ 완료: 추천 장소, 인기 장소, 최근 등록 장소, 대표 반려동물 카드 렌더링 (Dashboard API 연동)
4. **장소 검색 (`/places`)** ✅ 완료 (2026-08-14, 2026-11-23 보강): 키워드 검색, 카테고리 필터, 반려동물 크기 조건, 거리순 정렬(위치 기반) 전부 연동 완료. 크기 미확인 장소 뒤에 포함(`TSK-FE-019`), 카테고리 미선택 시 쇼핑 후순위(`TSK-FE-020`)
5. **지도 (`/map`)** ✅ 완료 (2026-11-20): Kakao Map 렌더링·장소 마커·카드·상세 이동(`TSK-FE-017`), 지도 이동/확대·축소 시 보이는 영역 기준 재검색(`TSK-FE-018`, 가까운 순 최대 100곳)
6. **장소 상세 (`/places/{id}`)** ✅ 완료 (2026-11-23): 기본 정보, 즐겨찾기, 리뷰, 사진 갤러리, 장소 소개, 운영 시간, 반려동물 동반 조건 배지·편의시설, 주차·문의처·홈페이지, 카카오맵 길찾기, 공공누리 출처 표시. 실내 출입 여부 배지(`TSK-BE-031`), 변경금지(제3유형) 사진 자르지 않고 표시(`TSK-FE-021`)
7. **즐겨찾기 (`/favorites`)** ✅ 완료 (2026-08-27): 목록 조회(이미지/카테고리/평점·리뷰 수 포함), 장소 상세 이동, 삭제(중복 요청 방지) 전부 연동 완료
8. **내 반려동물 (`/pets`)** ✅ 완료 (2026-08-27): 목록 조회, 등록/수정/삭제, 대표 반려동물 지정 전부 연동 완료 (`sizeCategory`는 서버 계산값 표시 전용)
9. **마이페이지 (`/mypage`)** ✅ 완료 (2026-08-27): 내 정보(이메일/닉네임/프로필 이미지)·대표 반려동물·통계 표시, 회원 정보 수정, 즐겨찾기/반려동물/리뷰 메뉴 이동 전부 연동 완료(리뷰는 신규 `MyReviewsPage.vue`로 연결, 기존 백엔드 API 재사용)

### 계획 외 추가 구현: 계정 복구 (Account Recovery) [COMPLETED]
- **아이디 찾기 (`/find-id`)**: 닉네임 → 마스킹된 이메일 조회 (`POST /api/v1/auth/find-id`)
- **비밀번호 찾기 (`/find-password`)**: 이메일 → 임시 비밀번호 발급/발송, 계정 존재 여부 비노출 (`POST /api/v1/auth/find-password`)
- **강제 비밀번호 변경**: 임시 비밀번호 로그인 시 `requiresPasswordChange=true` 응답, 변경 전까지 일반 API 접근 차단, `PATCH /api/v1/auth/password`로 변경
- **닉네임 중복 검증**: 회원가입 시 이메일과 동일하게 닉네임 중복도 409로 차단

---


## Sprint 3. Frontend MVP Development (Vue 3 프론트엔드 실서비스 구축) [COMPLETED] (2026-11-24)
> 9개 화면·계정 복구·지도 재검색·스토어 정리(2026-11-23)에 이어 디자인 개편·캐릭터(`TSK-DES-001`~`TSK-FE-031`, 2026-11-24)까지 완료. 남은 데이터 작업 `TSK-DATA-011`(쇼핑 정책 조회)은 매일 자동 배치로 진행해 2026-12-05 완료.

### Feature 3.1 Frontend Architecture & Design Specification [COMPLETED]
- [x] `TSK-FE-001` [P0] Frontend System Architecture & Layout Specification Document
  - Vue 3 + Vite + TS + Pinia + Vue Router 4 + Axios + TailwindCSS v4 초기 아키텍처, 공통 Layout(Main/Auth) 및 UI 컴포넌트 7종 구축 완료 (2026-08-07).
- [x] `TSK-FE-002` [P0] Pinia Store & Axios Interceptor Architecture Setup (`authStore`, `petStore`, `placeStore`)
  - `authStore`(JWT/User 영속화), `petStore`(대표 펫), `placeStore`(검색 필터 상태) 기본 구조 및 Axios Interceptor(401 처리, 에러 메시지 추출) 구축 완료.
  - **잔여**: `favoriteStore` 미구현. 각 페이지가 store action을 거치지 않고 `apiClient`를 직접 호출 중 (store는 상태 컨테이너 역할만, 데이터 페칭 로직 미위임) — 리팩토링 필요.

### Feature 3.2 Authentication & User Screens [완료]
- [x] `TSK-FE-003` [P0] Login View (`/login`): Form Validation, JWT Token Storage, Auto-login, Logout
  - 로그인 API 연동, JWT LocalStorage 저장(자동 로그인), 에러 메시지 처리 완료. CORS 및 에러 필드 버그 수정 완료 (2026-08-13).
  - 로그인 응답에 `user` 정보가 누락되어 LocalStorage가 손상되고 앱이 크래시하던 버그 수정 (2026-08-13) — 백엔드가 이제 `UserSummaryDto`를 포함해 응답.
  - `/find-id`, `/find-password` 이동 버튼 연결 완료.
- [x] `TSK-FE-004` [P0] Signup View (`/signup`): Email Duplicate Check & User Registration Flow
  - 회원가입 API 연동, 필수값 검증, 비밀번호 확인 필드, 비밀번호 패턴(영문/숫자/특수문자) 검증, 필수값 누락 시 해당 입력란 자동 포커스, Caps Lock 감지, 비밀번호 필드 한글 입력 차단 완료 (2026-08-13).
  - 이메일/닉네임 중복 시 서버 409 응답을 해당 입력란에 인라인 표시하도록 완료.
  - 실시간 중복 확인(타이핑 중 체크)은 `TSK-FE-013`(Feature 3.7)에서 완료 (2026-08-14).

### Feature 3.6 Account Recovery & Forced Password Change [COMPLETED] (Sprint 3 확장 스코프, 2026-08-13 추가)
- [x] `TSK-BE-024` [P0] Find ID API (`POST /api/v1/auth/find-id`): 닉네임 기반 마스킹 이메일 조회, 미일치 시 404
- [x] `TSK-BE-025` [P0] Find Password API (`POST /api/v1/auth/find-password`): SecureRandom 임시 비밀번호 생성 → BCrypt 저장 → `EmailSender` 추상화를 통한 발송, 계정 존재 여부 비노출
- [x] `TSK-BE-026` [P0] Change Password API (`PATCH /api/v1/auth/password`, JWT 인증): 새 비밀번호 정책/확인 일치 검증, `passwordChangeRequired` 해제
  - `PasswordChangeRequiredInterceptor`로 강제 변경 미완료 사용자의 일반 API 접근 차단 (`/auth/**`, `/places/**` 제외)
  - Flyway `V7__add_password_change_required.sql`, 로그인 응답에 `requiresPasswordChange` 포함
- [x] `TSK-BE-027` [P1] 회원가입 닉네임 중복 검증 (`DuplicateNicknameException`, 409)
- [x] `TSK-FE-012` [P0] Find ID / Find Password Views + 강제 비밀번호 변경 UI 흐름 완결 (2026-08-14 보강 완료)
  - `/find-id`, `/find-password` 화면 및 로그인 화면 연결
  - `ForcePasswordChangeModal.vue`: 로그인 응답 `requiresPasswordChange=true` 시 전 화면 비다이얼로그 레이어 표시, 닫기/취소 버튼 없음, 기존 `validators.ts`(`isValidPassword`/`doPasswordsMatch`) 재사용, `PATCH /api/v1/auth/password` 연동
  - `authStore`에 `requiresPasswordChange` 상태 추가 및 LocalStorage 영속화(새로고침 유지), `flagPasswordChangeRequired()`/`completePasswordChange()` 액션
  - Router Navigation Guard: 강제 변경 중 `Login` 외 라우트 진입 차단(URL 직접 접근 포함)
  - `apiClient.ts`: 401(로그아웃)과 403(강제 변경 필요, `X-Password-Change-Required` 헤더로 식별) 분리 처리
  - **버그 수정**: `SecurityConfig`의 CORS `allowedMethods`에 `PATCH`가 누락되어 브라우저에서 비밀번호 변경 요청이 프리플라이트 단계에서 전부 실패하던 문제 발견 및 수정 (curl 테스트로는 발견되지 않던 브라우저 전용 이슈, 실제 Playwright E2E 검증 중 확인). `PasswordResetFlowIntegrationTest`에 `X-Password-Change-Required` 헤더 검증 assertion 추가.
  - **검증 결과**: 백엔드 `./gradlew test` 전체 통과, 프런트엔드 Vitest 21/21 통과(`authStore` 7 / `LoginPage` 2 / `ForcePasswordChangeModal` 5 / router guard 4 / `apiClient` 3), `type-check`·`build` 통과, Playwright 실브라우저 시나리오 9/9 통과(회원가입→로그인→강제변경 트리거→새로고침 유지→URL 우회 차단→약한 비밀번호/불일치 거부→정상 변경 성공→플래그 해제 후 정상 접근)
  - Vitest는 이번에 프런트엔드 표준 테스트 도구로 재도입되었으며, 이후 프런트엔드 작업에서도 계속 유지한다.
  - 커밋: `ba050db`, `936551d`, `abf94a5`, `8a49270`, `dfc49d8`

### Feature 3.7 Signup Real-time Duplicate Check [COMPLETED] (2026-08-14 추가)
- [x] `TSK-BE-028` [P1] 이메일/닉네임 실시간 중복확인 API
  - `GET /api/v1/auth/check-email?email=...`, `GET /api/v1/auth/check-nickname?nickname=...`, 공용 `AvailabilityResponseDto { available }` 응답
  - `AuthController → AuthService → UserRepository` 기존 계층 구조 그대로 유지, Repository는 기존 `existsByEmail`/`existsByNickname` 재사용(신규 쿼리 없음)
  - 회원가입과 동일한 Validation 정책 적용(`@Email`, 닉네임 2~50자), `POST /auth/register`의 최종 중복 검사는 그대로 유지 — 실시간 체크는 참고용이며 서버가 최종 방어
  - **버그 수정**: `@Validated` + `@RequestParam` 제약조건이 문서에 이미 대비되어 있던 `HandlerMethodValidationException`이 아니라 `ConstraintViolationException`을 던져 500으로 떨어지던 문제 발견 및 `GlobalExceptionHandler`에 핸들러 추가로 수정
  - 보안 트레이드오프(계정 존재 여부 노출, Rate Limiting 미적용)는 `docs/DECISIONS.md` ADR-006에 기록
- [x] `TSK-FE-013` [P1] 회원가입 화면 실시간 중복확인 UI
  - `SignupPage.vue`: 이메일/닉네임 입력 400ms debounce 후 API 호출, 형식 오류(빈 값/이메일 형식/닉네임 길이) 시 호출 안 함
  - 기존 `emailError`/`nicknameError` 재사용(중복 시), `emailAvailable`/`nicknameAvailable` 신규 상태 추가(사용 가능 시)
  - `src/utils/debounce.ts` 신규 유틸(이메일/닉네임 공용), `cancel()` 지원으로 컴포넌트 unmount/재입력 시 대기 중인 요청 정리
  - 요청 토큰 기반 Race Condition 방어(느리게 도착한 과거 응답이 최신 상태를 덮어쓰지 않도록 처리)
  - **검증 결과**: 백엔드 `./gradlew test` 전체 통과, 프런트엔드 Vitest 33/33 통과(신규 12개: `SignupPage` 9 / `debounce` 3), `type-check`·`build` 통과, Playwright 실브라우저 시나리오 7/7 통과(중복 이메일/닉네임 실시간 감지 → 사용 가능 전환 → 잘못된 형식 시 API 미호출 → 정상 가입 제출 → 신규 계정 로그인 성공까지 end-to-end 확인)

### Feature 3.3 Main Discovery & Search Screens [COMPLETED] (2026-11-23 갱신: `TSK-FE-018` 지도 재검색, `TSK-FE-019` 크기 필터 미확인 장소 처리, `TSK-FE-020` 쇼핑 후순위 완료)
- [x] `TSK-FE-005` [P0] Home View (`/`): Recommended Places, Popular Places, Recent Places, Active Pet Chip
  - Dashboard API(`GET /api/v1/dashboard`) 연동 완료.
- [x] `TSK-FE-006` [P0] Place Search View (`/search`): Keyword Search, Category Filter, Pet Size Condition, Distance Sort (2026-08-14 완료)
  - **Backend**: `Place` 엔티티에 기존 미사용이던 `allowed_sizes`(JSONB, V1부터 존재) 컬럼을 Hibernate 6 `@JdbcTypeCode(SqlTypes.JSON)`로 매핑, `PlaceSearchCondition.sizeCategory` 조건 추가, QueryDSL `jsonb_exists()` 기반 필터링(`PlaceRepositoryImpl`) 구현. `PlaceSearchResponseDto`에 `allowedSizes` 필드 추가(응답 계약 확장, 기존 필드 변경 없음).
  - **거리순 정렬**: 기존 Sprint 1 구조(위도/경도 조건 시 ST_Distance 오름차순 자동 정렬) 그대로 유지, Pageable과 함께 정상 동작 확인.
  - **버그 발견 및 수정**: Sprint 1에서 "완료"로 표시되었던 `ST_DWithin`/`ST_Distance` PostGIS 공간 쿼리가 실제 DB를 한 번도 거치지 않은 채(기존 테스트가 전부 Mockito Mock 기반) 테스트를 통과해왔음을 발견. 실제 실행 시 Hibernate 6 HQL 파서가 PostgreSQL 전용 `::geography` 캐스트 문법을 거부하고(`unrecognized cast target type`), `ST_DWithin(...) = true` 비교도 함수 반환 타입 미등록으로 `SemanticException`을 던지는 잠재 버그를 확인 — 위도/경도를 포함한 모든 검색 요청이 실제로는 실패했을 것으로 추정됨. `geography(...)` 함수 호출 + `cast(... as boolean)` 패턴으로 수정하고 실제 PostGIS DB를 사용하는 통합 테스트(`PlaceSearchSizeAndDistanceIntegrationTest`)로 검증 완료.
  - **Frontend**: `SearchPage.vue` 전면 재구현 — 반려동물 크기 드롭다운(로그인 시 대표 반려동물 크기 자동 기본값 적용, `GET /pets` 연동), 브라우저 Geolocation 기반 "내 위치 기준 거리순 정렬" 토글(반경 선택 포함), Pageable 기반 페이지네이션 UI. `types/api.ts`(공용 `ApiResponse`/`PageResponse`), `types/place.ts`에 실제 응답 구조와 일치하는 `PlaceSearchItem`/`PlaceSearchParams` 타입 신규 추가(기존 `Place`/`PetPolicy` 아스퍼레이셔널 타입은 미사용 상태로 잔존, 하단 백로그 참조).
  - **검증**: 백엔드 `./gradlew test` 전체 통과(신규 통합 테스트 2건 포함), 프런트엔드 Vitest 38/38 통과(신규 5건: `SearchPage`), `type-check`·`build` 통과, 실브라우저(Playwright, 임시 시드 데이터 15건) 검증 — 키워드 검색/크기 필터(전체 15건→LARGE 6건 정확히 필터링)/거리순 정렬(오름차순 정확)/페이지 이동(1→2페이지 거리 연속성 유지) 전 시나리오 확인 완료.
- [x] `TSK-FE-007` [P0] Interactive Map View (`/map`): Kakao Map SDK 로딩/렌더링 기반 — **완료 (2026-08-27, 0단계: SDK+렌더링만)**
  - Kakao Maps JavaScript SDK 연동 구조(`VITE_KAKAO_MAP_APP_KEY`), `/map` 라우트, 현재 위치/기본 위치(서울시청) 기준 지도 렌더링, SDK 로딩 실패 오류 표시, 언마운트 시 리소스 정리까지 완료.
  - **의도적 범위 축소(2026-08-27)**: 직전 커밋(`4a4b00c`)에서 함께 구현했던 "기존 `/places/search` 재사용 마커 표시 + 마커 클릭 시 장소 카드 + 상세 이동"은 이번 요청에 따라 되돌리고, 이번 단계는 "SDK 로딩 및 지도 렌더링 자체 검증"에만 집중하도록 축소했다. 마커/장소 연동은 다음 Task에서 별도로 재구현 예정(버그 아님, 의도된 단계적 진행).
  - 상세 내용은 하단 "2026-08-27 완료 기록: Kakao Map SDK 로딩/렌더링 기반 (0단계)" 참조.

### Feature 3.4 Place Detail & Engagement Screens [COMPLETED] (2026-11-23 갱신)
- [x] `TSK-FE-008` [P0] Place Detail View/Modal (`/places/{id}`): Info, Photos, Pet Policy Checklist, Review Form, Favorite Toggle — **완료 (2026-11-23)**
  - **공공데이터 상세 정보 연동 완료 (2026-11-19, ADR-010/012)**: 상세 화면 첫 조회 시 TourAPI에서 장소 소개(`detailCommon2` overview)·운영시간(`detailIntro2`)·주차/문의처/유모차/이용 요금/홈페이지·사진 최대 10장(`detailImage2`)을 가져와 저장(이후 DB 값 사용). 화면에 사진 갤러리(썸네일 전환), 장소 소개, 운영 시간, 반려동물 동반 조건 배지(구역·목줄·이동장·예방접종·입마개·마릿수, 근거 있는 항목만), 반려견 편의시설·품목, 부가 정보, 카카오맵 길찾기, 출처("한국관광공사 · 공공누리 n유형") 표시.
  - **잔여 해소 (2026-11-23)**: 실내 출입 여부 노출(`TSK-BE-031`), 제3유형 이미지 자르지 않고 표시(`TSK-FE-021`) 완료.
  - 기본 정보 조회(`GET /places/{id}`, TSK-BE-029로 완료), **즐겨찾기 토글 연동 완료 (2026-08-18)**: 로그인 사용자 기준 즐겨찾기 상태 표시(`GET /users/me/favorites` 재사용), 추가/삭제 토글(`POST`/`DELETE /favorites/{placeId}`), 비로그인 시 로그인 화면(`redirect` 쿼리 포함) 이동, 요청 중 버튼 잠금(중복 클릭 방지), 실패 시 상태 유지 + `ErrorMessage`로 오류 표시.
  - **리뷰 목록 조회/작성 폼 연동 완료 (2026-08-18)**: 기존 `GET /places/{placeId}/reviews`/`POST /reviews` API 재사용, 리뷰 없을 시 `EmptyState` 표시, 로그인 사용자 대상 평점(1~5)/내용 입력 폼(비로그인 시 로그인 안내로 대체), 등록 성공 시 리뷰 목록과 장소 `rating`/`reviewCount` 즉시 재조회 갱신, 중복 작성(409)·검증 실패(400) 등 API 실패 시 기존 `extractErrorMessage`/`ErrorMessage` 패턴으로 오류 표시. 상세 내용은 하단 "2026-08-18 완료 기록" 참조(즐겨찾기/리뷰 각각 별도 기록).
  - **사진/반려동물 동반 수칙 보강 완료 (2026-08-27)**: 사진은 `imageUrl` 없음/로드 실패(`@error`) 시 기존 fallback 아이콘 UI로 대체. 동반 수칙은 현재 API가 실제로 제공하는 `allowedSizes`(기존 크기 배지 UI 유지)/`maxWeightLimitKg`(신규 표시, 기존에 응답에는 있었으나 화면 미표시 상태였음)만 "반려동물 동반 수칙" 섹션에 표시, 정보가 전혀 없으면 안내 문구 표시. 상세 내용은 하단 "2026-08-27 완료 기록" 참조.
  - **잔여 (2026-08-27 당시, 이후 해소)**: 다중 사진 갤러리는 2026-11-19(ADR-010), 실내 출입 여부는 2026-11-23(`TSK-BE-031`)에 반영. 실외 동반·목줄 자유구역은 근거 데이터가 없어 표시하지 않음.
- [x] `TSK-FE-009` [P0] Favorites View (`/favorites`): Saved Place Grid & Quick Delete — **완료 (2026-08-27)**
  - `FavoritesPage.vue`를 기존 `GET /api/v1/users/me/favorites`(기존 API, 신규 없음) 연동으로 재작성. 장소명/주소/이미지(없음/로드 실패 fallback 아이콘)/카테고리/평점·리뷰 수를 카드로 표시, 카드 클릭 시 기존 `/place/:id`(`PlaceDetail`) 라우트로 이동. 삭제는 기존 `DELETE /api/v1/favorites/{placeId}` 재사용, 카드 클릭과 분리된 삭제 버튼(`@click.stop`), 요청 중 버튼 잠금(중복 클릭 방지), 성공 시 목록에서 즉시 제거, 실패 시 목록 유지 + `ErrorMessage`. 로딩/빈 목록/API 오류는 기존 `LoadingSpinner`/`EmptyState`/`ErrorMessage` 패턴 재사용. 비로그인 접근은 라우터 가드(`meta.requiresAuth`)로 우선 차단되지만, 컴포넌트 자체에서도 방어적으로 `authStore.isAuthenticated`를 확인해 로그인 화면(`redirect` 쿼리)으로 이동. `favoriteStore`는 이번에도 도입하지 않고 기존 프로젝트 패턴(페이지에서 `apiClient` 직접 호출)을 그대로 따름 — 기존 기술부채(`TSK-FE-015`)에 계속 해당.
  - 상세 내용은 하단 "2026-08-27 완료 기록: 즐겨찾기 목록 화면 CRUD 연동" 참조.

### Feature 3.5 Pet & My Page Screens [COMPLETED] (2026-08-27 완료, 2026-11-19 라벨 정정)
- [x] `TSK-FE-010` [P0] My Pets Management View (`/pets`): Pet Multi-CRUD, Weight Input, Representative Pet Toggle — **완료 (2026-08-27)**
  - `PetPage.vue`를 기존 `PetController`(`GET`/`POST`/`PUT`/`DELETE /api/v1/pets`, `PATCH /api/v1/pets/{petId}/representative`, 전부 기존 API, 신규 없음) 연동으로 전면 재작성. 목록 조회, 등록/수정(`BaseModal` 공용 폼), 삭제(확인 모달), 대표 반려동물 지정 전부 구현.
  - `sizeCategory`는 서버 응답값을 그대로 표시만 하고 프론트에서 별도 계산 로직을 두지 않음(체중 변경 시 서버가 재계산한 값을 응답으로 받아 화면에 반영).
  - 상세 내용은 하단 "2026-08-27 완료 기록: 반려동물 관리 화면 CRUD 연동" 참조.
- [x] `TSK-FE-011` [P0] My Page View (`/mypage`): Profile Summary, Favorites Tab, My Reviews Tab, My Pets Tab — **완료 (2026-08-27)**
  - `MyPage.vue`를 기존 `GET /api/v1/users/me`(`MyPageQueryService`, 신규 API 없음) 연동으로 재작성: 이메일/닉네임/프로필 이미지(있을 때만) 표시, 대표 반려동물(이름/품종/체중/크기, 없으면 안내 문구) 표시, 펫/즐겨찾기/리뷰 카운트 표시.
  - "탭"은 각 기능이 이미 별도 화면(`/favorites`, `/pets`)으로 구현되어 있어 중복 구현하지 않고 라우터 이동 버튼/카드로 연결. 리뷰는 기존에 화면이 없었으나 백엔드에 `GET /api/v1/users/me/reviews`(기존 `ReviewController`, 신규 아님) API가 이미 있었음을 확인해, 최소 범위의 읽기 전용 `MyReviewsPage.vue`(`/mypage/reviews`)를 신규로 구현해 연결(수정/삭제는 이번 범위에 없음, 필요 시 별도 백로그).
  - **회원 정보 수정**: 백엔드에 이미 존재하는 `PUT /api/v1/users/me`(`UserProfileService`, 닉네임 필수/프로필 이미지 URL 선택)를 확인 후 재사용해 닉네임/프로필 이미지 수정 모달 구현. 성공 시 `authStore.currentUser`도 함께 갱신해 상단 헤더의 닉네임 표시와 즉시 동기화.
  - 상세 내용은 하단 "2026-08-27 완료 기록: 마이페이지 통합 화면 연동" 참조.

---


## Sprint 3 기간 추가·보강 작업

> 원래 TASKS.md에서 Sprint 4 아래 "Feature 4.3 보안 강화", "Feature 4.4 구조적 개선 Backlog"에 기록되어 있던 항목이다. 실제로는 Sprint 3 기간(2026-08~11-24)에 처리했다. 미완료로 남았던 `TSK-DATA-011`(2026-12-05)과 `TSK-SEC-002`(2026-12-08)는 모두 완료.

### 보안 강화 (구 Feature 4.3) Security Hardening (Backlog, TSK-FE-012 리뷰에서 식별)
- [x] `TSK-SEC-001` [P1] JWT 무효화(Invalidation) 정책 도입 — **완료 (2026-11-23, 토큰 버전 방식)**
  - **구현**: `users.token_version`(V12, 기본 0) 추가. 로그인 토큰에 발급 시점 버전(`ver` 클레임)을 넣고, `JwtAuthenticationFilter`가 현재 사용자 버전과 다르면 인증하지 않는다(→ 401). 비밀번호 변경·임시 비밀번호 발급 시 버전을 올려 이전 토큰을 모두 무효화. `PATCH /auth/password`는 변경한 기기가 로그인을 유지하도록 새 토큰(`ChangePasswordResponseDto`)을 돌려주고, 프런트 강제 변경 모달이 이 토큰으로 교체한다.
  - **결정**: Redis 블랙리스트 대신 토큰 버전 — 필터가 매 요청 사용자를 이미 DB에서 읽고 있어 추가 조회·인프라가 없다. 버전 없는 기존 토큰은 0으로 보므로 배포해도 기존 로그인은 유지된다.
  - **범위 밖**: 로그아웃은 여전히 클라이언트 토큰 삭제만 한다(서버 무효화 없음). 필요해지면 같은 버전을 올리는 "모든 기기에서 로그아웃"으로 확장 가능.
  - **검증**: 비밀번호 찾기 통합 흐름에 "변경 전 토큰 401, 응답의 새 토큰 200" 단계 추가, 토큰 버전 클레임 단위 검증, 인증 관련 백엔드 테스트 통과. 프런트 모달 테스트를 새 응답 형태로 갱신(새 토큰 저장 확인), type-check 통과.
  - **배경**: 현재 비밀번호 변경/임시 비밀번호 발급 시점에 기존 발급된 JWT를 무효화하지 않는다. Stateless JWT 특성상 서버가 개별 토큰을 강제로 만료시킬 방법이 없어, 탈취된 토큰이 있다면 비밀번호를 변경해도 만료 시각까지는 계속 유효하다.
  - **DoD**: JWT 블랙리스트(Redis 등) 또는 토큰 버전(`tokenVersion`) 관리 방식 중 택1 설계, 비밀번호 변경/강제 초기화 시 기존 토큰 즉시 무효화 적용 및 테스트.
  - **범위 제외 확인**: TSK-FE-012(2026-08-14) 보강 작업에서는 의도적으로 범위에서 제외됨.
- [x] `TSK-SEC-003` [P1] 비밀번호 찾기가 본인 확인 없이 비밀번호를 바꿈 (`TSK-SEC-001`에서 식별, 2026-11-23) — **완료 (2026-11-23, 재설정 링크 방식)**
  - **구현 (백엔드)**: `POST /auth/find-password`는 비밀번호를 바꾸지 않고 30분·1회용 재설정 링크(`{app.frontend-base-url}/reset-password?token=...`)만 메일로 보낸다. 토큰은 32바이트 난수, DB(`password_reset_tokens`, V13)에는 SHA-256 해시만 저장. 새 링크를 발급하면 이전 미사용 링크는 폐기. 신규 `POST /auth/reset-password`(토큰+새 비밀번호)가 비밀번호를 바꾸고 토큰 버전을 올려 기존 로그인을 모두 끊는다(`TSK-SEC-001`). 잘못·만료·사용된 링크는 `AUTH_005`(400) 하나로 응답(이유 구분 안 함).
  - **악용·노출 방지**: 같은 계정 15분 3회 제한(초과해도 같은 성공 응답, DB 발급 기록으로 계산). 토큰 저장 트랜잭션이 끝난 뒤 메일을 `@Async`로 보내 응답 시간으로 가입 여부가 드러나지 않고, 메일 실패가 DB 상태에 영향을 주지 않는다. 메일 로그의 이메일은 마스킹, 링크는 로그에 남기지 않음.
  - **구현 (프런트)**: 신규 `/reset-password` 화면 — 토큰을 읽은 뒤 주소에서 지움, 성공 시 이 브라우저 로그인도 정리, 토큰 없음·만료 안내. 비밀번호 찾기 화면 문구를 재설정 링크 기준으로 변경. 강제 변경 상태여도 재설정 링크는 열리도록 라우터 허용.
  - **정리**: `TemporaryPasswordGenerator`와 `AuthService.findPassword` 삭제. 강제 비밀번호 변경 흐름(`User.issueTemporaryPassword`, `PasswordChangeRequiredInterceptor`, 강제 변경 모달)은 관리자 강제 초기화 등 향후 용도로 남김(현재 호출하는 곳 없음).
  - **설정**: `app.frontend-base-url`(로컬 `http://localhost:3000`, Docker `FRONTEND_BASE_URL` 기본 `http://localtest.me`).
  - **검증**: 백엔드 280 tests(2 skip) — 비밀번호 찾기 통합 테스트를 새 흐름으로 재작성(요청만으로는 비밀번호·로그인 유지, 재설정 후 기존 토큰·비밀번호 401, 링크 재사용·이전 링크·만료 링크 거부, 15분 3회 제한, 없는 이메일). 프런트 157 tests(재설정 화면 3건 신규), type-check 통과.
  - **범위 밖**: IP 단위 요청 제한(현재 계정 단위만). 여러 계정에 대한 대량 요청 방어가 필요해지면 Redis 기반으로 추가.
  - **배경**: `POST /api/v1/auth/find-password`는 이메일만 받으면 즉시 그 계정의 비밀번호를 임시 비밀번호로 교체하고 메일로 보낸다. 본인 확인 전에 비밀번호가 바뀌므로, 이메일만 아는 제3자가 요청해도 원래 비밀번호로 로그인할 수 없게 되고(`TSK-SEC-001` 이후로는 로그인 중인 기기도 로그아웃), 반복 요청에 제한도 없다. 임시 비밀번호가 메일 본문에 평문으로 남는 문제도 있다.
  - **DoD**: 비밀번호 찾기 요청만으로는 기존 비밀번호와 로그인이 바뀌지 않게 한다(권장: 1회용·만료 있는 재설정 링크 방식으로 전환, 상세 방안은 작업 착수 시 결정). 요청 횟수 제한, 계정 존재 여부 비노출 유지, 통합 테스트 갱신.

### 구조적 개선 (구 Feature 4.4) 구조적 개선 Backlog (TSK-FE-006 리뷰에서 식별, 2026-08-14)
> 아래 항목들은 장소 검색 기능(반려동물 크기 필터/거리순 정렬) 구현 과정에서 발견되었으나, Sprint 3 기능 완성도 우선 원칙에 따라 즉시 리팩터링하지 않고 백로그로 기록한다.

- [x] `TSK-BE-029` [P0] 장소 상세 조회 API 부재 (`GET /api/v1/places/{id}`) — **완료 (2026-08-18)**
  - **배경**: `PlaceController`에는 `/search`만 존재하고 단건 조회 엔드포인트가 없다. `PlaceDetailPage.vue`는 `GET /places/{id}`를 호출하고 있어 실제로는 항상 500 에러("장소 정보를 찾을 수 없습니다" 표시)가 발생한다. TASKS.md v2.0 초기 작성 시 Sprint 1에 포함된 것으로 잘못 기재되어 있었음(문서 오류였던 것으로 추정).
  - **DoD 충족 확인**: `PlaceController.getPlaceDetail`(`GET /api/v1/places/{placeId}`) 및 `PlaceQueryService.getPlaceDetail`/`PlaceRepositoryCustom·Impl.findPlaceDetail` 추가, 미존재 ID는 기존 `PlaceNotFoundException` → 404 연동, `PlaceDetailPage.vue` 정상 렌더링 확인(`PlaceDetailIntegrationTest`, `PlaceControllerTest`, `PlaceQueryServiceTest`로 검증).
- [x] `TSK-QA-001` [P1] Sprint 1 PostGIS 공간 쿼리 실DB 통합 테스트 커버리지 부재 — **완료 (2026-11-23)**
  - **컨벤션 수립**: `docs/RULES.md` 2.3 Testing Rules에 "QueryDSL 커스텀 쿼리(특히 `Expressions.*Template` DB 함수)·`@Query`·결과 순서를 바꾸는 정렬은 실DB `@SpringBootTest` 테스트 최소 1개 필수" 규칙과 데이터 격리 방법(바다 좌표·UUID 접두어·롤백)을 기록.
  - **점검 결과**: 현재 커스텀 쿼리는 모두 실DB 테스트가 있다 — `PlaceRepositoryImpl.searchPlaces`(ST_DWithin/ST_Distance/jsonb_exists/CASE 정렬: `PlaceSearchSizeAndDistanceIntegrationTest`), `findPlaceDetail`(`PlaceDetailIntegrationTest`), `PlaceRepository.findPendingPetPolicySync`(`TourPetPolicyIngestionIntegrationTest`), `ReviewRepository` 평균 평점 `@Query`(`Sprint2FullFlowIntegrationTest`). 나머지 저장소 메서드는 파생 쿼리.
  - **배경**: 이번 작업 중 `PlaceRepositoryImpl`의 `ST_DWithin`/`ST_Distance` QueryDSL 템플릿이 Hibernate 6 HQL 파서에서 파싱 오류(`unrecognized cast target type: geography`) 및 타입 불일치(`SemanticException`)로 실제로는 전혀 동작하지 않았음을 발견하고 수정했다(`geography(...)` 함수 호출 + `cast(... as boolean)` 패턴으로 교체). 기존 `PlaceRepositorySearchTest`/`PlaceQueryServiceTest`/`PlaceControllerTest`가 전부 Mockito Mock 기반이라 실제 쿼리 실행 경로를 한 번도 검증하지 못했기 때문에 Sprint 1 "완료" 이후 지금까지 발견되지 않았던 것으로 보인다.
  - **DoD**: 공간/거리 관련 QueryDSL 커스텀 쿼리(및 향후 추가되는 네이티브 함수 템플릿)에 대해 최소 1개 이상의 실제 PostGIS DB 기반 통합 테스트를 필수화하는 컨벤션 수립(예: `PlaceSearchSizeAndDistanceIntegrationTest` 패턴 재사용/확장). 다른 도메인의 유사 위험(Mock만으로 커버된 실DB 의존 로직)도 함께 점검.
- [x] `TSK-FE-014` [P2] `types/place.ts`의 `Place`/`PetPolicy` 타입이 실제 API 응답과 불일치 — **완료 (2026-11-23)**
  - **구현**: 응답과 맞지 않던 `Place`/`PetPolicy`를 삭제하고 장소 타입을 `PlaceSearchItem`(검색·상세 공용) 하나로 통일. 이를 쓰던 `placeStore`도 `PlaceSearchItem`으로 변경. `MatchResult`(PASS/WARN/DENY 설계용)는 유지.
  - **배경**: `Place`/`PetPolicy`는 `DOMAIN.md`에 정의된 중첩 구조(`petPolicy: { allowedSizes, isIndoorAllowed, ... }`)를 따르지만, 실제 백엔드 `PlaceSearchResponseDto`는 평탄한(flat) 구조로 응답한다. 두 타입 모두 현재 어느 컴포넌트에서도 실사용되지 않는 아스퍼레이셔널(aspirational) 타입으로 방치되어 있었다. 이번 작업에서는 기존 타입을 건드리지 않고 실제 응답과 일치하는 `PlaceSearchItem`(`types/place.ts`)을 신규로 추가해 `SearchPage.vue`에서 사용하도록 했다.
  - **DoD**: `Place`/`PetPolicy`를 실제 API 응답 구조에 맞게 재정의하거나, 장소 상세 API(TSK-BE-029) 구현 시 함께 정리하여 중복 타입을 제거.
- [x] `TSK-FE-015` [P2] `usePlaceStore`/`usePetStore` Pinia 스토어가 데이터 페칭에 관여하지 않음 — **완료 (2026-11-23, 15-1~15-5)**
  - **세부 작업**: 15-1 반려동물 스토어 → 15-2 로그아웃 시 스토어 초기화 → 15-3 장소 검색 스토어(상세에서 돌아오면 검색 상태 유지, 메뉴로 새로 들어오면 초기화) → 15-4 즐겨찾기 스토어 → 15-5 RULES.md 1.2 갱신. 한 화면에서만 쓰는 데이터(지도, 홈, 마이페이지, 내 리뷰, 상세 본문·리뷰)와 일회성 요청(로그인·회원가입 등)은 화면에서 직접 호출 유지.
  - **15-1 (완료)**: `petStore`에 `fetchPets`/`ensurePets`/`createPet`/`updatePet`/`deletePet`/`setRepresentative` 액션과 `representativePet` getter. 반려동물 화면은 들어올 때마다 새로 조회, 장소 탐색은 이미 받은 목록 재사용(`ensurePets`). 서버 대표 반려동물과 겹치던 `activePetId`(localStorage) 제거.
  - **15-2 (완료)**: `authStore.logout()`이 `petStore`를 비우고 예전 `petspot_active_pet_id` 값도 지움. 테스트 1건 추가.
  - **15-3 (완료)**: `placeStore`가 장소 탐색의 검색 조건(검색어·카테고리·크기·확인된 곳만·거리순·반경·좌표)과 결과·페이지·로딩·오류를 보관하고 `search(page)` 액션으로 조회. 화면은 `storeToRefs`로 연결. 뒤로/앞으로 가기로 돌아오면(Vue Router 기록의 `forward`가 있으면) 그대로 보여 주고, 메뉴·링크로 새로 들어오면 `$reset()` 후 다시 검색. 라우터에 `scrollBehavior` 추가(뒤로 가기는 이전 스크롤 위치, 새 화면은 맨 위). 기능 없던 필터 필드(실내 전용·목줄 해제·선택 장소) 제거. 로그아웃 시 `placeStore`도 초기화. 테스트 1건 추가(복원·초기화).
  - **15-4 (완료)**: 신규 `favoriteStore` — `fetchFavorites`/`ensureStatus`/`addFavorite`/`removeFavorite`, `isFavorited(placeId)` getter. 목록을 받은 뒤엔 목록이, 받기 전엔 장소별 확인 값이 기준이고 추가·해제가 둘 다 갱신한다. 즐겨찾기 화면은 들어올 때마다 새로 조회, 장소 상세는 이미 아는 값이면 `GET /favorites/{placeId}`를 생략. 로그아웃 시 초기화. 테스트 1건 추가(목록이 있으면 상태 재요청 안 함).
  - **15-5 (완료)**: `docs/RULES.md` 1.2를 실제 스토어 구조와 "데이터 조회 위치" 규칙(공유 데이터는 스토어 액션, 한 화면 전용·일회성 요청은 화면에서 직접, 오류 문구는 화면, `ensureXxx`/`fetchXxx` 이름 규칙, 로그아웃 초기화 목록)으로 갱신.
  - **배경**: TASKS.md Feature 3.1에 이미 기록된 기존 기술부채("각 페이지가 store action을 거치지 않고 apiClient를 직접 호출")가 이번에 재구현한 `SearchPage.vue`에도 동일하게 적용된다(기존 코드 패턴을 그대로 따름). `usePlaceStore.places`/`usePetStore.pets`는 여전히 채워지지 않는다. `PlaceDetailPage.vue`의 즐겨찾기 연동(2026-08-18)도 `favoriteStore` 없이 동일 패턴으로 구현되어 이 부채가 계속 누적되고 있음.
  - **DoD**: 스토어 리팩토링을 별도 스프린트로 계획할 때 장소 검색 페이지도 함께 포함.
- [x] `TSK-BE-030` [P2] 장소 단건 즐겨찾기 여부 확인 전용 API 부재 — **완료 (2026-11-23)**
  - **구현**: `GET /api/v1/favorites/{placeId}` → `{ placeId, favorited }`(로그인 필요, 없는 장소도 false). 장소 상세 화면은 전체 목록 대신 이 API를 호출.
  - **결정**: 장소 상세 응답에 `isFavorited`를 넣는 안은 채택하지 않음 — 상세 API는 비로그인 공개 API이고 검색과 같은 응답 DTO를 쓰므로, 사용자별 값을 섞으면 검색 결과에선 항상 비어 있는 필드가 생기고 향후 상세 캐시(`TSK-INF-003`)도 어려워진다.
  - **배경**: 이번 장소 상세 즐겨찾기 토글 연동(2026-08-18) 작업 중 확인한 기존 백엔드 API에는 특정 장소 1건에 대한 즐겨찾기 여부만 확인하는 엔드포인트(예: `GET /favorites/{placeId}/status`)가 없다. `PlaceDetailPage.vue`는 이를 우회해 기존 `GET /users/me/favorites`(전체 목록)를 호출한 뒤 클라이언트에서 `placeId` 일치 여부를 찾는 방식으로 구현했다(요구사항에 따라 기존 API를 최대한 재사용). 즐겨찾기 수가 많아지면 상세 페이지 진입마다 불필요하게 전체 목록을 내려받는 비효율이 있다.
  - **DoD**: 즐겨찾기 수 증가에 따른 실측 성능 영향을 확인한 뒤, 필요 시 단건 상태 확인 전용 API(또는 장소 상세 응답에 `isFavorited` 필드 포함) 추가를 검토.
- [x] `TSK-QA-002` [P1] Playwright E2E 테스트 하네스 부재 (`TSK-FE-008` 리뷰 기능 검증에서 식별, 2026-08-18) — **완료 (2026-11-23)**
  - **구현**: `@playwright/test` 1.62.1(이미 받아 둔 Chromium 재사용), `frontend/playwright.config.ts`, `npm run e2e`. Playwright가 백엔드(`bootRun`, 포트 8090, E2E 전용 DB `petspot_e2e`, 메일 계정 비움)와 Vite(포트 3100)를 직접 띄운다. `e2e/prepare-db.mjs`가 DB가 없으면 만들고, 서버가 뜬 뒤(Flyway 완료) `e2e/global-setup.ts`가 데이터 테이블을 비우고 테스트 장소(공공데이터 아님 → TourAPI 호출 없음)를 넣는다. DB 접근은 Node 드라이버 없이 `docker exec petspot-db psql`.
  - **시나리오** (`e2e/review-flow.e2e.ts`): API 회원가입 → 화면 로그인 → 장소 검색 → 상세 → 리뷰 작성(별점 4) → 새로고침 후 리뷰·리뷰 수 유지 → 즐겨찾기 → 즐겨찾기 목록 확인. 2회 연속 실행 통과(약 20초).
  - **설정 변경**: E2E Vite 서버는 API를 상대 경로(`/api/v1`)로 부르고 프록시 대상을 `VITE_API_PROXY_TARGET`로 받는다. 이때만 프록시가 `Origin` 헤더를 지운다(브라우저 입장에서 같은 출처, 백엔드 CORS 설정은 그대로). 평소 개발 서버 동작은 변경 없음.
  - **CI**: GitHub Actions 연동은 `TSK-INF-006`에서(PostgreSQL 서비스 + `TEST_DB_URL`/`E2E_DB_CONTAINER` 조정 필요).
  - **배경**: 장소 상세 리뷰 조회/작성 기능의 실브라우저 검증을 위해 로컬에 Playwright를 임시 설치하고, DB에 임시 시드 장소/계정 데이터를 스크립트로 직접 심어 수동으로 시나리오(로그인→검색→상세→리뷰 작성→새로고침→즐겨찾기 확인)를 실행했다. 저장소에는 재사용 가능한 Playwright 설정, 테스트용 DB 초기화/시드 스크립트, `npm run e2e` 같은 표준 진입점이 없어 매번 이 과정을 수작업으로 반복해야 한다.
  - **DoD**: `playwright.config.ts` 및 `frontend`(또는 루트) `e2e/` 디렉터리 신설, 테스트 전용 DB 시드/정리 스크립트 작성, CI에서 실행 가능한 `npm run e2e` 스크립트 추가. 최소한 이번에 검증한 리뷰 작성 플로우를 회귀 테스트로 고정.
- [x] `TSK-FE-016` [P2] `types/user.ts`의 `User`(로그인 응답 매핑) 타입이 실제 API 응답과 불일치 (`TSK-FE-011` MyPage 연동에서 식별, 2026-08-27) — **완료 (2026-11-23)**
  - **구현**: `User`를 로그인 응답(`UserSummaryDto`)과 같게 정리 — `pets`/`activePetId` 제거, `role` 추가, `avatarUrl`은 null 허용. 테스트 6개 파일의 로그인 가짜 데이터도 맞춤. 반려동물은 계속 `GET /pets`로 조회.
  - **배경**: `User` 인터페이스에 `pets: Pet[]`/`activePetId?: string` 필드가 있지만, 실제 로그인 응답(`UserLoginResponseDto.UserSummaryDto`)은 `id`/`email`/`nickname`/`avatarUrl`/`role`만 내려주며 `pets`/`activePetId`는 응답에 존재한 적이 없다(항상 빈 배열/undefined로만 취급되어 왔음, `PetPage`/`SearchPage`가 각자 `GET /pets`를 직접 호출하는 것도 이 때문으로 추정). `Pet`(`TSK-FE-010`) 때와 달리 이번에는 `authStore`/여러 페이지의 로그인 mock 데이터가 이 타입에 의존하고 있어 영향 범위가 넓아, 이번 작업 범위에서는 임의로 정리하지 않고 백로그로만 기록.
  - **DoD**: `User` 타입에서 실제로 내려오지 않는 `pets`/`activePetId`를 제거하거나, 실제로 필요하다면 `role`을 타입에 추가하고 `pets` 관련 필드는 별도 API 응답으로 명확히 분리. 변경 시 `authStore`, 관련 스펙(`PlaceDetailPage.spec.ts` 등)의 로그인 mock 데이터도 함께 정리.
- [x] `TSK-FE-017` [P1] 지도에 장소 마커 연동 (`TSK-FE-007` 0단계 이후 다음 단계, 2026-09-09 완료)
  - **배경**: 2026-08-27에 한 차례 기존 `GET /places/search` 재사용 마커 표시 + 마커 클릭 카드 + 상세 이동까지 구현했었으나(`4a4b00c`), 이후 요청에 따라 "SDK 로딩/지도 렌더링 자체 검증"에만 집중하도록 의도적으로 되돌렸다(`MapPage.vue`에서 장소 조회/마커 코드 제거). 2026-09-09에 `MapPage.vue`가 다시 장소 마커 연동을 포함한 상태로 확인되어(사전 확보 작업으로 추정), 이번 작업에서 요구사항 충족 여부를 재검증하고 완료로 기록.
  - **DoD**: 기존 `GET /places/search` 재사용(신규 API 없음)해 지도 중심 기준 장소 마커 표시, 마커 클릭 시 최소 정보 카드(장소명/카테고리/평점/리뷰수), 카드에서 `/place/:id` 이동. 뷰포트 기준 재조회(지도 이동/확대·축소 시 디바운스 재검색)는 이번 범위에서 명시적으로 제외하고 `TSK-FE-018`로 별도 기록(아래 참고).
- [x] `TSK-FE-018` [P3] 지도 뷰포트 이동/확대축소 시 디바운스 재검색 (`TSK-FE-017`에서 범위 제외, 2026-09-09 신규) — **완료 (2026-11-20)**
  - **구현 (프런트만, 기존 `GET /places/search` 재사용)**: Kakao 지도 `idle` 이벤트(이동·확대·축소 종료)에 400ms 디바운스 → 지도 중심과 보이는 영역 모서리까지 거리로 반경 계산(1~50km로 제한) → 가까운 순 최대 100곳 조회 후 마커 다시 그림. 직전 검색 대비 중심 이동이 반경의 25% 미만이고 반경 변화가 20% 미만이면 재검색하지 않음(지도 생성 직후 idle 포함). 요청 번호로 늦게 도착한 이전 응답 무시, 재검색 실패 시 기존 마커 유지 + 오류 표시, 언마운트 시 리스너 해제·대기 중 재검색 취소. 지도 위에 "이 지역 장소 N곳(전체 M곳 중 가까운 순 · 확대 안내)" 상태 문구 추가. 거리 계산 유틸 `utils/geo.ts`(Haversine) 신규.
  - **실데이터 측정 (Docker, 9,630곳)**: 서울시청 화면(반경 2.8km) 606곳 중 100곳, 서울 축소(50km) 5,939곳 중 100곳, 부산(2.8km) 23곳, 제주 축소(50km) 330곳 중 100곳. 응답 약 0.1초. 아래 "서울 데이터 10곳뿐"이라는 기존 기록은 실측과 달랐다(서울시청 2.8km 안에만 606곳).
  - **범위 제외**: 마커 클러스터링 — 한 번에 최대 100곳만 표시하므로 이번에는 넣지 않음. 표시 수를 늘리거나 겹침이 문제되면 Kakao `MarkerClusterer`(SDK `libraries=clusterer`) 도입 검토.
  - **검증**: 프런트 Vitest 145/145(신규 14: 재검색 10, `geo` 4), type-check·build 통과.
  - **우선순위 상향 → P1 (2026-11-19)**: 전국 적재 결과 서울 데이터가 10곳뿐이라, 지도가 서울시청 반경 5km만 조회하고 이동 시 재검색하지 않는 현재 구조로는 지도에 장소가 거의 나오지 않는다. Sprint 3 마감 전 필수.
  - **배경**: `TSK-FE-017` 요구사항에서 지도 드래그/이동 시 재검색은 명시적으로 범위 밖으로 지정되었다. 현재 `MapPage.vue`는 최초 마운트 시 1회만 `GET /places/search`를 호출한다.
  - **DoD**: 지도 `dragend`/`zoom_changed` 이벤트에 디바운스를 걸어 새 중심 좌표 기준으로 재검색, 최소 이동 거리 임계값 적용, 마커 클러스터링도 함께 검토(마커 수가 많아질 경우 대비).
- [x] `TSK-BE-031` [P2] `Place` 엔티티의 실내/실외/목줄 자유구역 정책 필드가 API 응답에 노출되지 않음 (`TSK-FE-008` 반려동물 동반 수칙 보강에서 식별, 2026-08-27) — **완료 (2026-11-23, 실내 출입만)**
  - **구현**: 검색·상세 공용 응답(`PlaceSearchResponseDto`)에 `isIndoorAllowed`(true/false/null) 추가, 장소 상세 동반 조건 배지에 "실내 동반 가능"/"실내 출입 불가" 표시(null이면 표시 안 함). 실외 동반·목줄 자유구역은 근거 데이터가 없어 제외.
  - **실데이터 (2026-11-23)**: 실내 출입 정보가 있는 장소 28곳(정책 조회가 진행되면 늘어남).
  - **검증**: 백엔드 278 tests(2 skip, 상세 조회 통합 테스트에 true/false·null 검증 추가), 프런트 Vitest 149/149(신규 1), type-check 통과.
  - **현황 (2026-11-19)**: `TourApiPetPolicyParser`가 "실내 시설 입장 불가" 등에서 실내 출입 여부를 해석해 `is_indoor_allowed`에 저장하기 시작했다. 응답 DTO에 `isIndoorAllowed`만 추가하면 된다(실외/목줄 자유구역은 근거 데이터 없음).
  - **배경**: `Place` 엔티티에는 `isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone` 컬럼이 이미 존재하지만, `PlaceSearchResponseDto`(검색/상세 공용 Projection)에는 `allowedSizes`/`maxWeightLimitKg`만 포함되어 있어 프런트엔드가 이 값을 받을 수 없다. 이번 작업(장소 상세 반려동물 동반 수칙 섹션)에서는 요구사항에 따라 실제 API가 제공하는 필드만 표시했고, 임의로 DTO를 확장하지 않았다.
  - **DoD**: 실내/실외/목줄 자유구역 정보를 반려동물 동반 수칙에 노출할 필요가 있는지 제품 우선순위를 확인한 뒤, 필요 시 `PlaceSearchResponseDto`에 해당 필드 추가(QueryDSL Projection 컬럼 추가) 및 프런트엔드 표시 UI 구현.
- [x] `TSK-BE-032` [P2] 장소 평점(`rating`) 기본값 불일치 — 리뷰 0건인데 신규 생성 시 5.0, 리뷰 전부 삭제 시 0.0 (`TSK-BE-022` 보강 중 식별, 2026-11-19) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **배경**: `Place` 생성자는 `rating`이 `null`이면 `5.0`으로 채우지만(리뷰가 하나도 없는데 만점으로 표시됨), `ReviewService.updatePlaceRatingAndReviewCount()`는 남은 리뷰가 0건이면 `0.0`으로 재계산한다. 같은 "리뷰 0건" 상태가 생성 경로에 따라 5.0/0.0으로 달라지고, TourAPI로 적재되는 모든 신규 장소가 평점 5.0으로 노출된다(평점 기준 정렬/인기 장소에서 리뷰 없는 장소가 상위에 올 수 있음). `Sprint2FullFlowIntegrationTest`는 현재 동작(생성 5.0 → 삭제 후 0.0)을 그대로 고정해 두었다.
  - **DoD**: "리뷰 없음"의 표현을 하나로 통일(권장: `rating=null` 또는 0.0 + 프런트에서 "평점 없음" 표시)하고, 기존 데이터 마이그레이션 여부 결정, 대시보드 인기/추천 정렬 기준 영향 확인, 위 통합 테스트 기대값 갱신.
- [x] `TSK-BE-033` [P1] 프로필 수정(`PUT /api/v1/users/me`) 시 닉네임 중복 검증 누락 (`TSK-BE-023` 에러 명세 작성 중 식별, 2026-11-19) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **배경**: 회원가입은 `existsByNickname`으로 중복을 막지만(`DUPLICATE_NICKNAME` 409), `UserProfileService.updateProfile()`은 중복 확인 없이 닉네임을 변경한다. DB에도 `nickname` UNIQUE 제약이 없다. 아이디 찾기(`POST /api/v1/auth/find-id`)는 닉네임으로 `findFirstByNicknameAndStatus`를 조회하므로, 중복 닉네임이 생기면 **다른 회원의 (마스킹된) 이메일이 반환될 수 있다**.
  - **DoD**: 프로필 수정 시 본인 제외 닉네임 중복 검사 + 409 응답(`@ApiErrorCodes`에 `DUPLICATE_NICKNAME` 추가), 기존 중복 데이터 점검 후 `nickname` UNIQUE 제약 추가(Flyway) 검토, 테스트 추가.
- [x] `TSK-BE-034` [P2] 회원가입과 비밀번호 변경의 비밀번호 규칙 불일치 (`TSK-BE-023` 에러 명세 작성 중 식별, 2026-11-19) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **배경**: `ChangePasswordRequestDto`는 `@Pattern`(영문+숫자+특수문자, 8~100자)을 강제하지만 `UserRegisterRequestDto`는 `@Size(8~100)`만 검사한다. 프런트엔드 회원가입 화면은 패턴을 검사하므로 정상 사용 시에는 드러나지 않지만, API를 직접 호출하면 약한 비밀번호로 가입할 수 있다.
  - **DoD**: 회원가입 DTO에 동일한 `@Pattern` 적용(또는 공통 커스텀 어노테이션으로 통합), 테스트 추가.
- [x] `TSK-BE-035` [P3] 비즈니스 예외가 `ErrorCode`/`BusinessException`을 사용하지 않음 (Refactoring Sprint "Exception 개선" 항목의 구체화, 2026-11-19) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **배경**: `ErrorCode` enum과 `BusinessException`이 정의되어 있지만 실제 예외 클래스(`PlaceNotFoundException` 등)는 모두 `RuntimeException`을 직접 상속하고, 메시지가 서비스 코드 곳곳에 하드코딩되어 있다(예: "장소를 찾을 수 없습니다." vs "장소 정보를 찾을 수 없습니다."). `GlobalExceptionHandler`도 예외 타입마다 처리기를 하나씩 두고 있다. `TSK-BE-023`에서는 Swagger 에러 명세의 기준으로 `ErrorCode`를 사용했으므로, 런타임 메시지와 문서 예시 사이에 문구 차이가 일부 있다.
  - **DoD**: 예외 클래스가 `BusinessException(ErrorCode)`를 상속하도록 통일, `GlobalExceptionHandler`를 `BusinessException` 단일 처리기로 단순화, 필요 시 응답 본문에 에러 코드 필드 추가(프런트엔드 영향 검토).
- [x] `TSK-DATA-003-C` [P0] 전국 초기 적재 — **목록 완료 (2026-11-19)**: 9,630곳 적재(좌표 결측 0, 실패 페이지 0). 정책은 `TSK-DATA-011`로 나눠 진행 중(812곳 완료).
- [x] `TSK-DATA-011` [P1] 남은 반려동물 정책 조회 (약 8,800곳) 및 조회 우선순위 조정 (2026-11-19 신규) — **완료 (2026-12-05)**
  - **완료 (2026-12-05 03:00 배치)**: 11-24부터 매일 자동 배치로 쇼핑을 하루 800곳씩 조회, 마지막 726곳으로 끝남(기간 중 실패 0, 한도 초과 0). 12-06부터 정책 조회 대상 0곳. 노출 장소 9,595곳 모두 정책 조회 완료. 크기 정보 있음 824곳(대형견 허용 확인 723곳) — 쇼핑 8,626곳 중 크기 정보는 23곳뿐이라, 쇼핑 정책 보강은 사용자 기록(v1.3 후보)으로 넘긴다.
  - **순서 변경**: 정책 조회 대상을 쇼핑이 아닌 장소 먼저, 같은 그룹 안에서는 최근 등록 순으로 고른다(`PlaceRepository.findPendingPetPolicySync`, 기존 최근 등록 순 메서드 대체). 실DB 통합 테스트로 "쇼핑이 더 최근 등록이어도 뒤" 검증. 백엔드 277 tests 통과(2 skip).
  - **1차 실행 (2026-11-23, 목록 단계 생략, 800곳)**: 800곳 모두 정책 반영, 실패 0, 약 2분 40초. 크기 정보가 있는 장소 30곳 → 690곳(대형견 허용 확인 593곳, 중형견 622곳, 소형견 690곳). 유형별 조회 완료: 관광지·레포츠 698/830, 음식점·카페 59/70, 숙박 57/67, 문화시설 20/24.
  - **2차 실행 (2026-11-23, 157곳)**: 같은 날 1차 800곳을 이미 조회해 일일 한도 안으로 `--public-data.batch.pet-policy-max-calls=157`로 실행. 157곳 모두 반영, 실패 0, 약 40초. **쇼핑 아닌 장소 991곳 정책 조회 완료.**
    - 유형별 크기 정보 있음(대형견 허용): 관광지·레포츠 755/830(684), 숙박 32/67(0), 음식점·카페 9/70(5), 문화시설 20/24(15). 실내 출입 정보 33곳.
  - **남은 일**: 쇼핑 7,861곳(정책 문구가 거의 없어 낮은 우선순위, 지금까지 778곳 중 크기 정보 4곳). 하루 800곳씩 약 10일. 실행 명령은 `TourDataBatchRunner` 주석의 명령에 `--public-data.batch.sync-place-list=false` 추가. 쇼핑을 끝까지 조회할지는 결과 대비 효용이 낮아 운영 배치(`TSK-DATA-012`) 때 함께 판단해도 된다.
  - **배경**: 배치가 1회 최대 800곳씩 정책을 조회한다(일일 트래픽 한도). 최근 등록 순으로 처리하다 보니 정책 문구가 거의 없는 쇼핑(전체의 90%)을 먼저 처리했다 — 812곳 중 동반 가능 동물 문구가 있는 곳: 관광지·레포츠 28곳 중 24곳, 쇼핑 779곳 중 6곳.
  - **DoD**: 관광지·레포츠·숙박·음식점(약 990곳)을 먼저 조회하도록 순서 변경 후 배치 실행. 이후 쇼핑은 낮은 우선순위로 이어서 진행.
- [x] `TSK-DATA-012` [P2] `petTourSyncList2` 기반 증분 동기화 (2026-11-19 신규) — 매번 전국 목록(약 97회 호출)을 다시 받지 않고 변경된 장소만 갱신. 운영 단계에서 배치를 다시 켤 때 선행. — **완료 (2026-11-23)**
  - **API 실측 (2026-11-23)**: `petTourSyncList2`는 `areaBasedList2`와 같은 필드 + `showflag`(1 노출/0 숨김). `modifiedtime`은 수정 시각 **앞자리 일치**("202611" → 11월 수정 577건, "20261101" → 그날). 조건 없이 부르면 10,095건 = 노출 9,632 + **숨김 463**(기존 전국 적재는 숨김을 알 수 없었음). 결과가 없으면 `items: ""`, 1건이면 `item`이 객체 — 목록 DTO가 둘 다 읽도록 수정(빈 날 조회가 "Header Null"로 실패하던 문제를 실제 실행에서 발견).
  - **구현**: `TourPlaceSyncService` — 마지막 동기화 날짜(`public_data_sync_state`, V14)부터 오늘까지 날짜별 조회(마지막 날 하루 겹침), 보통 하루 1~2회 호출. 노출 장소는 등록·갱신하고 수정 시각(`places.public_data_modified_at`)이 새로우면 정책·상세 조회 시각을 비워 다시 조회하게 함(정책은 배치, 상세는 화면 첫 조회. 관리자 정책은 보호 유지). 숨김 장소는 `places.hidden_at`으로 검색·지도·홈·정책 조회 대상에서 제외(리뷰·즐겨찾기 연결 때문에 삭제하지 않고 상세 조회는 유지, 다시 노출되면 복구). 모든 날짜를 받았을 때만 진행 날짜를 옮김. 기준 날짜가 없거나 31일 넘게 밀리면 전체 조회(약 101회). 배치의 목록 단계를 전국 재적재(`areaBasedList2`)에서 이것으로 교체, 첫 실행 기준일은 `public-data.batch.sync-since`.
  - **실행 (2026-11-23, 개발 DB)**: `sync-since=20261119`로 11/19~11/23 5회 호출, 기간 중 수정 16곳 중 적재 이후 수정된 12곳(관광지)을 정책·상세 재조회 대상으로 표시, 숨김 0. 같은 기간 재실행 시 변경 0(겹쳐 받아도 안전). 진행 날짜 2026-11-23 저장 — 이후 실행은 `sync-since` 없이 이어서 진행.
  - **검증**: 백엔드 285 tests(2 skip) — 실DB 통합 테스트 `TourPlaceSyncIntegrationTest`(변경·신규·숨긴 신규 미등록·재실행 안전, 숨김 시 검색·인기·최근·정책 대상 제외 후 복구, 실패 시 진행 날짜 유지), 실제 응답 fixture 기반 클라이언트 테스트(showflag·수정 시각, 빈 날·1건), 조회 날짜 계산, 배치 단계 테스트 갱신.
  - **자동 실행 켬 (2026-11-23)**: Docker(prod 프로필)에서 매일 03:00 KST 실행(`application-prod.yml`의 `enabled: ${PUBLIC_DATA_BATCH_ENABLED:true}`, 끄려면 `.env`에 `PUBLIC_DATA_BATCH_ENABLED=false`). 로컬 개발·테스트는 계속 꺼짐. 배포 컨테이너에서 설정값(true, prod, KST) 확인. 첫 실행은 2026-11-24 03:00 — 재조회 대상 12곳을 먼저, 이어서 쇼핑 7,861곳 정책을 하루 800곳씩(약 10일).
- [x] `TSK-FE-019` [P1] 크기 필터 시 정책 미확인 장소 처리 (2026-11-19 신규) — **완료 (2026-11-20)**
  - **백엔드**: `sizeCategory` 조건을 "허용 확인(allowed_sizes에 포함) 또는 정보 없음(allowed_sizes=null)"으로 변경, 허용 안 됨이 확인된 장소(allowed_sizes가 있는데 해당 크기 없음)만 제외. 크기 조건이 있으면 정렬 맨 앞에 "허용 확인 먼저" 기준 추가(거리순·평점순 모두). 기존 동작(확인된 곳만)은 신규 파라미터 `sizeVerifiedOnly=true`로 유지. 체중 조건(`maxWeight`)은 원래부터 null 포함이라 변경 없음.
  - **프런트(장소 탐색)**: 크기 필터 사용 시 "○○견 동반이 확인된 곳만 보기" 체크박스와 안내 문구, 크기 정보 없는 장소 카드에 "크기 조건 확인 필요" 배지.
  - **실데이터 (Docker DB)**: 대형견 9,624곳(허용 확인 24곳이 1~2페이지, 이후 정보 없음 / 소형·중형 전용 6곳 제외), 대형견 확인된 곳만 24곳, 소형견 9,630곳, 소형견 확인된 곳만 30곳(기존 결과).
  - **검증**: 백엔드 전체 테스트 통과(크기 필터 통합 테스트 갱신·추가: 확인→미확인 순서, 불가 확인 제외, 페이지 경계 유지, verifiedOnly), 프런트 Vitest 148/148(신규 3), type-check·build 통과.
  - **배경**: 로그인 사용자는 대표 반려동물 크기가 크기 필터 기본값으로 적용되는데, 크기 정보가 확인된 장소가 9,630곳 중 30곳뿐이라 장소 탐색 결과가 30건만 나온다(ADR-007: 미확인은 허용으로 간주하지 않음).
  - **DoD (권장안)**: 크기 필터 시 허용이 확인된 장소를 먼저, 정책 미확인 장소는 그 뒤에 "동반 조건 확인 필요" 배지와 함께 표시. 크기 불가가 확인된 장소만 제외. 백엔드 검색 조건/정렬 + 프런트 배지.
- [x] `TSK-FE-020` [P2] 쇼핑(전체의 90%) 비중 처리 (2026-11-19 신규) — 카테고리 매핑 수정 결과 8,639곳이 쇼핑. 기본 목록이 상점으로 채워지므로 기본 정렬에서 뒤로 보내거나 기본 필터에서 제외하는 방안 결정. — **완료 (2026-11-23, 정렬에서 뒤로)**
  - **결정**: 제외하지 않고 정렬에서 뒤로 보낸다(결과 수 유지, 쇼핑을 찾는 사용자는 카테고리로 선택).
  - **구현 (백엔드 검색 정렬)**: 카테고리 조건이 없으면 쇼핑을 다른 장소 뒤에 둔다. 정렬 순서: 크기 허용 확인 먼저(크기 조건 시) → 쇼핑 후순위 → 거리 또는 평점 → 리뷰 수 → id. 장소 탐색·지도 모두 같은 검색 API라 함께 적용(지도는 보이는 영역 안에서 쇼핑 아닌 장소부터 최대 100곳, 상태 문구에 "쇼핑은 뒤로" 추가). 홈 대시보드(인기·최근 장소)는 별도 쿼리라 이번 범위 밖.
  - **검증**: 실DB 통합 테스트 추가(더 가까운 쇼핑도 뒤, 평점순도 같은 규칙, 쇼핑 카테고리 선택 시 거리순 그대로).
- [x] `TSK-FE-022` [P2] 홈 대시보드 인기·최근 장소의 쇼핑 비중 (2026-11-23 신규, `TSK-FE-020` 후속) — **완료 (2026-11-23)**
  - **배경**: 검색에는 쇼핑 후순위를 적용했지만 홈 대시보드(인기·최근 장소 각 10곳)는 별도 쿼리라 쇼핑(금거래소 지점 등)으로 채워졌다. 리뷰가 아직 없어 모든 장소의 평점이 0.0이라 인기 순도 사실상 임의 순서였다.
  - **구현**: `PlaceRepository.findPopularPlaces`/`findRecentPlaces`(`@Query`)로 교체 — 쇼핑을 뒤로 보낸 뒤 인기는 평점 → 리뷰 수 → 최근 등록, 최근은 최근 등록 순. 추천 장소는 인기 장소를 그대로 씀(AI 추천 전까지).
  - **검증**: 실DB 통합 테스트 1건(쇼핑이 평점이 높고 더 최근이어도 뒤), 대시보드 서비스 테스트 갱신.
- [x] `TSK-FE-023` [P1] 모바일 화면 기본 대응 (2026-11-23 신규, 휴대폰 크기 실측 점검에서 식별) — **완료 (2026-11-23)**
  - **점검 (iPhone 13 390px, 소형 안드로이드 320px, 11개 화면)**: 가로 넘침은 없었으나 ① 768px 미만에서 상단 메뉴가 숨겨지고 대체 메뉴가 없어 탐색·지도·즐겨찾기·마이페이지로 이동할 수 없음 ② 한글이 글자 단위로 끊김("반려동/물", "즐겨찾/기") ③ 장소 상세 상단(이름·즐겨찾기·평점 한 줄)이 좁아 깨짐.
  - **구현**: ① 휴대폰 하단 탭(홈·탐색·지도·즐겨찾기·마이, `MainLayout`) — 상세는 탐색, 내 반려동물·내 리뷰는 마이 탭 활성. 탭 높이만큼 아래 여백, 아이폰 하단 안전 영역 반영(`viewport-fit=cover`). ② 전역 `word-break: keep-all` + 긴 문자열만 `overflow-wrap: anywhere`. ③ 상세 상단을 휴대폰에서는 이름 아래 평점·즐겨찾기 한 줄로, 넓은 화면은 기존 배치. 로그아웃·즐겨찾기 버튼 터치 높이 확대.
  - **후속**: `TSK-FE-024`로 진행.
- [x] `TSK-FE-024` [P2] 모바일 화면 다듬기 (2026-11-23 신규, `TSK-FE-023` 후속) — **완료 (2026-11-23)**
  - **장소 탐색 목록형**: 휴대폰(640px 미만)에서는 작은 사진(96px)을 왼쪽에 둔 한 줄 목록, 넓은 화면은 기존 큰 사진 카드. 휴대폰에선 "상세보기 →" 생략(카드 전체 터치).
  - **터치 영역**: 페이지 번호·이전/다음 40px(휴대폰), 휴대폰은 현재 페이지 앞뒤 1개만 표시해 320px에서도 한 줄. 로그인·회원가입·아이디/비밀번호 찾기·재설정 화면의 텍스트 링크 11개 위아래 여백 추가.
  - **홈 문구**: 개발용 표현 제거 — "추천 동반 장소 (Spring Boot API 연동)" → "추천 동반 장소", 구현되지 않은 "PASS/WARN/DENY" 소개를 실제 기능(공공데이터 동반 장소·크기별 동반 조건) 설명으로, 로딩·오류 문구도 사용자용으로(오류 원문 노출 제거). 휴대폰 상단 배너 여백·제목 크기 축소.
  - **추가 수정**: 작은 버튼(`BaseButton` sm, 상세 홈페이지·길찾기 링크, 홈 새로고침)도 휴대폰 터치 높이 확대. `TSK-FE-023`의 긴 문자열 줄바꿈 규칙 때문에 320px 비로그인 헤더가 "PetSpo/t", "로그/인"으로 끊기던 회귀를 발견해 헤더 항목을 줄바꿈 금지로 수정(규칙 주의사항은 `variables.css` 주석).
  - **검증**: 휴대폰 크기(390·320px) 11개 화면 재점검 — 가로 넘침 0, 32px 미만 터치 영역은 카카오 지도 로고만 남음. 장소 탐색 화면 길이 4,573px → 2,831px(390px 기준). 프런트 158 tests, 빌드, E2E 통과.
- [x] `TSK-DATA-013` [P1] 장소 대표 사진 보강 (2026-11-23 신규, 배포 화면에서 사진 없는 장소가 많다는 피드백) — **완료 (2026-11-23)**
  - **원인 분석**: 깨진 주소는 드묾(표본 460개 중 457개 정상, 실패 3개는 작은 사진 404). 주 원인은 관광공사 목록에 대표 사진이 아예 없는 장소 159곳 — 숙박 52/67(78%), 음식점·카페 31/70(44%), 관광지 62/830. 그밖에 `http://` 주소 58곳(HTTPS 공개 시 깨질 위험, https로 열림 확인).
  - **구현**: 상세 사진(detailImage2) 첫 장을 대표 사진으로 사용(`Place.applyTourApiDetail`), 사진 없는 목록 갱신이 이 값을 지우지 않게 함. 배치 3단계 "사진 보강"(`TourPlaceImageBackfillService`, 하루 최대 100곳, `image-backfill-max-places`) — 대표 사진 없고 상세 미조회인 장소의 상세를 미리 받음(쇼핑 아닌 장소 먼저). 관광공사 http 사진 주소는 저장 시 https로(`TourApiImageUrls`). V15: 기존 http→https, 빈 문자열→NULL, 상세 사진 있는 장소 대표 사진 채움.
  - **실행 (2026-11-23, 개발 DB)**: 155곳 상세 조회(실패 0) → 30곳 대표 사진 생김(소개·운영시간도 함께 채워짐), http 주소 0. **남은 사진 없음 127곳**(숙박 52 — 관광공사에 상세 사진도 없음, 음식점·카페 27, 관광지 36, 문화 3, 쇼핑 9).
  - **검증**: 백엔드 288 tests(2 skip) — 실DB 통합 테스트(사진 없는 장소만 상세 조회, 첫 사진 https로 대표 사진), 대표 사진 유지 규칙·주소 정리 단위 테스트, 배치 단계 테스트 갱신.
  - **남은 선택지**: 검색 정렬에서 사진 있는 장소를 같은 순위 안에서 먼저 보여 주기(정렬 규칙 변경이라 별도 결정), 사용자 사진 리뷰.
- [x] `TSK-FE-025` [P1] 장소 사진 표시 개선 (2026-11-23 신규, `TSK-DATA-013`과 함께) — **완료 (2026-11-23)**
  - **공용 `PlaceImage` 컴포넌트**: 작은 사진 → 원본 사진 순으로 시도(작은 사진만 깨진 경우 원본 표시), 둘 다 없거나 깨지면 장소 유형 아이콘(숙박·카페·공원 등) + "사진 준비 중". 장소 탐색·홈·즐겨찾기 카드와 상세의 사진 없음 화면에 적용(기존 회색 빈칸 대체).
  - **검증**: 프런트 158 tests(작은 사진 실패 시 원본 재시도 확인 추가, 사진 없음 테스트를 새 화면 기준으로 갱신), 빌드 통과, 배포 후 휴대폰 크기로 숙박 검색 화면 확인.
- **디자인 개편·캐릭터 (2026-11-24 신규, "디자인이 심심하다" 피드백, ADR-015, `docs/BRAND.md`)** — 순서: DES-001 → DES-002·FE-026 → FE-027 → FE-028·FE-029 → FE-030·FE-031. 결정: 민트 포인트 색 적용, 로고 교체, 글꼴 유지, 그림은 직접 제작.
- [x] `TSK-DES-001` [P1] 브랜드 가이드 확정 — **완료 (2026-11-24)**
  - `docs/BRAND.md`: 캐릭터 콩이(웰시코기, 탐색)·나비(치즈냥이, 확인) 설정과 스토리, 그림 규칙(콩이 줄무늬 금지, 소품 분리, 그림 속 글자 금지, 투명 배경), 색, 로고, 문구 톤, 등장 원칙과 화면별 장면, 1차 그림 목록과 생성 프롬프트. ADR-015.
- [x] `TSK-DES-002` [P1] 캐릭터 그림 1차 제작 (사용자 직접) — **완료 (2026-11-24)**
  - 그림 10장(포즈 7 + 얼굴 2 + 둘이 함께) 확정. 이미지 AI가 투명 배경을 만들지 못해(흰 배경 또는 그려 넣은 체크무늬) 배경은 코드로 제거: 테두리에서 이어진 밝은 무채색만 지우고, 좁은 틈(메모장 스프링 사이)으로는 번지지 않게 함, 회색 바닥 그림자는 반투명으로 유지. 둘이 함께 그림은 반다나 "PetSpot" 글자를 주변 천 질감으로 덮음.
  - `BRAND.md` 그림 규칙에 예외 추가: 둘이 함께 여행하는 장면에서는 나비도 배낭·지도 가능.
- [x] `TSK-FE-026` [P1] 디자인 기본값 정비 — **완료 (2026-11-24)**
  - **구현**: 민트·크림 색 토큰(`variables.css` `@theme` → `bg-mint-500`, `bg-cream-50` 등). 로고 교체(`BrandLogo` — 민트 지도 핀 + 발자국 + Pet/Spot, 헤더·로그인 화면). 화면 바탕 크림색, 로그인 화면 바탕 크림→민트 그라데이션, 카드 그림자를 따뜻한 색으로 부드럽게(마우스 올림 시 살짝 뜸, 동작 줄이기 설정이면 뜨지 않음). 확인된 동반 정보(허용 크기 배지, 동반 수칙·체중 아이콘)를 민트로 구분. 푸터·로그인 화면 문구를 브랜드 메시지로.
- [x] `TSK-FE-027` [P1] 캐릭터 컴포넌트와 빈 화면 적용 — **완료 (2026-11-24)**
  - **그림**: `src/assets/characters/` WebP 10장(여백 자르고 2배 해상도로 축소, 포즈 16~23KB, 둘이 함께 87KB), `CHARACTER_IMAGES`(실제 크기 포함 - 늦게 떠도 화면이 밀리지 않음).
  - **`CharacterIllust`**: 포즈·크기(xs~lg), 장식 그림이라 화면 읽기에서 제외(`alt=""`, `aria-hidden`), 지연 로딩.
  - **적용**: 로딩(`LoadingSpinner`) — 냄새 맡는 콩이(움직임은 동작 줄이기 설정이면 멈춤), 빈 화면(`EmptyState`의 `character`) — 검색·지도 결과 없음·반려동물 없음은 갸웃하는 콩이, 즐겨찾기 없음은 메모장 든 나비, 리뷰 없음은 리뷰 쓰는 나비, 404·장소 없음은 지도 든 콩이. 화면 불러오기 오류(`ErrorMessage`의 `illustrated`, 입력 오류에는 쓰지 않음) — 지도 든 콩이. 사진 없는 장소(`PlaceImage`) — 카페·음식점·쇼핑은 돋보기 나비, 나머지는 카메라 콩이(기존 유형 아이콘 대체). 버튼 안 로딩은 기존 유지. 말풍선은 `TSK-FE-029`에서.
  - **검증**: 프런트 158 tests(사진 없음 테스트를 유형별 캐릭터 확인으로 갱신), 빌드 통과, 개발 서버(Docker API 연결)에서 휴대폰 크기로 숙박·카페 검색, 결과 없음, 로딩, 오류, 404 화면 확인.
- [x] `TSK-FE-028` [P2] 홈 첫 화면 개편 — "둘이 함께" 대표 그림 + 브랜드 문구, 짧은 스토리 3줄(처음 방문자, 닫기 가능), 장소 유형 바로가기. DoD: 휴대폰 LCP 2.5초 이내(대표 그림 휴대폰용 별도 크기). **(2026-11-24 완료)**
  - 첫 화면: 진한 앰버 배너 → 크림·민트 밝은 바탕(진한 바탕에서 그림 털 가장자리 흰 테두리가 보여서), 문구 "헛걸음 없는 반려동물 여행" + "콩이와 나비가 먼저 다녀왔어요", 주 버튼은 앰버.
  - 대표 그림: `public/images/duo-together.webp`(1200px, 87KB)·`duo-together-640.webp`(휴대폰용, 37KB). `picture`로 폭 767px 이하는 640px 파일만 쓰고(3배 밀도 휴대폰이 1200px을 받던 문제), `index.html`에서 같은 조건으로 preload — 앱 JS가 뜨기 전에 그림을 받기 시작한다. 고정 이름이라 그림을 바꾸면 파일 이름도 바꿀 것.
  - 짧은 스토리 3줄(「콩이의 첫 번째 지도」 요약): 닫으면 `localStorage` `petspot.homeStoryDismissed`에 기록, 저장소를 못 쓰면 매번 보인다.
  - 장소 유형 바로가기 6개(카페·숙소·공원·동물병원·문화시설·여행코스) → `/search?category=…`, 검색 화면이 `category` 값을 받아 첫 검색에 쓴다(목록에 없는 값은 무시).
  - 측정(iPhone 13, 지연 150ms·1.6Mbps·CPU 4배 느리게, 캐시 없음, 배포본): LCP 3.6~3.8초 → **1.8~1.9초**, LCP 요소는 대표 그림.
  - 테스트: `HomePage.spec`(스토리 닫기 유지, 바로가기 주소), `SearchPage.spec`(category 값으로 첫 검색).
- [x] `TSK-FE-029` [P2] 화면별 캐릭터 연출 — 404(지도 거꾸로 든 콩이), 로그인·가입, 리뷰 작성·완료(나비), 장소 상세 동반 조건 나비 말풍선. **(2026-11-24 완료)**
  - 말풍선 컴포넌트 `CharacterSpeech`(그림 + 말하는 이 이름 + 내용, 민트 바탕). 한 화면에 하나만 쓴다(BRAND.md 6장).
  - 장소 상세 동반 수칙 아래 돋보기 나비 말풍선: 정보 있음 → "공식 정보도 바뀔 수 있어요. 가기 전에 한 번 더, 확인부터 해요.", 정보 없음 + 전화번호 → "가기 전에 전화로 확인부터 해요.", 전화번호도 없음 → "다녀오시면 리뷰로 알려 주세요."
  - 리뷰 작성 폼 위에 메모장 나비 + 동반 조건도 적어 달라는 안내. 등록에 성공하면 폼 대신 나비 칭찬 카드("리뷰가 등록됐어요. 고마워요!", `role="status"`) — 같은 장소에 두 번 쓸 수 없어서 폼을 숨긴다.
  - 404: 지도 든 콩이 말풍선("어라, 지도를 거꾸로 봤나 봐! 여기는 없는 길이야.") + 기존 안내·홈 버튼.
  - 로그인·가입·아이디/비밀번호 찾기·재설정(AuthLayout): 카드 위로 고개를 내민 콩이·나비 얼굴(404에서는 숨김). 제목의 이모지는 뺐다.
  - 테스트: `PlaceDetailPage.spec` 기존 두 테스트에 말풍선 문구, 칭찬 카드 확인 추가.
- [x] `TSK-FE-030` [P3] 작은 움직임 — 즐겨찾기 하트, 리뷰 완료 축하, `prefers-reduced-motion`이면 끔. **(2026-11-24 완료)**
  - `variables.css` `@theme`에 `heart-pop`(0.45초 커졌다 돌아옴), `hop`(나비 두 번 콩콩), `sparkle`(별이 떠올랐다 사라짐) 추가. 모두 한 번만 재생하고 `motion-safe:`로만 쓴다.
  - 장소 상세 즐겨찾기: 담을 때만 하트가 튄다(해제·첫 화면은 그대로). `heartPopKey`를 늘려 아이콘을 새로 그려 다시 담을 때도 재생.
  - 리뷰 칭찬 카드: 나비가 두 번 뛰고 별 3개가 차례로 떠올랐다 사라진다. 동작 줄이기 설정이면 별은 아예 그리지 않는다.
  - 확인: Playwright로 가짜 로그인 + API 가로채기, 움직임 허용 시 `heart-pop`·`hop`·`sparkle` 재생, 동작 줄이기 시 모두 `none`·별 숨김. 테스트는 기존 즐겨찾기 추가 테스트에 하트 클래스 확인 1줄.
- [x] `TSK-FE-031` [P3] 브랜드 아이콘 — 파비콘, 홈 화면 추가 아이콘, 공유 미리보기(OG) 이미지(얼굴 아이콘 사용). **(2026-11-24 완료)**
  - 파비콘: 로고의 민트 핀+발자국 `favicon.svg`, 대체용 `favicon-32.png`. 작은 크기에서 얼굴은 알아보기 어려워 핀을 썼다.
  - 홈 화면 추가 아이콘: 크림→민트 바탕 + 콩이 얼굴 — `apple-touch-icon.png`(180), `icon-192.png`, `icon-512.png`, 안드로이드 모양 자르기용 `icon-maskable-512.png`(얼굴을 안전 영역 안으로 작게). `manifest.webmanifest`(이름, 테마색 mint-500, 바탕 cream-50).
  - 공유 미리보기 `images/og-image.png`(1200x630): 로고 + "헛걸음 없는 반려동물 여행" + 콩이·나비 얼굴 배지 + "둘이 함께" 그림. og/twitter 메타 태그, 페이지 제목·설명도 브랜드 문구로 교체.
  - og:image는 절대 주소여야 해서 `VITE_SITE_URL`(.env.production `http://localtest.me`, .env.development `http://localhost:3000`)을 index.html에 붙인다. 실제 도메인으로 배포하면 이 값을 바꿀 것.
  - 아이콘은 `frontend/scripts/make-brand-icons.mjs`로 만든다(Playwright Chromium으로 그려 PNG 저장). 캐릭터 그림이나 로고를 바꾸면 다시 실행.
- [x] `TSK-FE-032` [P2] 장소 상세 사진 비율 고정 + 사진 크게 보기 팝업. **(2026-11-24 완료)**
  - 큰 사진 칸을 높이 고정(224px)에서 비율 고정으로: 휴대폰 4:3, 넓은 화면 16:9, 최대 높이 28rem. PC에서 가로로 길게 늘어나 위아래가 크게 잘리던 문제 해결.
  - 큰 사진은 자르지 않고 전체를 보여 준다(`object-contain`). 남는 칸은 제1유형 등 변경 가능한 사진이면 같은 사진을 흐리게 깔고, 변경금지(제3·4유형)는 크림색 바탕 그대로(ADR-012). 썸네일·목록 카드는 기존 `imageFitClass` 그대로.
  - 큰 사진을 누르면 `PhotoViewer`(components/common) 팝업: 원본 비율로 화면 가득, 이전/다음 버튼·번호, ←/→/Esc, 휴대폰은 옆으로 밀어 넘기기, 출처 문구 표시. 보던 사진 번호는 상세 화면과 함께 움직인다. 열려 있는 동안 뒤 화면 스크롤을 막고 닫으면 초점을 되돌린다.
  - 큰 사진 오른쪽 아래에 "🔍 1 / 5"(한 장이면 "크게 보기") 표시.
  - "사진이 안 나온다"는 부분: 무작위 사진 주소 25개는 모두 정상 응답. 원본 PNG 중 1MB 가까운 큰 파일이 있어 느린 망에서 늦게 뜨는 것으로 보인다(이미지 크기 조절은 TourAPI 원본이라 별도 과제).
- [x] `TSK-FE-033` [P3] 장소 상세 동반 조건 안내를 말풍선에서 한 줄 글로. **(2026-11-24 완료)**
  - 모든 상세 화면에 같은 문구가 큰 말풍선(나비 돋보기 그림 48px + 민트 풍선)으로 나와 자리를 많이 차지했다. 웃는 나비 얼굴 아이콘(24px, `CharacterIllust` 새 크기 `icon`) + 작은 글(`text-xs`, 눈에 띄게 민트 `mint-700` 굵게) 한 줄로 바꿨다(`data-testid="policy-tip"`). 문구 세 가지는 그대로.
- [x] `TSK-BE-036` / `TSK-FE-034` [P2] 리뷰 사진 1장 첨부. **(2026-11-24 완료)**
  - **백엔드**: `POST /api/v1/review-images`(로그인, multipart `file`, JPG·PNG 10MB 이하) → `{imageUrl, thumbnailUrl}`. `GET /api/v1/review-images/{파일명}`(누구나, 1년 캐시). `ReviewImageService`가 파일을 이미지로 읽어 다시 JPEG로 저장한다(이미지가 아닌 파일 거절, 4천만 화소 초과 거절, 사진 속 위치 정보 등 제거): 원본 긴 변 1600px 이하 `{id}.jpg` + 가운데를 잘라 만든 240px 정사각형 썸네일 `{id}_thumb.jpg`.
  - 리뷰 등록·수정의 `imageUrl`은 이 서버에 올린 사진 주소만 받는다(다른 사이트 주소 400). 수정 시 빈 문자열이면 사진 삭제. 응답에 `thumbnailUrl` 추가(이름 규칙으로 계산, DB 변경 없음).
  - 저장 위치 `app.upload-dir`(`UPLOAD_DIR`, 기본 `./uploads`) 아래 `reviews/`. Docker는 `review_uploads` 볼륨(`/app/uploads`)이라 컨테이너를 다시 만들어도 남는다. nginx `/api/` 업로드 한도 11MB(기본 1MB).
  - **화면**: 리뷰 작성 폼에 "사진 1장 추가 (선택)" → 미리보기 + "사진 빼기". 등록할 때 브라우저에서 긴 변 1600px JPEG로 줄여(회전 정보 반영) 올린 뒤 받은 주소로 리뷰 등록. 고르기만 하고 등록하지 않으면 서버에 올라가지 않는다.
  - 리뷰 목록(장소 상세)은 오른쪽에 64px 썸네일만 보이고, 누르면 사진 크게 보기 팝업(`PhotoViewer`)으로 원본. 내 리뷰 목록에도 썸네일 표시.
  - 남은 점: 리뷰를 삭제하거나 사진을 바꿔도 이전 파일은 지우지 않는다(정리 배치는 필요할 때). 클라우드 배포(`TSK-INF-006`) 때 S3 같은 저장소로 옮길지 결정.
- 백로그: 나비 평가단 배지(리뷰 수 기준, 백엔드 필요), 계절 이벤트 캐릭터.
- [x] `TSK-FE-021` [P2] 공공누리 제3유형(변경금지) 이미지 표시 방식 검토 (2026-11-19 신규, ADR-012) — **완료 (2026-11-23)**
  - **결정·구현**: 변경금지 유형(제3·4유형)은 자르지 않고 원본 비율로 표시(`object-contain`), 그 외는 기존처럼 자르기(`utils/publicData.ts`의 `imageFitClass`). 적용 화면: 장소 탐색 카드, 장소 상세 큰 사진·썸네일(사진별 유형), 홈, 즐겨찾기. 홈(`DashboardPlaceDto`)·즐겨찾기(`FavoriteResponseDto`) 응답에 `imageCopyrightType` 추가. ADR-012 보완 기록.
  - **검증 (FE-020과 함께)**: 백엔드 279 tests(2 skip), 프런트 Vitest 151/151(신규 2), type-check·build 통과.
  - **배경**: 대표 이미지 9,471곳 중 8,922곳이 제3유형(출처표시+변경금지), 549곳이 제1유형. 출처 표시는 적용했으나, 목록 카드·상세 화면이 이미지를 틀에 맞춰 잘라 보여준다(`object-cover`). 화면 표시용 자르기가 "변경"에 해당하는지 확인 필요.
  - **DoD**: 이용 조건 확인 후 필요하면 제3유형 이미지는 `object-contain`(자르지 않음)으로 표시.
- [x] `TSK-QA-003` [P1] 테스트 전용 DB 분리 (2026-11-19 신규) — **완료 (2026-11-23)**
  - **구현**: 같은 `petspot-db` 컨테이너에 테스트 전용 DB `petspot_test`를 두고, `backend/src/test/resources/config/application.yml`이 테스트 클래스패스에서만 datasource URL을 덮어쓴다(IDE 실행에도 적용, `TEST_DB_URL`로 변경 가능). 스키마는 Flyway가 만든다. 새 볼륨은 `docker/postgres/init-postgis.sql`이 DB를 만들고, 기존 볼륨에는 직접 생성(RULES.md 2.3). Testcontainers 대신 이 방식을 고른 이유: 이미 실행 중인 Docker DB를 재사용해 빠르고, 추가 의존성이 없음.
  - **검증**: 백엔드 279 tests(2 skip)가 `petspot_test`에서 통과(마이그레이션 11개 적용), 개발 DB(`petspot_db`) 9,630곳 그대로. 기존 격리 코드(바다 좌표, fixture 장소 삭제)는 다른 테스트가 남긴 데이터 대비 방어 코드로 유지하고 주석만 갱신.
  - **현황 (2026-11-20)**: Windows PostgreSQL이 제거되어 개발·테스트 DB를 Docker `petspot-db`(호스트 5433)로 통일했다. `application.yml` 연결 정보는 환경변수(`DB_URL`/`DB_PORT`/`DB_USERNAME`/`DB_PASSWORD`)로 받고, `build.gradle`이 `gradle test`/`bootRun` 실행 시 루트 `.env`를 환경변수로 넣는다(테스트에는 `MAIL_*` 제외 - 실제 메일 발송 방지). 테스트는 여전히 실데이터와 같은 DB를 쓰므로(바다 좌표·롤백으로 격리) 분리 과제는 유지.
  - **배경**: 통합 테스트가 개발 DB(`petspot_db`)를 함께 쓴다. 실제 데이터 9,630곳 적재 후 기존 통합 테스트 5개가 실제 데이터와 섞여 실패했다. 이번에는 테스트 데이터를 바다 좌표로 옮기고 fixture 장소를 테스트 트랜잭션 안에서 지우는 방식으로 격리했지만 근본 해결이 아니다.
  - **DoD**: 테스트 프로필 전용 데이터베이스(예: `petspot_test`, PostGIS 확장 포함) 또는 Testcontainers 도입.
- [x] `TSK-QA-004` [P3] 프런트엔드 테스트가 소문자 드라이브 경로(`d:\`)에서 전부 실패 (2026-11-19 신규) — vitest가 `D:`/`d:` 경로를 다른 모듈로 읽어 `Cannot read properties of undefined (reading 'config')`. 대문자 경로(`D:\workspace\pet-friendly\frontend`)에서 실행하면 정상. 실행 방법 문서화 또는 설정으로 해결. — **완료 (2026-11-23)**
  - **구현**: `npm test`가 `frontend/scripts/run-vitest.mjs`를 거쳐 실행된다. 현재 폴더를 OS가 기록한 실제 표기(`fs.realpathSync.native`, `D:\...`)로 바꾼 뒤 Vitest를 띄운다(추가 인자 전달 가능: `npm test -- src/pages/SearchPage.spec.ts`). 다른 OS에서는 동작 차이 없음.
  - **검증**: `cmd`로 소문자 경로(`d:\workspace\pet-friendly\frontend`)에서 실행 — 기존 `npx vitest run`은 재현(`reading 'config'` 오류), `npm test`는 18파일 154건 전부 통과.
  - **주의**: `npx vitest`를 직접 부르면 여전히 경로 문제가 생길 수 있으니 `npm test`를 쓴다.
- [x] `TSK-SEC-002` [P1] TourAPI 서비스키 재발급 (2026-11-19 신규) — 서비스키 형식 문제로 첫 배치 실행이 실패하면서 오류 메시지에 키 원문이 노출되었다(코드는 수정됨: 키 인코딩, 오류 메시지 마스킹). 해당 로그는 삭제했으나 작업 대화 기록에 남아 있어 data.go.kr에서 재발급 권장. — **완료 (2026-12-08)**
  - data.go.kr에서 재발급. 새 키는 64자리 16진수 형식이라 Encoding/Decoding 구분이 없다. `.env`·`application-local.yml` 교체 후 `petspot-api` 재생성, TourAPI 직접 호출(`resultCode=0000`)과 처음 여는 장소 상세(설명·상세 조회 시각 채워짐)로 확인.
- [x] `TSK-DATA-009` [P0] TourAPI `detailPetTour2` 클라이언트·DTO·정책 텍스트 파서 구현 (2026-11-19 완료, 아래 "완료 기록" 참조, ADR-009)
- [x] `TSK-DATA-010` [P0] 해석한 반려동물 정책을 `Place`에 반영하는 적재 단계 설계·구현 (`TSK-DATA-009` 후속) — **완료 (2026-11-19, 아래 "완료 기록" 참조)**
  - **범위**: 적재 파이프라인에서 장소별 `detailPetTour2` 호출 → `TourApiPetPolicyParser` → `Place` 정책 필드 반영. 원문 텍스트·출처·확인일 보존 컬럼(ADR-007 7번 메타데이터 설계) 추가 여부 결정, `Place`에 없는 항목(목줄/이동장/예방접종/마릿수/동반 구역) 저장 방식 결정(`policy_checklist` JSONB 활용 검토), 관리자 검증 값 보호 규칙(재동기화 시 덮어쓰기 금지), 숙박·음식점 유형 샘플 추가 확보로 채움률·표현 확인, 일일 트래픽 한도 내 호출 계획.
  - **DoD**: 소량(예: 5건) 실제 적재 시 정책 필드가 해석 결과대로 저장되고 크기 필터 검색에 노출됨을 통합 테스트로 확인.
- [x] `TSK-DATA-002` [P0] 한국관광공사 TourAPI(반려동물 동반여행 서비스) 클라이언트 실제 검증 및 스키마 확정 (2026-09-09 완료, 아래 "완료 기록" 참조)
  - **정정 (2026-11-19, ADR-009)**: 아래 기록 중 "`detailPetTour1`/`detailPetTour2` … 존재하지 않는 경로" 판정은 틀렸다. 서비스키 승인 전의 게이트웨이 응답을 근거로 한 오판이며, 승인된 키로는 `detailPetTour2`가 정상 응답한다(`TSK-DATA-009`).
  - **범위**: `infrastructure/publicdata/` 기존 클라이언트(`TourApiClient`/DTO/Mapper/Service/Batch)에 대한 실제 HTTP 호출 기반 검증, `baseUrl`/오퍼레이션 경로 오류 수정, 게이트웨이 오류 응답 처리 보강, 오프라인 테스트 추가. **DB 대량 적재/시드/마이그레이션은 이번 범위에서 명시적으로 제외**(→ TSK-DATA-003 이후로 이관).
  - **핵심 발견**: `application.yml` 기본 `baseUrl`이 `B551011/KorPetTourService`(오퍼레이션 무관하게 항상 `NO_OPENAPI_SERVICE_ERROR`/reasonCode 12 = 존재하지 않는 경로)로 잘못되어 있었음 → `B551011/KorPetTourService2`로 수정. 로컬 프로필 시크릿은 확인된 유효 경로(`areaBasedList2` 등)에 대해서도 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`(reasonCode 30)를 반환해, 실제 반려동물 필드 payload는 이번 작업에서 확보하지 못함(아래 백로그 `TSK-DATA-004` 참조). 기존 `TourApiClient`가 존재하지 않는 오퍼레이션(`/detailPetTour1`)을 호출하고 있던 버그도 함께 발견/수정.
- [x] `TSK-DATA-004` [P0] TourAPI 로컬 프로필 서비스키 활용신청 상태 확인 (2026-09-09 완료, 아래 "완료 기록" 참조)
  - **결론**: 활용신청 **승인완료**로 확인됨(data.go.kr 마이페이지 캡처로도 처리상태 "승인", 활용기간 2026-09-09~2028-09-09 재확인). `TSK-DATA-002` 시점에는 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`(reasonCode 30)가 발생했으나, 이후 두 차례 재확인(`areaBasedList2`, numOfRows=1 단건 호출) 모두 `resultCode 0000`으로 정상 응답(실제 장소 데이터 반환)했다. 원인은 활용신청 승인 처리 지연이었던 것으로 확정 — 코드/설정 문제가 아니었음. 실제 성공 응답 원문은 `backend/src/test/resources/tourapi/success-area-based-list2-real-2026-09-09.json`에 fixture로 저장(serviceKey 미포함). `TSK-DATA-005`(반려동물 필드 실제 검증) 착수 가능.
- [x] `TSK-DATA-005` [P2] TourAPI 반려동물 전용 필드 실제 스키마 검증 (2026-09-14 완료, 아래 "완료 기록" 참조)
  - **정정 (2026-11-19, ADR-009)**: "TourAPI에는 반려동물 정책 필드가 없다"는 결론은 4개 오퍼레이션에만 해당한다. 반려동물 전용 오퍼레이션 `detailPetTour2`를 검증하지 않았고, 실제로는 이 오퍼레이션이 체중/크기/필요 사항 등을 제공한다(`TSK-DATA-009`).
  - **결론**: `areaBasedList2`/`detailIntro2`/`detailInfo2`/`detailCommon2` 4개 오퍼레이션을 실제 승인 키로 호출한 결과, 기존 코드의 추측 필드(`acmpyTypeCd`/`claAcmpyInfo`/`relaAcmpyInfo`/`relaPosbleFclty`/`relaRqustFclty`/`etcAcmpyInfo`/`acmpyPsblCpam`)는 **전부 미존재로 확인됨**(contentTypeId=38/쇼핑, 32/숙박 두 종류 교차 검증). 체중 제한/크기/목줄/이동장/실내외/오프리쉬 필드도 전부 미존재. 반려동물 관련 필드는 `detailIntro2`의 `chkpetshopping`(contentTypeId=38 한정, 관찰된 샘플은 빈 값) 하나만 확인됨 — Place 필드 자동 매핑에 쓸 만한 정보는 사실상 없음. 상세는 아래 완료 기록 참조.


## Sprint 3 완료 기록

### 2026-08-18 완료 기록: 장소 상세 페이지 즐겨찾기 기능 연동
- **구현 범위**: `PlaceDetailPage.vue`에 로그인 사용자 기준 즐겨찾기 상태 표시, 기존 `GET /users/me/favorites`/`POST·DELETE /favorites/{placeId}` API 재사용, 추가/삭제 토글, 비로그인 시 로그인 화면(`redirect` 쿼리) 이동, 진행 중 버튼 잠금(중복 클릭 방지), 성공 시 즉시 상태 갱신, 실패 시 상태 유지 + `extractErrorMessage`/`ErrorMessage` 패턴으로 오류 표시. 새로운 백엔드 API는 만들지 않고 기존 `FavoriteController`/`FavoriteResponseDto`를 그대로 사용.
- **테스트 결과**:
  - Vitest: 전체 49/49 통과(`PlaceDetailPage.spec.ts` 즐겨찾기 관련 8개 시나리오 — 상태 조회, 추가 성공, 삭제 성공, 비로그인 처리, API 실패 처리, 연속 클릭 방지, 기존 상세 페이지 테스트 포함 — 전부 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 `./gradlew test`: 로컬 PostgreSQL 기동 후 전체 통과(`PlaceDetailIntegrationTest` 포함, 실DB 기반 검증).
  - Playwright 실브라우저 검증(임시 시드 장소 1건, 회원가입으로 생성한 임시 계정 사용, 검증 후 시드 데이터 삭제): 회원가입 → 로그인 → 장소 검색 → 장소 상세 → 즐겨찾기 추가("즐겨찾기됨" 표시 확인) → 새로고침(상태 유지 확인) → 즐겨찾기 삭제("즐겨찾기" 상태로 복귀 확인) 전 시나리오 통과.
- **발견된 기술부채**: 단건 즐겨찾기 상태 확인 전용 API 부재(`TSK-BE-030`), `favoriteStore` 미사용으로 인한 기존 스토어 부채 지속(`TSK-FE-015` 갱신).

### 2026-08-18 완료 기록: 장소 상세 페이지 리뷰 조회/작성 기능 구현
- **구현 범위**: `PlaceDetailPage.vue`에 리뷰 목록 조회 및 작성 UI 추가. 백엔드는 변경 없이 기존 `ReviewController`의 `GET /api/v1/places/{placeId}/reviews`(인증 불필요, 목록 조회), `POST /api/v1/reviews`(인증 필요, 작성)를 그대로 재사용. 프런트엔드에 `types/review.ts`(`Review`/`ReviewCreateRequest`, `ReviewResponseDto`/`ReviewCreateRequestDto`와 1:1 매핑) 신규 추가. 리뷰 없음은 기존 `EmptyState` 컴포넌트로 표시, 비로그인 사용자에게는 작성 폼 대신 로그인 안내 + 로그인 이동 버튼 표시, 로그인 사용자는 별점(1~5, 클릭형)/내용(최대 1000자) 입력 후 등록. 등록 성공 시 리뷰 목록(`fetchReviews`)과 장소 상세(`fetchPlaceDetail`)를 동시 재조회해 `rating`/`reviewCount`를 즉시 갱신. 중복 작성(409, 기존 백엔드 정책 그대로), 평점/내용 검증 실패(400), 기타 서버 오류는 모두 기존 `extractErrorMessage`/`ErrorMessage` 패턴으로 표시. 기존 장소 상세 조회·즐겨찾기 로직은 변경하지 않음.
- **테스트 결과**:
  - Vitest: 전체 56/56 통과(`PlaceDetailPage.spec.ts`에 리뷰 관련 7개 시나리오 신규 — 목록 조회, 리뷰 없음(EmptyState), 작성 성공 후 목록/평점 즉시 갱신, 평점·내용 미입력 시 클라이언트 검증, 비로그인 안내 표시, 중복 작성(409) 오류, 기타 API 실패 오류 — 및 기존 즐겨찾기/상세 조회 테스트 전부 회귀 없이 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 `./gradlew test`: 변경 없음, 로컬 PostgreSQL 기동 후 전체 통과 재확인(기존 `ReviewControllerTest`/`ReviewServiceTest`/`ReviewRepositoryTest` 포함).
  - Playwright 실브라우저 검증(DB에 임시 시드 장소 1건, 회원가입으로 생성한 임시 계정 사용, 검증 후 리뷰/즐겨찾기/장소/계정 전부 삭제): 로그인 → 장소 검색("E2E" 키워드) → 상세 진입(리뷰 0건 EmptyState 확인) → 리뷰 작성(별점 5, 내용 입력) → 등록 직후 목록·리뷰 1개 카운트 즉시 반영 확인 → 새로고침 후에도 작성한 리뷰와 카운트 유지 확인 → 즐겨찾기 추가("즐겨찾기됨" 표시) 후 새로고침해도 상태 유지 확인(기존 기능 회귀 없음) → 동일 사용자로 재작성 시도 시 중복 작성 오류 메시지("이미 이 장소에 리뷰를 작성하셨습니다.") 노출 확인. 전 시나리오 통과.
- **발견된 기술부채**: 이 저장소에는 Playwright 등 E2E 테스트 하네스가 아직 구성되어 있지 않아(`package.json`에 스크립트 없음), 이번 검증은 임시로 로컬에 Playwright를 설치하고 DB에 임시 시드 데이터를 직접 심어 수행했다(검증 후 전부 원복). 반복 가능한 E2E 검증을 위해 정식 Playwright 설정(`playwright.config.ts`, 테스트 DB/시드 스크립트, npm script)을 별도로 도입할 필요가 있다 — `TSK-QA-002`로 하단 Feature 4.4 백로그에 신규 추가.

### 2026-08-27 완료 기록: 장소 상세 페이지 사진/반려동물 동반 수칙 보강
- **구현 범위**: 백엔드 변경 없음. `PlaceDetailPage.vue`에 두 가지를 보강.
  - **사진**: 기존에는 `imageUrl`이 없을 때만 fallback 아이콘을 표시했고, `imageUrl`이 있지만 실제 로드에 실패하는 경우(깨진 링크 등)는 처리하지 않았다. `<img>`에 `@error` 핸들러를 추가해 로드 실패 시에도 동일한 fallback 아이콘 UI로 전환되도록 수정. 외부 이미지 URL을 새로 생성하거나 이미지 API를 추가하지 않았으며, 현재 API 계약(`imageUrl: string | null`)을 그대로 유지해 향후 한국관광공사 이미지 데이터가 이 필드로 연결되어도 구조 변경이 필요 없다.
  - **반려동물 동반 수칙**: 백엔드 `Place` 엔티티/`PlaceSearchResponseDto`를 먼저 확인한 결과, API로 실제 노출되는 반려동물 관련 필드는 `allowedSizes`, `maxWeightLimitKg` 둘뿐이었다(엔티티에는 `isIndoorAllowed`/`isOutdoorAllowed`/`hasOffLeashZone`도 있으나 DTO 미포함 확인, `TSK-BE-031`로 백로그 기록). "반려동물 동반 수칙" 섹션을 신설해 기존 크기 배지 UI(`allowedSizes`)를 그대로 재사용하고, 그동안 응답에는 있었지만 화면에 표시되지 않던 `maxWeightLimitKg`를 "최대 체중 N kg까지 동반 가능" 문구로 추가 표시. 둘 다 없으면 안내 문구만 표시. 새 백엔드 API나 DTO 필드는 추가하지 않았다.
  - 기존 즐겨찾기 토글, 리뷰 조회/작성, 비로그인 조회 흐름은 코드 변경 없이 그대로 유지.
- **테스트 결과**:
  - Vitest: 전체 61/61 통과(`PlaceDetailPage.spec.ts`에 사진 3개 — 정상 표시, imageUrl 없음, 로드 실패 — 및 반려동물 동반 수칙 2개 — 정보 있음, 정보 없음 — 신규 시나리오 포함, 기존 즐겨찾기/리뷰/상세 조회 테스트 전부 회귀 없이 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 변경 없어 `./gradlew test`는 별도 실행하지 않음.
  - Playwright 실브라우저 검증은 이번 작업에서는 수행하지 않음(`TSK-QA-002`에 기록된 대로 재사용 가능한 E2E 하네스가 아직 없어 매번 임시 설치/시드가 필요하므로, Vitest 컴포넌트 테스트로 사진 fallback/동반 수칙 표시 로직을 검증하는 것으로 갈음). 재사용 가능한 하네스가 마련되면 `TSK-QA-002` 완료 시 이번 흐름(검색→상세→사진/동반수칙→리뷰→즐겨찾기)도 함께 회귀 테스트로 편입 필요.
- **발견된 기술부채**: `TSK-BE-031`(실내/실외/목줄 자유구역 정책 API 미노출) 신규 기록.

### 2026-08-27 완료 기록: 즐겨찾기 목록 화면 CRUD 연동
- **구현 범위**: 백엔드 변경 없음(신규 API 없음). `FavoritesPage.vue`를 조사 결과 이전에는 `fav.id`(실제 응답 필드는 `favoriteId`) 참조 등 실제 API 응답과 어긋난 스캐폴딩 코드였음을 확인하고, 기존 `types/favorite.ts`(`FavoriteItem`, `FavoriteResponseDto`와 1:1)와 기존 `GET /api/v1/users/me/favorites`/`DELETE /api/v1/favorites/{placeId}`(`PlaceDetailPage.vue`의 즐겨찾기 토글에서 이미 사용 중이던 것과 동일 API)를 그대로 재사용해 전면 재작성.
  - 목록 조회: 로딩/빈 목록(`EmptyState`)/API 오류(`ErrorMessage`, `extractErrorMessage`) 상태 처리, 카드에 장소명/주소/이미지(`imageUrl` 없음 또는 로드 실패 시 fallback 아이콘)/카테고리명/평점·리뷰 수 표시(모두 기존 API 응답 필드).
  - 상세 이동: 카드 클릭 시 `router.push({ name: 'PlaceDetail', params: { id: fav.placeId } })`로 기존 `/place/:id` 라우트 재사용.
  - 삭제: 기존 `DELETE /favorites/{placeId}` 재사용, 카드 클릭 이벤트와 분리(`@click.stop`), `removingPlaceId` 상태로 중복 클릭 방지(진행 중 버튼 비활성화), 성공 시 목록에서 즉시 제거(재조회 없이 클라이언트에서 filter), 실패 시 목록 유지 + 별도 `ErrorMessage`로 오류 표시.
  - 비로그인: `/favorites` 라우트에는 이미 `meta.requiresAuth`가 설정되어 라우터 가드가 우선 차단하지만, 컴포넌트가 라우터 없이 단독으로 마운트되는 경우(테스트 등)에도 안전하도록 `onMounted`에서 `authStore.isAuthenticated`를 확인해 API 호출 없이 로그인 화면(`redirect=/favorites`)으로 이동하는 방어 로직을 추가.
  - `favoriteStore`는 여전히 미사용 — Feature 3.1/`TSK-FE-015`에 이미 기록된 기존 패턴(페이지가 `apiClient`를 직접 호출)을 유지, 이번 작업에서 전역 상태 구조로 무리하게 확장하지 않음.
- **테스트 결과**:
  - Vitest: 전체 70/70 통과(`FavoritesPage.spec.ts` 신규 9개 — 비로그인 리다이렉트, 목록 조회, 로딩, 빈 목록, API 오류, 상세 이동, 삭제 성공, 삭제 실패, 중복 삭제 요청 방지 — 및 기존 테스트 전부 회귀 없이 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 변경 없어 `./gradlew test`는 별도 실행하지 않음.
  - Playwright 실브라우저 검증: 이번 환경에는 로컬 PostgreSQL/백엔드 구동 수단이 없어(`TSK-QA-002`에 기록된 대로 재사용 가능한 E2E 하네스도 부재) 수행하지 못함. Vitest 컴포넌트 테스트로 목록 조회/상세 이동/삭제 흐름을 대체 검증.
- **발견된 기술부채**: 기존 `FavoritesPage.vue`가 실제 API 응답 필드(`favoriteId`)와 다른 `fav.id`를 참조하던 버그를 이번 재작성 과정에서 발견 및 수정(별도 Task로 분리할 실익이 없어 이번 구현에 포함해 수정함, 범위 확장 아님 — 화면이 사실상 비어 있던 필드 표시 버그).

### 2026-08-27 완료 기록: 반려동물 관리 화면 CRUD 연동
- **구현 범위**: 백엔드 변경 없음(`PetController`/`PetService`/`PetRepository`/DTO 조사 결과 등록·목록·수정·삭제·대표 지정 API가 이미 모두 구현되어 있음을 확인, 신규 API 없이 그대로 재사용). `PetPage.vue`를 실제 API 계약 기준으로 전면 재작성.
  - **타입 불일치 수정**: 기존 `types/user.ts`의 `Pet` 인터페이스가 실제 `PetResponseDto`에 없는 `species`/`userId`/`ageYears`/`isVaccinated` 필드를 포함하고, 실제로 존재하는 `gender`/`birthDate`/`neutered`는 누락되어 있던 것을 확인. 이 타입을 사용하는 곳은 `PetPage.vue`(재작성 대상)와 `SearchPage.vue`(`name`/`sizeCategory`/`representative`만 사용, 영향 없음)뿐임을 먼저 확인한 뒤, `Place`/`PetPolicy`(`TSK-FE-014`) 때와 달리 이번에는 실사용처가 한정적이고 명확한 버그였으므로 별도 병행 타입을 만드는 대신 `Pet` 인터페이스 자체를 실제 응답과 일치하도록 직접 수정(최소 수정 원칙). `PetCreateRequest`/`PetUpdateRequest` 타입 신규 추가(`PetCreateRequestDto`/`PetUpdateRequestDto`와 1:1).
  - **목록 조회**: `GET /pets` 재사용, 로딩/빈 목록(`EmptyState`)/API 오류(`ErrorMessage`) 처리, 카드에 이름/품종/성별/생년월일/체중/중성화 여부/크기 카테고리/대표 여부 배지 표시.
  - **등록/수정**: 기존 `BaseModal`/`BaseInput`/`BaseButton` 공용 컴포넌트를 재사용한 단일 폼으로 등록(`POST /pets`)과 수정(`PUT /pets/{petId}`)을 함께 처리. 이름/품종/체중/성별 미입력 또는 체중 0 이하 시 클라이언트 검증 메시지 표시 후 API 미호출(서버 필수 검증과 동일한 범위), 서버 400 등 실패 시 `extractErrorMessage`/`ErrorMessage`로 표시, 요청 중 버튼 잠금. `sizeCategory`는 입력값이 아니라 응답으로만 받아 표시 — 프론트에 체중 구간 판정 로직을 두지 않음(백엔드 `PetSizeCategory.fromWeight` 결과 그대로 신뢰).
  - **삭제**: `BaseModal` 기반 확인 다이얼로그(장소/펫 이름 표시) 도입 후 확인 시에만 `DELETE /pets/{petId}` 호출, 요청 중 버튼 잠금, 성공 시 목록 재조회(백엔드가 삭제된 펫이 대표였을 경우 자동으로 다른 펫을 대표로 재지정하는 정책을 그대로 반영하기 위해 재조회 방식 사용).
  - **대표 반려동물 지정**: 기존 `PATCH /pets/{petId}/representative` 재사용, 이미 대표인 펫은 버튼 미노출, 변경 중 요청 잠금, 성공 시 목록 재조회로 최신 대표 상태 반영, 실패 시 별도 `ErrorMessage` 표시.
  - **기존 구조 보호**: `SearchPage.vue`의 대표 반려동물 기반 크기 필터 기본값 로직(`GET /pets` 자체 호출, `Pet` 타입의 `name`/`sizeCategory`/`representative` 사용)은 이번 타입 수정 후에도 그대로 동작함을 코드 검토로 확인, 변경하지 않음. `usePetStore`는 기존과 마찬가지로 미사용 상태 유지(`TSK-FE-015` 기존 기술부채 그대로, 이번 작업에서 무리하게 전역 상태로 확장하지 않음).
- **테스트 결과**:
  - Vitest: 전체 81/81 통과(`PetPage.spec.ts` 신규 11개 — 비로그인 리다이렉트, 목록 조회, 빈 목록, API 오류, 등록 검증 실패, 등록 성공, 수정 성공, 삭제 성공, 대표 변경 성공, 대표 변경 실패, 중복 삭제 요청 방지 — 및 기존 테스트 전부 회귀 없이 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 변경 없어 `./gradlew test`는 별도 실행하지 않음.
  - Playwright 실브라우저 검증: 이번 환경에는 로컬 PostgreSQL/백엔드 구동 수단이 없어(`TSK-QA-002`) 수행하지 못함. Vitest 컴포넌트 테스트로 등록/수정/삭제/대표 지정 흐름을 대체 검증.
- **발견된 기술부채**: 없음(기존 `TSK-FE-015`, `TSK-QA-002`에 계속 해당). `types/user.ts`의 `Pet` 타입 불일치는 이번 작업에서 직접 수정 완료.

### 2026-08-27 완료 기록: 마이페이지 통합 화면 연동
- **구현 범위**: 백엔드 변경 없음(`UserController`/`MyPageQueryService`/`UserProfileService` 조사 결과 필요한 API가 이미 모두 존재함을 확인, 신규 API 없이 그대로 재사용). 문서상 Sprint 2에 "미완료"로 남아 있던 `TSK-BE-020`(마이페이지 요약 API)/`TSK-BE-021`(대시보드 API)이 실제로는 이미 구현·연동되어 있었음을 이번 조사에서 확인하고 문서를 실제 상태로 갱신(코드 변경 아님).
  - **타입 신규 추가**: `types/user.ts`에 `MyPageSummary`/`MyPageRepresentativePet`(`MyPageResponseDto`/`RepresentativePetDto`와 1:1), `UserProfileUpdateRequest`/`UserProfileResponse`(`UserProfileUpdateRequestDto`/`UserProfileResponseDto`와 1:1) 신규 추가. 기존 `Pet` 타입과 필드가 겹치지만 실제로는 다른 응답 구조(대표 반려동물 요약은 필드가 더 적음)라 별도 타입으로 분리, 실제 응답에 없는 필드는 추가하지 않음.
  - **MyPage.vue**: `GET /users/me` 재사용, 로딩/오류(`ErrorMessage`)/데이터 표시 상태 처리(빈 목록 개념은 없음 — 사용자 본인 정보이므로 항상 존재), 이메일/닉네임/프로필 이미지(있을 때만 `<img>`, 없으면 이니셜) 표시. 대표 반려동물은 `representativePet`이 있으면 이름/품종/체중/크기(기존 `sizeLabel` 배지 패턴 재사용)를, 없으면 `EmptyState`로 안내. 즐겨찾기/반려동물 통계 버튼 및 하단 메뉴 카드 클릭 시 각각 기존 `/favorites`(`Favorites`)/`/pets`(`Pets`) 라우트로 이동 — 화면을 중복 구현하지 않음. 비로그인 시 API 호출 없이 로그인 화면(`redirect=/mypage`)으로 이동.
  - **회원 정보 수정**: 기존 `BaseModal`/`BaseInput` 재사용, 닉네임(2자 이상, 서버 검증과 동일 범위 클라이언트 검증) + 프로필 이미지 URL(선택) 입력 후 `PUT /users/me` 호출. 성공 시 `authStore.setUser()`로 상단 헤더 닉네임도 즉시 동기화, 요청 중 버튼 잠금, 실패 시 `ErrorMessage` 표시.
  - **대표 반려동물 최신 상태 반영 확인**: `MyPage.vue`가 캐시나 store 없이 마운트 시점마다 `GET /users/me`를 새로 호출하는 구조이므로, `PetPage`에서 대표 반려동물을 변경한 뒤 `/mypage`로 이동하면 별도 동기화 로직 없이도 항상 최신 값이 반영됨을 코드 구조로 확인(수동 캐시 무효화 불필요).
  - **MyReviewsPage.vue 신규 추가(`/mypage/reviews`)**: "리뷰" 메뉴가 이동할 기존 화면이 없었으나, 백엔드에 `GET /api/v1/users/me/reviews`(`ReviewController`, 기존 API)가 이미 구현되어 있음을 확인. 최소 범위(목록 조회, 로딩/빈 목록/오류 상태, 카드 클릭 시 `/place/:id` 이동)의 읽기 전용 화면만 신규 구현 — 수정/삭제 UI는 이번 범위에 포함하지 않음(요청 범위 밖).
- **테스트 결과**:
  - Vitest: 전체 94/94 통과(`MyPage.spec.ts` 신규 8개 — 비로그인 리다이렉트, 정보/대표펫 표시, 대표펫 없음, API 오류, 즐겨찾기/리뷰/반려동물 메뉴 이동, 정보 수정 성공 — 및 `MyReviewsPage.spec.ts` 신규 5개 — 비로그인 리다이렉트, 목록 조회, 빈 목록, API 오류, 상세 이동 — 포함, 기존 테스트 전부 회귀 없이 포함).
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 변경 없어 `./gradlew test`는 별도 실행하지 않음.
  - Playwright 실브라우저 검증: 이번 환경에는 로컬 PostgreSQL/백엔드 구동 수단이 없어(`TSK-QA-002`) 수행하지 못함. Vitest 컴포넌트 테스트로 정보 표시/메뉴 이동/정보 수정 흐름을 대체 검증.
- **발견된 기술부채**: `TSK-FE-016`(`types/user.ts`의 `User` 타입이 실제 로그인 응답과 불일치) 신규 기록. `TSK-BE-020`/`TSK-BE-021`은 이미 구현되어 있었음을 확인해 문서만 갱신(코드 변경 아님).

### 2026-08-27 완료 기록: Kakao Map SDK 로딩/렌더링 기반 (0단계)
- **구현 범위**: 백엔드 변경 없음. `SearchPage.vue`는 이번 작업에서 전혀 건드리지 않음(요청대로). 장소 API 연동/마커 표시/검색 결과 연동은 이번 범위에서 명시적으로 제외 — 직전에 한 차례 구현했던 마커 연동(`4a4b00c`)은 이번 요청에 따라 되돌리고 SDK 로딩/렌더링만 남겼다(`TSK-FE-017`로 재기록, git 히스토리에 참고 구현 존재).
  - **Kakao SDK 연동 구조**: `src/utils/kakaoMap.ts`(`loadKakaoMaps()`). `VITE_KAKAO_MAP_APP_KEY` 환경변수로 키를 관리하며 소스에 키를 하드코딩하지 않음. `frontend/.env.development`/`.env.production`에는 빈 값 플레이스홀더만 커밋, 실제 키는 `frontend/.env.local`(`.gitignore`의 `frontend/*.local` 패턴으로 이미 추적 제외, Vite가 자동 로드해 커밋된 값을 덮어씀)에 개발자가 개별 설정. 스크립트 태그를 동적으로 삽입해 SDK를 로드하고, 키 미설정/스크립트 로드 실패/이미 로드됨(중복 삽입 방지) 세 경로를 모두 reject/resolve로 구분.
  - **Kakao 콘솔 Web 플랫폼 도메인(`http://localtest.me:3000`) 대응**: `frontend/vite.config.ts`의 dev 서버가 기본 설정(`host` 미지정)에서는 이 환경 기준 IPv6 루프백(`::1`)에만 바인딩되어 `127.0.0.1` 기반 호스트명(→ `localtest.me`)이 연결 거부되는 것을 확인, `server.host: '127.0.0.1'`을 명시해 해결. Vite 5의 Host 헤더 검증(`allowedHosts`)에 `localtest.me`를 추가해 해당 도메인으로 dev 서버 접근이 차단되지 않도록 구성. 로컬에서 `curl http://localtest.me:3000/map` → 200 확인.
  - **`/map` 라우트 및 `MapPage.vue`**: 라우터에 `/map`(`Map`) 신규 등록, 로그인 불필요. `MainLayout.vue` 상단 네비게이션에 "지도" 링크 추가.
  - **현재 위치/기본 위치**: 마운트 시 `navigator.geolocation.getCurrentPosition`으로 현재 위치를 요청(브라우저 미지원/권한 거부 시 에러를 던지지 않고 안내 메시지만 표시). 좌표를 얻으면 그 위치를, 실패하면 기본 중심(서울시청, 37.5665/126.9780)을 `kakao.maps.Map`의 초기 `center`로 사용해 지도를 렌더링.
  - **오류 처리**: `loadKakaoMaps()` reject 시(키 미설정/스크립트 로드 실패) `ErrorMessage`로 표시하고 지도 컨테이너 자체를 렌더링하지 않음.
  - **언마운트 정리**: SDK 로드/위치 요청이 끝나기 전에 컴포넌트가 언마운트되어도 이후 콜백이 상태를 갱신하지 않도록 `isUnmounted` 가드를 두고, `onUnmounted`에서 보유 중이던 `mapInstance`/`kakaoSdk` 참조를 정리(Kakao Maps는 별도 destroy API를 제공하지 않아 참조 해제가 정리의 전부).
  - **기존 기능 영향 없음**: `SearchPage.vue`/`PlaceDetailPage.vue`/`FavoritesPage.vue`/`PetPage.vue`/`MyPage.vue` 코드 변경 없음.
- **테스트 결과**:
  - Vitest: 전체 105/105 통과(`kakaoMap.spec.ts` 4개 — API 키 미설정/로드 성공/로드 실패/중복 로드 방지 — 및 `MapPage.spec.ts` 7개 — 로딩 상태→SDK 로드, 지도 초기화, SDK 로드 실패, 현재 위치 반영, 위치 거부 시 기본 좌표, 위치 미지원 시 기본 좌표, 로드 중 언마운트 안전성 — 포함, 기존 테스트 전부 회귀 없이 포함). Kakao SDK는 `vi.mock('@/utils/kakaoMap')`으로 완전히 모킹.
  - `vue-tsc --noEmit`(type-check) 및 `npm run build` 통과.
  - 백엔드 변경 없어 `./gradlew test`는 별도 실행하지 않음.
  - **실브라우저 검증(부분)**: 로컬 dev 서버를 `http://localtest.me:3000/map`으로 기동해 200 응답(정상 라우팅) 확인. 다만 이 환경에는 실제 Kakao 개발 키가 없어(`.env.local` 미설정) 지도가 실제로 렌더링되는 시각적 확인까지는 수행하지 못했다 — 키 미설정 시의 오류 메시지 경로(요구사항 중 하나)는 이 상태에서 그대로 재현/확인됨. 실제 키를 발급받아 `frontend/.env.local`에 설정한 뒤 브라우저에서 지도 렌더링 자체를 육안으로 확인하는 절차가 필요.
- **발견된 기술부채**: 없음(신규 발견 없음). `TSK-FE-017`을 "지도 뷰포트 재검색"에서 "지도에 장소 마커 연동"(마커 표시 자체 + 뷰포트 재검색)으로 범위를 넓혀 재기록.
