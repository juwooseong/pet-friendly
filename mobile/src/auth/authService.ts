import { ApiError, apiRequest, setAuthHandlers, setTokenProvider } from '@/api/client';
import type { Availability, ChangePasswordResponse, TokenResponse } from '@/types/auth';
import {
  clearSession,
  getSession,
  loadSession,
  markPasswordChangeRequired,
  replaceTokens,
  saveTokens,
} from './session';

/**
 * 인증 API (TSK-APP-002). 백엔드 /api/v1/auth/* (TSK-BE-048 갱신 토큰).
 * 웹과 달리 갱신 토큰을 써서 30일 동안 다시 로그인하지 않는다.
 */

/** 앱을 켤 때 한 번: API 클라이언트에 토큰·갱신 처리를 붙이고 저장된 로그인을 불러온다 */
export async function initAuth() {
  setTokenProvider(() => getSession()?.accessToken ?? null);
  setAuthHandlers({
    refresh: refreshSession,
    onPasswordChangeRequired: () => {
      void markPasswordChangeRequired();
    },
  });
  await loadSession();
}

export async function login(email: string, password: string) {
  const response = await apiRequest<TokenResponse>('/auth/login', {
    method: 'POST',
    body: { email: email.trim(), password },
    anonymous: true,
  });
  return saveTokens(response);
}

export async function register(email: string, password: string, nickname: string) {
  await apiRequest<unknown>('/auth/register', {
    method: 'POST',
    body: { email: email.trim(), password, nickname: nickname.trim() },
    anonymous: true,
  });
}

export async function checkEmail(email: string) {
  return apiRequest<Availability>('/auth/check-email', { query: { email: email.trim() }, anonymous: true });
}

export async function checkNickname(nickname: string) {
  return apiRequest<Availability>('/auth/check-nickname', { query: { nickname: nickname.trim() }, anonymous: true });
}

/** 이 기기의 갱신 토큰을 서버에서 폐기하고 지운다. 서버에 닿지 못해도 기기에서는 로그아웃 */
export async function logout() {
  const refreshToken = getSession()?.refreshToken;
  await clearSession();
  if (!refreshToken) return;
  try {
    await apiRequest<void>('/auth/logout', { method: 'POST', body: { refreshToken }, anonymous: true });
  } catch {
    // 서버의 갱신 토큰은 30일 뒤 만료된다
  }
}

let refreshing: Promise<boolean> | null = null;

/**
 * 액세스 토큰을 새로 받는다. 여러 요청이 동시에 401을 받아도 갱신은 한 번만 한다
 * (갱신 토큰은 쓸 때마다 바뀌어 두 번 쓰면 두 번째가 실패한다).
 * 서버가 거절하면(만료·폐기) 로그아웃, 서버에 닿지 못하면 로그인은 그대로 두고 false.
 */
export function refreshSession(): Promise<boolean> {
  if (!refreshing) {
    refreshing = doRefresh().finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

async function doRefresh(): Promise<boolean> {
  const refreshToken = getSession()?.refreshToken;
  if (!refreshToken) return false;
  try {
    const response = await apiRequest<TokenResponse>('/auth/refresh', {
      method: 'POST',
      body: { refreshToken },
      anonymous: true,
    });
    await saveTokens(response);
    return true;
  } catch (err) {
    if (err instanceof ApiError && !err.isNetworkError) {
      await clearSession();
    }
    return false;
  }
}

/** 비밀번호 변경 (임시 비밀번호 강제 변경 포함). 이전 토큰은 모두 무효가 되고 새 토큰을 받는다 */
export async function changePassword(newPassword: string, confirmPassword: string) {
  const response = await apiRequest<ChangePasswordResponse>('/auth/password', {
    method: 'PATCH',
    body: { newPassword, confirmPassword },
  });
  await replaceTokens(response.accessToken, response.refreshToken);
}
