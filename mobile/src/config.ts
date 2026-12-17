/**
 * 앱 설정 (TSK-APP-001). EXPO_PUBLIC_ 값은 번들을 만들 때 코드에 박힌다(비밀 값을 넣지 않는다).
 * 개발: .env.development (Tailscale 개발 서버), 배포 빌드: .env.production (운영). 없으면 운영 주소.
 */
export const API_BASE_URL = (process.env.EXPO_PUBLIC_API_BASE_URL ?? 'https://petspot.duckdns.org/api/v1').replace(/\/+$/, '');

/** 웹 주소 (API 주소에서 /api/v1을 뗀 것). 아이디·비밀번호 찾기 등 앱에 없는 화면을 브라우저로 연다 (TSK-APP-002) */
export const WEB_BASE_URL = API_BASE_URL.replace(/\/api\/v\d+$/, '');

/**
 * 지도 탭이 WebView로 여는 웹 지도 (TSK-APP-005). 카카오 지도는 콘솔에 등록된 운영 도메인에서만 뜨므로
 * 개발 중에도 운영 주소를 쓴다 (이 페이지는 API를 부르지 않아 개발 데이터와 섞이지 않는다).
 */
export const MAP_PAGE_URL = (process.env.EXPO_PUBLIC_MAP_PAGE_URL ?? 'https://petspot.duckdns.org/embed/map').replace(/\/+$/, '');

/**
 * 앱 버전 표시 (TSK-INF-008). 버전은 app.json `version`(사람이 올림), 빌드 번호는 EAS가 빌드마다 올리는
 * 안드로이드 versionCode. Expo Go에서는 Expo Go의 빌드 번호가 나오므로 "개발"로 보인다.
 */
export function appVersionLabel(version: string | null | undefined, build: string | null | undefined, inExpoGo: boolean): string {
  const v = version ?? '?';
  if (inExpoGo) return `버전 ${v} (개발)`;
  return build ? `버전 ${v} (${build})` : `버전 ${v}`;
}
