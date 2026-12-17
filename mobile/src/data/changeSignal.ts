import { useSyncExternalStore } from 'react';

/**
 * "이 데이터가 바뀌었어요" 신호. 쓰거나 고치거나 지운 쪽이 notify()를 부르면, useVersion()을 쓰는 화면이 숫자가 바뀐 것을 보고 다시 받는다.
 */
export function createChangeSignal() {
  let version = 0;
  const listeners = new Set<() => void>();
  const subscribe = (listener: () => void) => {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  };
  return {
    notify() {
      version += 1;
      listeners.forEach((listener) => listener());
    },
    useVersion(): number {
      return useSyncExternalStore(subscribe, () => version);
    },
  };
}

/** 리뷰 (상세의 평점·리뷰 수·목록, 내 리뷰, 마이 요약) */
export const reviewsChanged = createChangeSignal();
/** 반려동물 (검색 크기 기본값, 리뷰 같이 다녀왔어요, 마이 요약) */
export const petsChanged = createChangeSignal();
/** 즐겨찾기 (즐겨찾기 목록, 마이 요약) */
export const favoritesChanged = createChangeSignal();
/** 정보 수정 제보 (내 제보) */
export const reportsChanged = createChangeSignal();
