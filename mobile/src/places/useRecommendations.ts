import * as Location from 'expo-location';
import { useCallback, useEffect, useState } from 'react';
import { ApiError, api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { petsChanged } from '@/data/changeSignal';
import { DEFAULT_COORDS, getCurrentCoords, type Coords } from './location';
import type { Recommendation } from './recommend';

/**
 * 맞춤 추천 받기 (TSK-APP-010). 위치는 산책 예보와 같은 순서: 이미 허락했으면 내 위치, 아니면 서울시청 —
 * 처음에는 권한 창을 띄우지 않고 "내 위치로 다시 고르기"를 누를 때만 묻는다.
 * 로그인·로그아웃, 반려동물 등록·수정 때 다시 받는다 (서버가 대표 반려동물 크기로 거른다).
 */

export type RecommendState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; data: Recommendation };

const FALLBACK_ERROR = '추천 장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.';

async function fetchRecommendations(coords: Coords): Promise<RecommendState> {
  try {
    const data = await api.get<Recommendation>('/recommendations', { lat: coords.latitude, lng: coords.longitude });
    return { status: 'ready', data: { ...data, places: Array.isArray(data?.places) ? data.places : [] } };
  } catch (err) {
    return { status: 'error', message: err instanceof ApiError ? err.message : FALLBACK_ERROR };
  }
}

/** 이미 허락한 경우에만 내 위치 (묻지 않는다). 못 받으면 null */
async function grantedCoords(): Promise<Coords | null> {
  try {
    const permission = await Location.getForegroundPermissionsAsync();
    if (!permission.granted) return null;
    const position = await Location.getLastKnownPositionAsync({ maxAge: 10 * 60 * 1000 });
    return position ? { latitude: position.coords.latitude, longitude: position.coords.longitude } : null;
  } catch {
    return null;
  }
}

/**
 * @param fixed 전체 보기 화면처럼 좌표가 정해져 있으면 그 좌표 (null이면 서울시청). 없으면(undefined) 위치를 찾는다.
 * @param refreshKey 바뀌면 다시 받는다 (홈 당겨서 새로고침)
 */
export function useRecommendations(fixed?: Coords | null, refreshKey = 0) {
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  const petsVersion = petsChanged.useVersion();
  const [state, setState] = useState<RecommendState>({ status: 'loading' });
  const [coords, setCoords] = useState<Coords | null>(fixed === undefined ? null : (fixed ?? DEFAULT_COORDS));
  const [seoulFallback, setSeoulFallback] = useState(fixed === null);
  const [notice, setNotice] = useState('');
  const [locating, setLocating] = useState(false);
  const [attempt, setAttempt] = useState(0);

  // 처음 한 번: 좌표가 정해져 있지 않으면 이미 허락한 내 위치, 아니면 서울시청
  useEffect(() => {
    if (coords) return;
    let cancelled = false;
    grantedCoords().then((mine) => {
      if (cancelled) return;
      setCoords(mine ?? DEFAULT_COORDS);
      setSeoulFallback(!mine);
    });
    return () => {
      cancelled = true;
    };
  }, [coords]);

  const lat = coords?.latitude;
  const lng = coords?.longitude;
  useEffect(() => {
    if (lat === undefined || lng === undefined) return;
    let cancelled = false;
    fetchRecommendations({ latitude: lat, longitude: lng }).then((next) => {
      if (!cancelled) setState(next);
    });
    return () => {
      cancelled = true;
    };
  }, [lat, lng, userId, petsVersion, refreshKey, attempt]);

  /** 내 위치로 다시 고르기: 여기서만 권한을 묻는다 */
  const locateMe = useCallback(async () => {
    setLocating(true);
    setNotice('');
    const { coords: mine, fallbackReason } = await getCurrentCoords();
    setLocating(false);
    if (fallbackReason) {
      setNotice(
        fallbackReason === 'denied'
          ? '위치 권한이 없어 서울시청 기준으로 보여 드려요. 설정에서 위치를 허용할 수 있어요.'
          : '위치를 확인하지 못해 서울시청 기준으로 보여 드려요.'
      );
      return;
    }
    setState({ status: 'loading' });
    setCoords(mine);
    setSeoulFallback(false);
  }, []);

  const retry = useCallback(() => {
    setState({ status: 'loading' });
    setAttempt((n) => n + 1);
  }, []);

  return { state, coords, seoulFallback, notice, locating, locateMe, retry, loggedIn: !!userId };
}
