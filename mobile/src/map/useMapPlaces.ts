import { useCallback, useRef, useState } from 'react';
import { ApiError, api } from '@/api/client';
import type { PageResponse } from '@/types/api';
import type { PlaceCategory, PlaceSummary } from '@/types/place';
import type { LatLng, Region } from './embedBridge';

/** 지도 마커는 쪽 나누기 없이 가까운 순 이만큼 (웹 지도와 같음) */
export const MAP_PAGE_SIZE = 100;
/** 직전 검색 반경 대비 이 비율 이상 중심이 움직였을 때만 다시 찾는다 */
const MIN_MOVE_RATIO = 0.25;
/** 직전 검색 반경 대비 이 비율 이상 반경이 바뀌었을 때(확대·축소)만 다시 찾는다 */
const MIN_RADIUS_CHANGE_RATIO = 0.2;

/** 두 좌표 사이 거리(km, 하버사인) */
export function distanceKm(a: LatLng, b: LatLng): number {
  const R = 6371;
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const dLat = toRad(b.latitude - a.latitude);
  const dLng = toRad(b.longitude - a.longitude);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(a.latitude)) * Math.cos(toRad(b.latitude)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

/** 직전에 찾은 영역과 비교해 다시 찾을 만큼 움직였거나 확대·축소했는지 */
export function shouldResearch(last: Region | null, next: Region): boolean {
  if (!last) return true;
  const moved = distanceKm(last.center, next.center);
  const radiusChange = Math.abs(next.radiusKm - last.radiusKm) / last.radiusKm;
  return moved >= last.radiusKm * MIN_MOVE_RATIO || radiusChange >= MIN_RADIUS_CHANGE_RATIO;
}

interface State {
  places: PlaceSummary[];
  total: number;
  loading: boolean;
  error: string | null;
}

/**
 * 지도 탭의 장소 (TSK-APP-005). 지도가 보이는 영역(중심·반경)을 알려 주면 그 안을 가까운 순으로 찾는다.
 * 조금 움직인 것은 무시하고, 유형을 바꾸면 같은 영역을 다시 찾는다. 늦게 온 이전 응답은 버린다.
 */
export function useMapPlaces() {
  const [category, setCategoryState] = useState<PlaceCategory | null>(null);
  const [state, setState] = useState<State>({ places: [], total: 0, loading: false, error: null });
  /** 다시 찾을지 견줄 기준 (실패하면 비운다) */
  const lastRegion = useRef<Region | null>(null);
  /** 마지막으로 찾으려 한 영역 (다시 시도·유형 바꾸기에 쓴다) */
  const latestRegion = useRef<Region | null>(null);
  const requestId = useRef(0);

  const fetchRegion = useCallback(async (region: Region, nextCategory: PlaceCategory | null) => {
    const id = ++requestId.current;
    lastRegion.current = region;
    latestRegion.current = region;
    setState((prev) => ({ ...prev, loading: true, error: null }));
    try {
      const page = await api.get<PageResponse<PlaceSummary>>('/places/search', {
        latitude: region.center.latitude,
        longitude: region.center.longitude,
        radiusKm: region.radiusKm,
        category: nextCategory,
        page: 0,
        size: MAP_PAGE_SIZE,
      });
      if (id !== requestId.current) return;
      setState({ places: page.content, total: page.totalElements, loading: false, error: null });
    } catch (err) {
      if (id !== requestId.current) return;
      // 실패한 영역은 기준으로 남기지 않아, 같은 자리에서 조금만 움직여도 다시 시도한다
      lastRegion.current = null;
      setState((prev) => ({
        ...prev,
        loading: false,
        error: err instanceof ApiError ? err.message : '주변 장소를 불러오지 못했어요.',
      }));
    }
  }, []);

  /** 지도 영역이 바뀜 (force면 조금 움직였어도 찾는다) */
  const onRegion = useCallback(
    (region: Region, force = false) => {
      if (!force && !shouldResearch(lastRegion.current, region)) return;
      void fetchRegion(region, category);
    },
    [category, fetchRegion]
  );

  const setCategory = useCallback(
    (next: PlaceCategory | null) => {
      setCategoryState(next);
      if (latestRegion.current) void fetchRegion(latestRegion.current, next);
    },
    [fetchRegion]
  );

  const retry = useCallback(() => {
    if (latestRegion.current) void fetchRegion(latestRegion.current, category);
  }, [category, fetchRegion]);

  return { ...state, category, setCategory, onRegion, retry };
}
