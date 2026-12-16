/**
 * 앱 설정 (TSK-APP-001). EXPO_PUBLIC_ 값은 번들을 만들 때 코드에 박힌다(비밀 값을 넣지 않는다).
 * 개발: .env.development (Tailscale 개발 서버), 배포 빌드: .env.production (운영). 없으면 운영 주소.
 */
export const API_BASE_URL = (process.env.EXPO_PUBLIC_API_BASE_URL ?? 'https://petspot.duckdns.org/api/v1').replace(/\/+$/, '');
