# PetSpot 모바일 앱 (Expo)

v2.0.0 계획([ROADMAP](../docs/6-project/ROADMAP.md), [ADR-019](../docs/2-architecture/DECISIONS.md))의 안드로이드 앱. Expo SDK 58, Expo Router, TypeScript. 백엔드 REST API를 그대로 쓴다.

## 실행 (OCI 서버 code-server + 휴대폰 Expo Go)

```bash
cd mobile
npm install
npm run start:tailscale   # Expo 개발 서버 8081, 주소를 Tailscale 이름으로 알림
```

휴대폰(같은 Tailscale에 연결)에서 **Expo Go** → "Enter URL manually" → `exp://main-arm-01.tailac7a37.ts.net:8081`.
코드를 저장하면 휴대폰 화면이 바로 바뀐다. 처음 번들은 서버에서 30초쯤 걸린다.

- 새 화면 폴더(예: `src/app/place/[id]/`)를 만든 뒤 휴대폰에 "Unable to resolve module"이 뜨면 Metro가 새 폴더를 못 본 것이다 — 개발 서버를 껐다 켠다.
- 연결이 안 되면 터널: `npx expo login` 후 `npx expo start --go --tunnel` (Expo 계정 필요).
- 집 PC 등 같은 네트워크에서는 `npm start`.

## API 주소

| 언제 | 파일 | 주소 |
|---|---|---|
| `expo start` (개발) | `.env.development` | 개발 서버 `https://main-arm-01.tailac7a37.ts.net:8443/api/v1` (개발 DB) |
| 배포 빌드 (EAS, `expo export`) | `.env.production` | 운영 `https://petspot.duckdns.org/api/v1` |

`EXPO_PUBLIC_` 값은 번들에 그대로 박히므로 비밀 값을 넣지 않는다. 내 기기만 다른 주소로 시험하려면 `.env.development.local`(git 제외).

## 로그인 (TSK-APP-002)

- 토큰은 `expo-secure-store`(Android Keystore)에 둔다: `src/auth/session.ts`. 화면은 `useSession()`으로 구독한다.
- `api` 호출은 토큰을 자동으로 붙이고, 401이면 `POST /auth/refresh`로 한 번 새로 받아 다시 보낸다(`src/auth/authService.ts` `refreshSession`, 동시 갱신은 하나로 묶음). 갱신이 거절되면 로그아웃, 네트워크 오류면 로그인 유지.
- 로그인·갱신·로그아웃 요청 자체는 `anonymous: true`(토큰을 붙이지 않고 갱신하지 않음).
- 임시 비밀번호 로그인이면 루트 레이아웃(`src/app/_layout.tsx`)이 `/change-password`만 열어 둔다.
- 아이디·비밀번호 찾기는 웹(`WEB_BASE_URL`, API 주소에서 `/api/v1`을 뗀 것)을 기기 브라우저로 연다.

## 장소 목록 (TSK-APP-003)

- 검색은 `src/places/usePlaceSearch.ts`(조건이 바뀌면 처음부터, 끝에 닿으면 다음 쪽). 표시 규칙(평점·24시·크기 배지·사진 순서)은 `src/places/format.ts` — 웹 `frontend/src/utils`와 같게 둔다.
- 내 위치는 `src/places/location.ts`: 권한 거절·위치 못 받음이면 서울 시청 좌표로 찾고 화면에 이유를 안내한다.
- 리뷰 사진은 서버가 상대 주소(`/api/v1/review-images/…`)로 주므로 `WEB_BASE_URL`을 붙인다.

## 지도 탭 (TSK-APP-005)

- 운영 웹 `/embed/map`(카카오 지도)을 WebView로 연다. 카카오 지도는 콘솔에 등록된 운영 도메인에서만 뜨므로 개발 중에도 운영 주소다(`MAP_PAGE_URL`, `EXPO_PUBLIC_MAP_PAGE_URL`로 바꿀 수 있음). 지도 페이지는 API를 부르지 않고, 장소는 앱이 찾아 보낸다(개발 중이면 개발 DB 장소).
- 메시지 규칙은 `src/map/embedBridge.ts` — 웹 `frontend/src/utils/embedBridge.ts`와 함께 바꾼다.
- `react-native-webview`는 `src/map/MapWebView.ts`를 거쳐 쓴다 (라이브러리 타입 문제).

## 리뷰 (TSK-APP-006)

- 사진은 `src/reviews/reviewImage.ts`에서 고르고(`expo-image-picker`, 안드로이드 사진 선택기는 권한을 묻지 않음) 긴 변 1600px JPEG로 줄여(`expo-image-manipulator`) 올린다. 한도는 웹 `frontend/src/utils/reviewImage.ts`와 같게 둔다. 파일은 `expo-file-system`의 `File`로 `FormData`에 붙인다 — Expo의 `fetch`는 RN식 `{ uri, name, type }` 첨부를 보내지 못한다(Jest에서는 드러나지 않음).
- 리뷰를 쓰거나 고치거나 지우면 `notifyReviewsChanged()`(`src/reviews/reviewEvents.ts`)를 부른다. 상세·내 리뷰가 이 신호로 다시 받는다.

