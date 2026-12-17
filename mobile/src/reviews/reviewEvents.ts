import { useSyncExternalStore } from 'react';

/**
 * 리뷰를 쓰거나 고치거나 지우면 숫자가 올라간다. 장소 상세(평점·리뷰 수·리뷰 목록)와 내 리뷰가 이 숫자로 다시 받는다.
 */
let version = 0;
const listeners = new Set<() => void>();

export function notifyReviewsChanged() {
  version += 1;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useReviewsVersion(): number {
  return useSyncExternalStore(subscribe, () => version);
}
