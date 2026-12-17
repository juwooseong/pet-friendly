import { API_BASE_URL } from '@/config';
import type { ApiResponse } from '@/types/api';

/**
 * PetSpot API 호출 (TSK-APP-001). 응답의 `data`만 돌려주고, 실패하면 ApiError를 던진다.
 * 로그인(TSK-APP-002): 토큰을 보내 401이 오면 갱신 토큰으로 한 번 새로 받아 다시 보낸다(setAuthHandlers).
 */
export class ApiError extends Error {
  /** HTTP 상태. 네트워크 오류(서버에 닿지 못함)는 0 */
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }

  get isNetworkError(): boolean {
    return this.status === 0;
  }
}

const NETWORK_MESSAGE = '서버에 연결할 수 없어요. 인터넷 연결을 확인해 주세요.';
const DEFAULT_MESSAGE = '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.';

type TokenProvider = () => string | null | Promise<string | null>;
let tokenProvider: TokenProvider = () => null;

/** 요청마다 붙일 액세스 토큰을 알려 주는 함수 (로그인 기능이 등록) */
export function setTokenProvider(provider: TokenProvider) {
  tokenProvider = provider;
}

export interface AuthHandlers {
  /** 액세스 토큰이 만료(401)되었을 때: 새 토큰을 받았으면 true. 못 받으면 로그아웃 처리하고 false */
  refresh: () => Promise<boolean>;
  /** 임시 비밀번호 로그인 상태에서 다른 API를 부른 경우 (403 + X-Password-Change-Required) */
  onPasswordChangeRequired: () => void;
}

let authHandlers: AuthHandlers = {
  refresh: async () => false,
  onPasswordChangeRequired: () => {},
};

export function setAuthHandlers(handlers: AuthHandlers) {
  authHandlers = handlers;
}

export const PASSWORD_CHANGE_REQUIRED_HEADER = 'X-Password-Change-Required';

type Query = Record<string, string | number | boolean | null | undefined>;

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  query?: Query;
  body?: unknown;
  signal?: AbortSignal;
  /** 토큰을 붙이지 않고 401에도 갱신하지 않는다 (로그인·갱신·로그아웃 자체) */
  anonymous?: boolean;
}

export function buildUrl(path: string, query?: Query): string {
  const url = `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;
  if (!query) return url;
  const params = Object.entries(query)
    .filter(([, value]) => value !== undefined && value !== null && value !== '')
    .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`);
  return params.length > 0 ? `${url}?${params.join('&')}` : url;
}

async function send(path: string, options: RequestOptions, token: string | null): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  // FormData(사진 올리기)는 경계 문자열이 붙은 Content-Type을 fetch가 직접 정한다
  const isForm = typeof FormData !== 'undefined' && options.body instanceof FormData;
  if (options.body !== undefined && !isForm) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  try {
    return await fetch(buildUrl(path, options.query), {
      method: options.method ?? 'GET',
      headers,
      body: isForm ? (options.body as FormData) : options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    });
  } catch (err) {
    if ((err as Error)?.name === 'AbortError') throw err;
    if (__DEV__ && isForm) console.warn('[api] 올리기 실패', path, String(err));
    throw new ApiError(0, NETWORK_MESSAGE);
  }
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const token = options.anonymous ? null : await tokenProvider();
  let response = await send(path, options, token);

  // 액세스 토큰 만료: 갱신 토큰으로 새로 받아 한 번만 다시 보낸다
  if (response.status === 401 && token) {
    if (await authHandlers.refresh()) {
      response = await send(path, options, await tokenProvider());
    }
  }
  if (response.status === 403 && response.headers?.get(PASSWORD_CHANGE_REQUIRED_HEADER) === 'true') {
    authHandlers.onPasswordChangeRequired();
  }

  let payload: ApiResponse<T> | null = null;
  try {
    payload = (await response.json()) as ApiResponse<T>;
  } catch {
    payload = null;
  }

  if (!response.ok || !payload?.success) {
    throw new ApiError(response.status, payload?.error || DEFAULT_MESSAGE);
  }
  return payload.data;
}

export const api = {
  get: <T>(path: string, query?: Query, signal?: AbortSignal) => apiRequest<T>(path, { query, signal }),
  post: <T>(path: string, body?: unknown) => apiRequest<T>(path, { method: 'POST', body }),
  put: <T>(path: string, body?: unknown) => apiRequest<T>(path, { method: 'PUT', body }),
  patch: <T>(path: string, body?: unknown) => apiRequest<T>(path, { method: 'PATCH', body }),
  delete: <T>(path: string) => apiRequest<T>(path, { method: 'DELETE' }),
  /** multipart/form-data로 보낸다 (리뷰 사진 올리기) */
  upload: <T>(path: string, form: FormData) => apiRequest<T>(path, { method: 'POST', body: form }),
};
