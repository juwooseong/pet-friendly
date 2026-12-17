import { useSyncExternalStore } from 'react';
import { getSession, isSessionLoaded, subscribe } from './session';

/** 지금 로그인 상태 (로그인·로그아웃·갱신 때마다 다시 그린다) */
export function useSession() {
  return useSyncExternalStore(subscribe, getSession);
}

/** 저장소를 다 읽었는지 */
export function useSessionLoaded() {
  return useSyncExternalStore(subscribe, isSessionLoaded);
}
