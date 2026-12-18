/**
 * 웹 방문 통계 Umami (TSK-FE-050, ADR-021).
 *
 * - 운영 빌드에서, 통계용 도메인(`VITE_UMAMI_DOMAIN`, 기본 petspot.kr)으로 연 화면에서만 스크립트를 넣는다.
 *   로컬·E2E·로컬 Docker(localtest.me)에서는 아무것도 하지 않는다.
 * - 화면 이동은 Umami 스크립트가 스스로 센다(history). 주소의 `?` 뒤(검색어 등)는 보내지 않는다.
 * - 앱 WebView 지도(`/embed/`)는 세지 않는다.
 * - 행동 이벤트는 이름과 장소 id 정도만 보낸다. 회원 정보·글 내용·검색어는 보내지 않는다.
 * - 스크립트가 막히거나(광고 차단기) 실패해도 화면에는 영향이 없다.
 */

export type AnalyticsEvent =
  | 'search'
  | 'place-view'
  | 'review-submit'
  | 'report-submit'
  | 'favorite-add'
  | 'share'
  | 'directions'
  | 'place-confirm';

type EventData = Record<string, string | number | boolean>;

interface UmamiTracker {
  track: (name: string, data?: EventData) => void;
}

declare global {
  interface Window {
    umami?: UmamiTracker;
    petspotUmamiBeforeSend?: (type: string, payload: { url?: string }) => unknown;
  }
}

const SCRIPT_PATH = '/stats/p.js';
const EMBED_PREFIX = '/embed/';

export interface AnalyticsConfig {
  prod: boolean;
  websiteId?: string;
  domain?: string;
}

const envConfig = (): AnalyticsConfig => ({
  prod: import.meta.env.PROD,
  websiteId: import.meta.env.VITE_UMAMI_WEBSITE_ID as string | undefined,
  domain: (import.meta.env.VITE_UMAMI_DOMAIN as string | undefined) || 'petspot.kr',
});

const isEmbedUrl = (url?: string): boolean => {
  if (!url) return false;
  try {
    return new URL(url, window.location.origin).pathname.startsWith(EMBED_PREFIX);
  } catch {
    return false;
  }
};

/** 조건에 맞으면 Umami 스크립트를 한 번 넣는다. 넣었으면 true */
export function initAnalytics(config: AnalyticsConfig = envConfig()): boolean {
  const { prod, websiteId, domain } = config;
  if (!prod || !websiteId || !domain) return false;
  if (window.location.hostname !== domain) return false;
  if (window.location.pathname.startsWith(EMBED_PREFIX)) return false;
  if (document.querySelector(`script[src="${SCRIPT_PATH}"]`)) return false;

  // 처음에 일반 화면으로 열었다가 /embed/로 옮겨 가는 경우도 세지 않는다
  window.petspotUmamiBeforeSend = (_type, payload) => (isEmbedUrl(payload?.url) ? null : payload);

  const script = document.createElement('script');
  script.defer = true;
  script.src = SCRIPT_PATH;
  script.dataset.websiteId = websiteId;
  script.dataset.domains = domain;
  script.dataset.excludeSearch = 'true';
  script.dataset.excludeHash = 'true';
  script.dataset.beforeSend = 'petspotUmamiBeforeSend';
  document.head.appendChild(script);
  return true;
}

/** 행동 이벤트. 스크립트가 없거나 실패해도 조용히 넘어간다 */
export function trackEvent(name: AnalyticsEvent, data?: EventData): void {
  try {
    window.umami?.track(name, data);
  } catch {
    // 통계 실패는 화면에 영향을 주지 않는다
  }
}
