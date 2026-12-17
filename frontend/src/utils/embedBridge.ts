/**
 * 앱 지도 WebView와 웹 `/embed/map` 사이 메시지 (TSK-FE-046, ADR-019).
 *
 * 앱 → 페이지 (EmbedCommand): WebView.postMessage(JSON 문자열) 또는 injectJavaScript로 `window.petspotMap.receive(...)`.
 * 페이지 → 앱 (EmbedEvent): window.ReactNativeWebView.postMessage(JSON 문자열).
 * 모든 메시지에 `source: 'petspot-map'`, `v: 1`. 모양이 틀린 메시지는 버린다(페이지는 받은 글자를 HTML로 넣지 않는다).
 *
 * 앱 쪽 같은 정의: mobile/src/map/embedBridge.ts — 바꿀 때는 함께 바꾼다.
 */
export const EMBED_SOURCE = 'petspot-map';
export const EMBED_VERSION = 1;

/** 한 번에 받는 장소 수 상한 (지도 마커) */
export const MAX_EMBED_PLACES = 300;
/** 카카오 지도 확대 수준 1(가장 가까이)~14 */
export const MIN_LEVEL = 1;
export const MAX_LEVEL = 14;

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
  /** 장소 마커를 이것들로 바꾼다. selectedId가 있으면 그 마커를 고른 상태로 */
  | { type: 'setPlaces'; places: EmbedPlace[]; selectedId: string | null }
  /** 지도 중심 이동 (level이 있으면 확대 수준도) */
  | { type: 'moveTo'; center: LatLng; level: number | null }
  /** 내 위치 점 (null이면 지운다) */
  | { type: 'setMyLocation'; location: LatLng | null }
  /** 마커 고르기 (null이면 고른 것 풀기) */
  | { type: 'select'; id: string | null };

export type EmbedEvent =
  /** 지도를 다 그려 명령을 받을 수 있음 */
  | { type: 'ready'; center: LatLng; radiusKm: number; level: number }
  /** 지도 SDK를 못 불러옴 등 */
  | { type: 'error'; message: string }
  /** 사용자가 지도를 움직이거나 확대·축소를 마침 (보이는 영역을 덮는 중심·반경) */
  | { type: 'regionChange'; center: LatLng; radiusKm: number; level: number }
  | { type: 'markerPress'; id: string }
  /** 마커가 아닌 곳을 누름 (고른 것 풀기) */
  | { type: 'mapPress' };

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value);

function readLatLng(value: unknown): LatLng | null {
  if (!isRecord(value)) return null;
  const { latitude, longitude } = value;
  if (typeof latitude !== 'number' || typeof longitude !== 'number') return null;
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return null;
  if (Math.abs(latitude) > 90 || Math.abs(longitude) > 180) return null;
  return { latitude, longitude };
}

function readId(value: unknown): string | null {
  return typeof value === 'string' && value.length > 0 && value.length <= 64 ? value : null;
}

function readLevel(value: unknown): number | null {
  if (typeof value !== 'number' || !Number.isInteger(value)) return null;
  return value >= MIN_LEVEL && value <= MAX_LEVEL ? value : null;
}

function readPlace(value: unknown): EmbedPlace | null {
  if (!isRecord(value)) return null;
  const id = readId(value.id);
  const position = readLatLng(value);
  if (!id || !position) return null;
  const name = typeof value.name === 'string' ? value.name.slice(0, 100) : '';
  const category = typeof value.category === 'string' ? value.category.slice(0, 20) : '';
  return { id, name, category, ...position };
}

/** 앱이 보낸 명령 읽기. 문자열(JSON)이나 객체 모두 받는다. 틀리면 null */
export function parseCommand(raw: unknown): EmbedCommand | null {
  let data: unknown = raw;
  if (typeof raw === 'string') {
    try {
      data = JSON.parse(raw);
    } catch {
      return null;
    }
  }
  if (!isRecord(data) || data.source !== EMBED_SOURCE || data.v !== EMBED_VERSION) return null;

  switch (data.type) {
    case 'setPlaces': {
      if (!Array.isArray(data.places)) return null;
      const places = data.places
        .slice(0, MAX_EMBED_PLACES)
        .map(readPlace)
        .filter((p): p is EmbedPlace => p !== null);
      return { type: 'setPlaces', places, selectedId: readId(data.selectedId) };
    }
    case 'moveTo': {
      const center = readLatLng(data.center);
      return center ? { type: 'moveTo', center, level: readLevel(data.level) } : null;
    }
    case 'setMyLocation':
      return { type: 'setMyLocation', location: data.location === null ? null : readLatLng(data.location) };
    case 'select':
      return { type: 'select', id: data.id === null ? null : readId(data.id) };
    default:
      return null;
  }
}

interface NativeBridge {
  postMessage: (message: string) => void;
}

declare global {
  interface Window {
    ReactNativeWebView?: NativeBridge;
  }
}

/** 앱에 알린다. 앱 밖(일반 브라우저)에서 열었으면 아무것도 하지 않고 false */
export function postToApp(event: EmbedEvent): boolean {
  const bridge = window.ReactNativeWebView;
  if (!bridge) return false;
  bridge.postMessage(JSON.stringify({ source: EMBED_SOURCE, v: EMBED_VERSION, ...event }));
  return true;
}

/** 주소 ?lat=&lng=&level= 로 처음 중심을 정한다 (앱이 WebView를 열 때 넘김). 틀리면 null */
export function readInitialView(search: string): { center: LatLng | null; level: number | null } {
  const params = new URLSearchParams(search);
  const num = (key: string) => {
    const value = params.get(key);
    return value === null || value.trim() === '' ? NaN : Number(value);
  };
  const level = num('level');
  return {
    center: readLatLng({ latitude: num('lat'), longitude: num('lng') }),
    level: readLevel(level),
  };
}
