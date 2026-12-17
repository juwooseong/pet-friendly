import * as SecureStore from 'expo-secure-store';
import type { AuthUser, TokenResponse } from '@/types/auth';

/**
 * 로그인 상태 (TSK-APP-002). 토큰은 기기 보안 저장소(Android Keystore)에 두고, 화면은 메모리의 값을 구독한다.
 * - 액세스 토큰(24시간)이 만료되면 api/client가 갱신 토큰(30일)으로 새로 받는다. 갱신 토큰은 쓸 때마다 바뀐다.
 * - 저장 값은 2KB 아래로 두기 위해 토큰과 회원 정보를 따로 저장한다.
 */
export interface Session {
  accessToken: string;
  refreshToken: string;
  user: AuthUser;
  requiresPasswordChange: boolean;
}

export const STORAGE_KEYS = {
  accessToken: 'petspot.accessToken',
  refreshToken: 'petspot.refreshToken',
  user: 'petspot.user',
} as const;

type Listener = () => void;

let current: Session | null = null;
let loaded = false;
const listeners = new Set<Listener>();

function emit() {
  listeners.forEach((listener) => listener());
}

export function subscribe(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function getSession(): Session | null {
  return current;
}

/** 저장소를 읽었는지 (읽기 전에는 로그인 여부를 모른다) */
export function isSessionLoaded(): boolean {
  return loaded;
}

async function persist(session: Session | null) {
  if (!session) {
    await Promise.all(Object.values(STORAGE_KEYS).map((key) => SecureStore.deleteItemAsync(key)));
    return;
  }
  await Promise.all([
    SecureStore.setItemAsync(STORAGE_KEYS.accessToken, session.accessToken),
    SecureStore.setItemAsync(STORAGE_KEYS.refreshToken, session.refreshToken),
    SecureStore.setItemAsync(
      STORAGE_KEYS.user,
      JSON.stringify({ user: session.user, requiresPasswordChange: session.requiresPasswordChange })
    ),
  ]);
}

/** 앱을 켤 때 한 번: 저장된 로그인을 불러온다. 값이 깨졌으면 로그아웃 상태로 */
export async function loadSession(): Promise<Session | null> {
  try {
    const [accessToken, refreshToken, userJson] = await Promise.all([
      SecureStore.getItemAsync(STORAGE_KEYS.accessToken),
      SecureStore.getItemAsync(STORAGE_KEYS.refreshToken),
      SecureStore.getItemAsync(STORAGE_KEYS.user),
    ]);
    if (accessToken && refreshToken && userJson) {
      const saved = JSON.parse(userJson) as { user: AuthUser; requiresPasswordChange?: boolean };
      current = { accessToken, refreshToken, user: saved.user, requiresPasswordChange: !!saved.requiresPasswordChange };
    } else {
      current = null;
    }
  } catch {
    current = null;
  }
  loaded = true;
  emit();
  return current;
}

/** 로그인·갱신 응답을 저장 */
export async function saveTokens(response: TokenResponse): Promise<Session> {
  const session: Session = {
    accessToken: response.accessToken,
    refreshToken: response.refreshToken,
    user: response.user,
    requiresPasswordChange: response.requiresPasswordChange,
  };
  current = session;
  loaded = true;
  emit();
  await persist(session);
  return session;
}

/** 비밀번호를 바꾸면 새 토큰만 내려온다 (회원 정보는 그대로, 강제 변경 해제) */
export async function replaceTokens(accessToken: string, refreshToken: string): Promise<void> {
  if (!current) return;
  current = { ...current, accessToken, refreshToken, requiresPasswordChange: false };
  emit();
  await persist(current);
}

/** 회원 정보를 고친 뒤 (닉네임 등) 저장된 회원 정보도 바꾼다 */
export async function updateSessionUser(patch: Partial<AuthUser>): Promise<void> {
  if (!current) return;
  current = { ...current, user: { ...current.user, ...patch } };
  emit();
  await persist(current);
}

/** 서버가 "비밀번호를 먼저 바꾸세요"(403 + X-Password-Change-Required)라고 하면 */
export async function markPasswordChangeRequired(): Promise<void> {
  if (!current || current.requiresPasswordChange) return;
  current = { ...current, requiresPasswordChange: true };
  emit();
  await persist(current);
}

export async function clearSession(): Promise<void> {
  current = null;
  loaded = true;
  emit();
  await persist(null);
}

/** 테스트용: 메모리 상태 초기화 */
export function resetSessionForTest() {
  current = null;
  loaded = false;
  listeners.clear();
}
