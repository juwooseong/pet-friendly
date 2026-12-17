/**
 * 지도 WebView와 웹 `/embed/map` 사이 메시지 (TSK-APP-005, ADR-019).
 * 웹 쪽 같은 정의: frontend/src/utils/embedBridge.ts — 바꿀 때는 함께 바꾼다.
 *
 * 앱 → 페이지: injectJavaScript로 `window.petspotMap.receive(JSON 문자열)` (안드로이드 postMessage는
 * document와 window에 두 번 닿을 수 있어 이 길로 한 번만 보낸다).
 * 페이지 → 앱: WebView onMessage (JSON 문자열).
 */
export const EMBED_SOURCE = 'petspot-map';
export const EMBED_VERSION = 1;

export interface LatLng {
  latitude: number;
  longitude: number;
}

export interface EmbedPlace extends LatLng {
  id: string;
  name: string;
  category: string;
}

export type EmbedCommand =
  | { type: 'setPlaces'; places: EmbedPlace[]; selectedId: string | null }
  | { type: 'moveTo'; center: LatLng; level: number | null }
  | { type: 'setMyLocation'; location: LatLng | null }
  | { type: 'select'; id: string | null };

export interface Region {
  center: LatLng;
  radiusKm: number;
  level: number;
}

export type EmbedEvent =
  | ({ type: 'ready' } & Region)
  | ({ type: 'regionChange' } & Region)
  | { type: 'markerPress'; id: string }
  | { type: 'mapPress' }
  | { type: 'error'; message: string };

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

function readRegion(data: Record<string, unknown>): Region | null {
  const center = data.center;
  if (!isRecord(center)) return null;
  const { latitude, longitude } = center;
  const { radiusKm, level } = data;
  if (
    typeof latitude !== 'number' ||
    typeof longitude !== 'number' ||
    typeof radiusKm !== 'number' ||
    typeof level !== 'number' ||
    ![latitude, longitude, radiusKm, level].every(Number.isFinite) ||
    Math.abs(latitude) > 90 ||
    Math.abs(longitude) > 180 ||
    radiusKm <= 0
  ) {
    return null;
  }
  return { center: { latitude, longitude }, radiusKm, level };
}

/** 페이지가 보낸 알림 읽기. 모양이 틀리면 null */
export function parseEvent(raw: string): EmbedEvent | null {
  let data: unknown;
  try {
    data = JSON.parse(raw);
  } catch {
    return null;
  }
  if (!isRecord(data) || data.source !== EMBED_SOURCE || data.v !== EMBED_VERSION) return null;
  switch (data.type) {
    case 'ready':
    case 'regionChange': {
      const region = readRegion(data);
      return region ? { type: data.type, ...region } : null;
    }
    case 'markerPress':
      return typeof data.id === 'string' && data.id ? { type: 'markerPress', id: data.id } : null;
    case 'mapPress':
      return { type: 'mapPress' };
    case 'error':
      return { type: 'error', message: typeof data.message === 'string' ? data.message : '' };
    default:
      return null;
  }
}

/** injectJavaScript에 넣을 코드. JSON을 문자열 리터럴로 한 번 더 감싸 그대로 넘긴다 */
export function commandScript(command: EmbedCommand): string {
  const json = JSON.stringify({ source: EMBED_SOURCE, v: EMBED_VERSION, ...command });
  return `window.petspotMap && window.petspotMap.receive(${JSON.stringify(json)}); true;`;
}

/** WebView를 처음 열 주소 (처음 중심·확대 수준) */
export function mapPageUrl(base: string, center: LatLng, level: number): string {
  return `${base}?lat=${center.latitude.toFixed(6)}&lng=${center.longitude.toFixed(6)}&level=${level}`;
}
