import { useCallback, useEffect, useState } from 'react';
import { ApiError, api } from '@/api/client';

type LoadState<T> = { key: string; status: 'ok'; data: T } | { key: string; status: 'error'; message: string };

/**
 * GET 한 번으로 받는 화면 데이터. key가 바뀌거나 version(바뀜 신호)이 바뀌면 다시 받는다. key가 null이면 받지 않는다
 * (로그인 전). 다시 받는 동안에는 이전 값을 그대로 보여 준다.
 */
export function useApiData<T>(key: string | null, path: string, version: number, fallbackMessage: string) {
  const [state, setState] = useState<LoadState<T> | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!key) return;
    let cancelled = false;
    api
      .get<T>(path)
      .then((data) => {
        if (!cancelled) setState({ key, status: 'ok', data });
      })
      .catch((err) => {
        if (!cancelled) setState({ key, status: 'error', message: err instanceof ApiError ? err.message : fallbackMessage });
      });
    return () => {
      cancelled = true;
    };
  }, [key, path, version, attempt, fallbackMessage]);

  const retry = useCallback(() => setAttempt((n) => n + 1), []);
  const current = key && state?.key === key ? state : null;
  return {
    data: current?.status === 'ok' ? current.data : null,
    error: current?.status === 'error' ? current.message : '',
    loading: !!key && !current,
    retry,
  };
}

export const errorMessage = (err: unknown, fallback: string) => (err instanceof ApiError ? err.message : fallback);
