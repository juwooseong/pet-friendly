import * as Location from 'expo-location';
import { useCallback, useEffect, useState } from 'react';
import { api } from '@/api/client';
import { DEFAULT_COORDS, getCurrentCoords, type Coords } from '@/places/location';
import type { WalkForecast } from './forecast';

/**
 * 산책 예보 받기 (TSK-APP-008, 웹 홈 카드·/walk와 같은 순서):
 * 위치 권한을 이미 허락했으면 내 위치, 아니면 서울 시청 기준 — 처음에는 권한 창을 띄우지 않는다.
 * "내 위치로 보기"를 누를 때만 권한을 묻는다. 내 위치로 받지 못하면(국외 좌표 400 등) 서울로 다시 받는다.
 * 같은 곳의 예보는 10분 동안 다시 받지 않는다 (홈 카드 → 산책 화면).
 */

const CACHE_MS = 10 * 60 * 1000;
const cache = new Map<string, { at: number; data: WalkForecast }>();

const cacheKey = (c: Coords) => `${c.latitude.toFixed(2)},${c.longitude.toFixed(2)}`;

async function fetchForecast(coords: Coords): Promise<WalkForecast | null> {
  const key = cacheKey(coords);
  const hit = cache.get(key);
  if (hit && Date.now() - hit.at < CACHE_MS) return hit.data;
  try {
    const data = await api.get<WalkForecast>('/walk-forecast', { lat: coords.latitude, lng: coords.longitude });
    if (!data || !Array.isArray(data.days) || data.days.length === 0) return null;
    cache.set(key, { at: Date.now(), data });
    return data;
  } catch {
    return null;
  }
}

/** 이미 허락한 경우에만 내 위치 (묻지 않는다). 못 받으면 null */
async function grantedCoords(): Promise<Coords | null> {
  try {
    const permission = await Location.getForegroundPermissionsAsync();
    if (!permission.granted) return null;
    const position = await Location.getLastKnownPositionAsync({ maxAge: CACHE_MS });
    if (!position) return null;
    return { latitude: position.coords.latitude, longitude: position.coords.longitude };
  } catch {
    return null;
  }
}

export type WalkState =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'ready'; forecast: WalkForecast; usingMyLocation: boolean };

async function load(mine: Coords | null): Promise<{ state: WalkState; notice: string }> {
  if (mine) {
    const forecast = await fetchForecast(mine);
    if (forecast) return { state: { status: 'ready', forecast, usingMyLocation: true }, notice: '' };
  }
  const seoul = await fetchForecast(DEFAULT_COORDS);
  const notice = mine ? '내 위치의 예보를 받지 못해 서울 기준으로 보여 드려요.' : '';
  return { state: seoul ? { status: 'ready', forecast: seoul, usingMyLocation: false } : { status: 'error' }, notice };
}

export function useWalkForecast() {
  const [state, setState] = useState<WalkState>({ status: 'loading' });
  const [notice, setNotice] = useState('');
  const [locating, setLocating] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      const result = await load(await grantedCoords());
      if (cancelled) return;
      setState((prev) => (result.state.status === 'error' && prev.status === 'ready' ? prev : result.state));
      setNotice(result.notice);
    })();
    return () => {
      cancelled = true;
    };
  }, [attempt]);

  /** 내 위치로 보기: 여기서만 권한을 묻는다 */
  const locateMe = useCallback(async () => {
    setLocating(true);
    setNotice('');
    const { coords, fallbackReason } = await getCurrentCoords();
    if (fallbackReason) {
      setNotice(
        fallbackReason === 'denied'
          ? '위치 권한이 없어 서울 기준으로 보여 드려요. 설정에서 위치를 허용할 수 있어요.'
          : '위치를 확인하지 못해 서울 기준으로 보여 드려요.'
      );
    } else {
      const result = await load(coords);
      if (result.state.status === 'ready') setState(result.state);
      setNotice(result.notice);
    }
    setLocating(false);
  }, []);

  const retry = useCallback(() => {
    setState({ status: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  return { state, notice, locating, locateMe, retry };
}

/** 테스트용: 캐시 비우기 */
export function clearWalkCacheForTest() {
  cache.clear();
}
