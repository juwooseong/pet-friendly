import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiError, api } from '@/api/client';
import type { PageResponse } from '@/types/api';
import type { PlaceCategory, PlaceSummary, SizeCategory } from '@/types/place';
import type { Coords } from './location';

export interface SearchFilters {
  keyword: string;
  category: PlaceCategory | null;
  sizeCategory: SizeCategory | null;
  sizeVerifiedOnly: boolean;
  /** 있으면 반경 검색 + 가까운 순 */
  coords: Coords | null;
  radiusKm: number;
}

export const PAGE_SIZE = 20;

export function toQuery(filters: SearchFilters, page: number, size = PAGE_SIZE) {
  const sizeApplies = !!filters.sizeCategory && filters.category !== 'HOSPITAL' && filters.category !== 'SALON';
  return {
    keyword: filters.keyword.trim(),
    category: filters.category,
    sizeCategory: sizeApplies ? filters.sizeCategory : null,
    sizeVerifiedOnly: sizeApplies && filters.sizeVerifiedOnly ? true : null,
    latitude: filters.coords?.latitude,
    longitude: filters.coords?.longitude,
    radiusKm: filters.coords ? filters.radiusKm : null,
    page,
    size,
  };
}

interface Result {
  /** 이 결과를 만든 조건 (지금 조건과 다르면 새로 불러오는 중) */
  key: string | null;
  items: PlaceSummary[];
  page: number;
  hasNext: boolean;
  total: number;
  error: string | null;
}

const EMPTY: Result = { key: null, items: [], page: 0, hasNext: false, total: 0, error: null };

const messageOf = (err: unknown) =>
  err instanceof ApiError ? err.message : '장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.';

/** 같은 장소가 두 번 오지 않게 (페이지 사이에 데이터가 바뀌면 겹칠 수 있다) */
function appendUnique(items: PlaceSummary[], more: PlaceSummary[]) {
  const seen = new Set(items.map((p) => p.id));
  return [...items, ...more.filter((p) => !seen.has(p.id))];
}

/**
 * 장소 검색 + 무한 스크롤 (TSK-APP-003). 조건이 바뀌면 처음부터, 끝에 닿으면 다음 쪽을 붙인다.
 * 늦게 온 이전 조건의 응답은 버린다. enabled=false면 부르지 않는다 (위치를 받는 중 등).
 */
export function usePlaceSearch(filters: SearchFilters, enabled = true) {
  const key = JSON.stringify(toQuery(filters, 0));
  const [result, setResult] = useState<Result>(EMPTY);
  const [loadingMore, setLoadingMore] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const requestId = useRef(0);

  // key가 곧 첫 쪽 조건이라 쪽 번호만 바꿔 부른다
  const fetchPage = useCallback(
    (page: number) => api.get<PageResponse<PlaceSummary>>('/places/search', { ...JSON.parse(key), page }),
    [key]
  );

  useEffect(() => {
    if (!enabled) return;
    const id = ++requestId.current;
    fetchPage(0)
      .then((data) => {
        if (id !== requestId.current) return;
        setResult({ key, items: data.content, page: 0, hasNext: data.hasNext, total: data.totalElements, error: null });
      })
      .catch((err) => {
        if (id !== requestId.current) return;
        setResult({ ...EMPTY, key, error: messageOf(err) });
      });
  }, [key, enabled, attempt, fetchPage]);

  const current = result.key === key;

  const loadMore = useCallback(async () => {
    if (!current || loadingMore || refreshing || !result.hasNext) return;
    const id = requestId.current;
    setLoadingMore(true);
    try {
      const data = await fetchPage(result.page + 1);
      if (id !== requestId.current) return;
      setResult((prev) => ({
        ...prev,
        items: appendUnique(prev.items, data.content),
        page: data.page,
        hasNext: data.hasNext,
        total: data.totalElements,
      }));
    } catch {
      // 다음 쪽을 못 받으면 조용히 멈춘다 - 다시 끝까지 내리면 또 시도한다
    } finally {
      setLoadingMore(false);
    }
  }, [current, loadingMore, refreshing, result.hasNext, result.page, fetchPage]);

  const refresh = useCallback(async () => {
    const id = ++requestId.current;
    setRefreshing(true);
    try {
      const data = await fetchPage(0);
      if (id !== requestId.current) return;
      setResult({ key, items: data.content, page: 0, hasNext: data.hasNext, total: data.totalElements, error: null });
    } catch (err) {
      if (id !== requestId.current) return;
      setResult({ ...EMPTY, key, error: messageOf(err) });
    } finally {
      setRefreshing(false);
    }
  }, [key, fetchPage]);

  const retry = useCallback(() => {
    setResult(EMPTY);
    setAttempt((n) => n + 1);
  }, []);

  return {
    places: current ? result.items : [],
    total: current ? result.total : 0,
    hasNext: current && result.hasNext,
    error: current ? result.error : null,
    loading: enabled && !current,
    loadingMore,
    refreshing,
    loadMore,
    refresh,
    retry,
  };
}
