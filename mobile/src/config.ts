/**
 * 앱 설정 (TSK-APP-001). EXPO_PUBLIC_ 값은 번들을 만들 때 코드에 박힌다(비밀 값을 넣지 않는다).
 * 개발: .env.development (Tailscale 개발 서버), 배포 빌드: .env.production (운영). 없으면 운영 주소.
 */
export const API_BASE_URL = (process.env.EXPO_PUBLIC_API_BASE_URL ?? 'https://petspot.duckdns.org/api/v1').replace(/\/+$/, '');

/** 웹 주소 (API 주소에서 /api/v1을 뗀 것). 아이디·비밀번호 찾기 등 앱에 없는 화면을 브라우저로 연다 (TSK-APP-002) */
export const WEB_BASE_URL = API_BASE_URL.replace(/\/api\/v\d+$/, '');
