import { router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { ApiError, api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import { favoritesChanged } from '@/data/changeSignal';
import { useReviewsVersion } from '@/reviews/reviewEvents';
import type { PageResponse } from '@/types/api';
import type { PlaceConfirmation, PlaceDetail, PlaceSummary } from '@/types/place';

type DetailState =
  | { id: string; status: 'ok'; place: PlaceDetail }
  | { id: string; status: 'not-found' }
  | { id: string; status: 'error'; message: string };

async function fetchDetail(id: string): Promise<DetailState> {
  try {
    return { id, status: 'ok', place: await api.get<PlaceDetail>(`/places/${id}`) };
  } catch (err) {
    // 없는 장소이거나 id 모양이 틀린 경우(400)
    if (err instanceof ApiError && (err.status === 404 || err.status === 400)) return { id, status: 'not-found' };
    return {
      id,
      status: 'error',
      message: err instanceof ApiError ? err.message : '장소 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.',
    };
  }
}

/** 장소 상세 (TSK-APP-004). 당겨서 새로고침하면, 리뷰를 쓰거나 지우면(평점·리뷰 수) 다시 받는다 */
export function usePlaceDetail(id: string) {
  const reviewsVersion = useReviewsVersion();
  const [state, setState] = useState<DetailState | null>(null);
  const [refreshing, setRefreshing] = useState(false);

  useEffect(() => {
    let cancelled = false;
    fetchDetail(id).then((next) => {
      if (!cancelled) setState(next);
    });
    return () => {
      cancelled = true;
    };
  }, [id, reviewsVersion]);

  const refresh = useCallback(async () => {
    setRefreshing(true);
    setState(await fetchDetail(id));
    setRefreshing(false);
  }, [id]);

  const retry = useCallback(async () => {
    setState(null);
    setState(await fetchDetail(id));
  }, [id]);

  const current = state?.id === id ? state : null;
  return { state: current, loading: !current, refreshing, refresh, retry };
}

/**
 * 즐겨찾기 (웹과 같이 응답을 받은 뒤에만 바꾼다). 로그인하지 않았으면 로그인 화면으로 —
 * 로그인하고 돌아오면 상태를 다시 받는다.
 */
export function useFavorite(placeId: string) {
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  const statusKey = userId ? `${userId}:${placeId}` : null;
  // 즐겨찾기 화면에서 빼고 돌아와도 맞게 보이도록, 바뀌면 다시 받는다
  const favoritesVersion = favoritesChanged.useVersion();
  const [status, setStatus] = useState<{ key: string; favorited: boolean } | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!statusKey) return;
    let cancelled = false;
    api
      .get<{ favorited: boolean }>(`/favorites/${placeId}`)
      .then((res) => {
        if (!cancelled) setStatus({ key: statusKey, favorited: res.favorited });
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [statusKey, placeId, favoritesVersion]);

  const favorited = !!statusKey && status?.key === statusKey && status.favorited;

  const toggle = async () => {
    if (!statusKey) {
      router.push('/login');
      return;
    }
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      if (favorited) await api.delete(`/favorites/${placeId}`);
      else await api.post(`/favorites/${placeId}`);
      setStatus({ key: statusKey, favorited: !favorited });
      favoritesChanged.notify();
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : favorited
            ? '즐겨찾기를 해제하지 못했어요.'
            : '즐겨찾기에 담지 못했어요.'
      );
    } finally {
      setBusy(false);
    }
  };

  return { favorited, busy, error, toggle, loggedIn: !!statusKey };
}

export const NEARBY_HOSPITAL_RADIUS_KM = 5;
const NEARBY_HOSPITAL_COUNT = 3;

/** 근처 동물병원 가까운 3곳 (반경 5km). 없거나 못 받으면 빈 목록 - 화면은 영역을 숨긴다 */
export function useNearbyHospitals(place: PlaceDetail | null) {
  const id = place?.id ?? null;
  const lat = place?.latitude ?? null;
  const lng = place?.longitude ?? null;
  const [result, setResult] = useState<{ id: string; items: PlaceSummary[] } | null>(null);

  useEffect(() => {
    if (!id || lat == null || lng == null) return;
    let cancelled = false;
    api
      .get<PageResponse<PlaceSummary>>('/places/search', {
        category: 'HOSPITAL',
        latitude: lat,
        longitude: lng,
        radiusKm: NEARBY_HOSPITAL_RADIUS_KM,
        page: 0,
        // 이 장소가 병원이면 자기 자신이 첫째로 오므로 한 곳 더 받는다
        size: NEARBY_HOSPITAL_COUNT + 1,
      })
      .then((page) => {
        if (cancelled) return;
        setResult({ id, items: page.content.filter((p) => p.id !== id).slice(0, NEARBY_HOSPITAL_COUNT) });
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [id, lat, lng]);

  return result?.id === id ? result.items : [];
}

type Freshness = Pick<PlaceDetail, 'lastCheckedAt' | 'lastCheckedBy' | 'stale'>;

/**
 * 정보 최신성 "아직 그대로예요" (TSK-APP-009, 웹 TSK-FE-047과 같음).
 * 로그인했으면 POST /places/{id}/confirmations(장소당 하루 1번) → 응답의 확인일로 바로 바꾼다. 로그인 전이면 로그인 화면으로.
 */
export function usePlaceConfirmation(place: PlaceDetail) {
  const session = useSession();
  const loggedIn = !!session && !session.requiresPasswordChange;
  const [override, setOverride] = useState<{ id: string; freshness: Freshness } | null>(null);
  const [result, setResult] = useState<'done' | 'already' | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const freshness: Freshness =
    override?.id === place.id
      ? override.freshness
      : { lastCheckedAt: place.lastCheckedAt ?? null, lastCheckedBy: place.lastCheckedBy ?? null, stale: !!place.stale };

  const confirm = async () => {
    if (!loggedIn) {
      router.push('/login');
      return;
    }
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      const res = await api.post<PlaceConfirmation>(`/places/${place.id}/confirmations`);
      setOverride({ id: place.id, freshness: { lastCheckedAt: res.lastCheckedAt, lastCheckedBy: res.lastCheckedBy, stale: res.stale } });
      setResult(res.alreadyConfirmedToday ? 'already' : 'done');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '확인을 보내지 못했어요. 잠시 후 다시 눌러 주세요.');
    } finally {
      setBusy(false);
    }
  };

  return { freshness, result, busy, error, confirm, loggedIn };
}