## 마이 (TSK-APP-007)

- 데이터를 바꾸는 화면은 `src/data/changeSignal.ts`의 신호(`reviewsChanged`·`petsChanged`·`favoritesChanged`·`reportsChanged`)를 `notify()`한다. 그 데이터를 보여 주는 화면은 `useVersion()`을 의존값에 넣어 다시 받는다 (`src/data/useApiData.ts`).
- 제보 규칙은 `src/my/reportRules.ts` — 웹 `frontend/src/utils/report.ts`와 함께 바꾼다.

## 산책 예보 (TSK-APP-008)

- 문구 규칙은 `src/walk/forecast.ts` — 웹 `frontend/src/utils/walkForecast.ts`·`walkIndex.ts`와 함께 바꾼다.
- 개발 서버는 공공데이터 키가 시험용이라 `/walk-forecast`가 503이다: 홈 카드는 숨고 산책 화면은 "불러올 수 없어요"가 보인다(실패 경로). 실제 예보는 운영 서버에서 본다.

## 아이콘·캐릭터 (TSK-DES-003)

- 캐릭터 그림은 `assets/characters`(웹 `frontend/src/assets/characters`에서 복사) — 화면에서는 `src/components/Character.tsx`의 `Character`·`StateMessage`로 쓴다.
- 앱 아이콘·안드로이드 적응형 아이콘·스플래시·파비콘·헤더 로고는 `node scripts/make-app-assets.mjs`로 다시 만든다(웹 `frontend`의 Playwright Chromium 사용).
- 런처 아이콘·스플래시는 Expo Go에서는 Expo 것이 보인다. 설치 파일(EAS Build)에서 확인.

## 설치 파일 (EAS Build, TSK-INF-008)

EAS 프로젝트 `@juwooseong/petspot`, 안드로이드 패키지 `com.petspot.app`. 빌드는 Expo 클라우드(x86)에서 한다 — 이 서버(ARM)에서는 Hermes 컴파일러가 돌지 않아 로컬 빌드를 하지 않는다.

```bash
npm run build:apk        # preview: APK, 내부 배포 → 빌드 페이지의 QR·링크로 휴대폰에 설치
npm run build:aab        # production: AAB (Play 스토어용)
npm run submit:internal  # 마지막 AAB를 Play 내부 테스트 트랙에 올림 (Play 개발자 계정·서비스 계정 키 필요)
```

- 두 빌드 모두 운영 API(`eas.json`의 `env`).
- **버전 규칙**: 앱 버전은 `app.json`의 `version`(사람이 올림 — 화면·기능이 바뀌면 minor, 고침만이면 patch). 빌드 번호(안드로이드 versionCode)는 EAS 서버가 빌드마다 1씩 올린다(`appVersionSource: remote`) — `app.json`에 적지 않는다. 마이 탭 맨 아래에 "버전 1.0.0 (빌드 번호)".
- 서명 키는 EAS가 만들어 보관한다(`npx eas-cli@latest credentials`). Play에 올린 뒤에는 이 키를 바꾸지 않는다.
- 앱이 묻는 권한은 위치뿐 — 마이크·카메라·저장소 권한은 `app.json` `blockedPermissions`로 뺐다(사진은 시스템 사진 선택기).
- **로그인**: `npx eas-cli@latest login`은 브라우저 로그인 뒤 `http://localhost:<포트>/auth/callback?...`로 돌아오는데, 휴대폰·PC 브라우저에서는 서버의 localhost에 닿지 않는다. 오류 화면의 주소를 글자로 복사해 서버에서 `curl '<주소>'`로 열면 끝난다(로그인 명령이 기다리는 동안만). 또는 expo.dev 액세스 토큰을 `EXPO_TOKEN`으로.

## 검사

```bash
npm run typecheck   # tsc
npm run lint        # expo lint
npm test            # Jest (jest-expo), 테스트는 __tests__/*-test.ts(x)
```

## 규칙

- 패키지는 `npx expo install <패키지>`로 넣는다 (SDK와 맞는 버전).
- 개발은 Expo Go로 하므로 **Expo Go에 들어 있는 모듈만** 쓴다 (ADR-019). 맞춤 네이티브 모듈이 필요하면 먼저 정한다.
- 화면은 `src/app/`(Expo Router), 나머지 코드는 `src/` 아래. 색은 `src/theme/colors.ts`(웹과 같은 값).
- Expo API는 SDK마다 바뀐다: 코드를 쓰기 전에 그 SDK 문서를 확인한다 (`AGENTS.md`).
