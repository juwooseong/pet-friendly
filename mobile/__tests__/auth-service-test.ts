import * as SecureStore from 'expo-secure-store';
import { api } from '@/api/client';
import { changePassword, initAuth, login, logout, refreshSession } from '@/auth/authService';
import { getSession, resetSessionForTest, STORAGE_KEYS } from '@/auth/session';

jest.mock('expo-secure-store', () => {
  const store = new Map<string, string>();
  return {
    __store: store,
    getItemAsync: jest.fn(async (key: string) => store.get(key) ?? null),
    setItemAsync: jest.fn(async (key: string, value: string) => {
      store.set(key, value);
    }),
    deleteItemAsync: jest.fn(async (key: string) => {
      store.delete(key);
    }),
  };
});

const secureStore = (SecureStore as unknown as { __store: Map<string, string> }).__store;

const response = (status: number, body: unknown, headers: Record<string, string> = {}) =>
  ({
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (name: string) => headers[name] ?? null },
    json: async () => body,
  }) as unknown as Response;

const ok = (data: unknown) => response(200, { success: true, data, error: null });
const fail = (status: number, error: string, headers?: Record<string, string>) =>
  response(status, { success: false, data: null, error }, headers);

const user = { id: 'u1', email: 'a@petspot.com', nickname: '콩이맘', avatarUrl: null, role: 'USER' };
const tokens = (n: number, requiresPasswordChange = false) => ({
  accessToken: `access-${n}`,
  tokenType: 'Bearer',
  expiresIn: 86400,
  refreshToken: `refresh-${n}`,
  refreshExpiresIn: 2592000,
  requiresPasswordChange,
  user,
});

type Call = { url: string; method: string; auth?: string; body?: unknown };
const calls = (fetchMock: jest.Mock): Call[] =>
  fetchMock.mock.calls.map(([url, init]) => ({
    url: String(url).replace('https://petspot.example/api/v1', ''),
    method: init.method,
    auth: init.headers.Authorization,
    body: init.body ? JSON.parse(init.body) : undefined,
  }));

describe('authService (TSK-APP-002)', () => {
  const fetchMock = jest.fn();

  beforeEach(async () => {
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    secureStore.clear();
    resetSessionForTest();
    await initAuth();
  });

  async function loggedIn(requiresPasswordChange = false) {
    fetchMock.mockResolvedValueOnce(ok(tokens(1, requiresPasswordChange)));
    await login(' a@petspot.com ', 'Password1!');
    fetchMock.mockReset();
  }

  test('로그인하면 토큰을 보안 저장소에 두고, 앱을 다시 켜도 로그인이 남는다', async () => {
    fetchMock.mockResolvedValueOnce(ok(tokens(1)));
    await login(' a@petspot.com ', 'Password1!');

    expect(calls(fetchMock)[0]).toEqual({
      url: '/auth/login',
      method: 'POST',
      auth: undefined,
      body: { email: 'a@petspot.com', password: 'Password1!' },
    });
    expect(secureStore.get(STORAGE_KEYS.refreshToken)).toBe('refresh-1');

    resetSessionForTest();
    await initAuth();
    expect(getSession()).toMatchObject({ accessToken: 'access-1', refreshToken: 'refresh-1', user: { nickname: '콩이맘' } });
  });

  test('액세스 토큰이 만료(401)되면 갱신 토큰으로 새로 받아 한 번 다시 보낸다', async () => {
    await loggedIn();
    fetchMock
      .mockResolvedValueOnce(fail(401, '로그인이 만료되었습니다.'))
      .mockResolvedValueOnce(ok(tokens(2)))
      .mockResolvedValueOnce(ok({ id: 'pet-1' }));

    await expect(api.get('/pets')).resolves.toEqual({ id: 'pet-1' });

    expect(calls(fetchMock)).toEqual([
      { url: '/pets', method: 'GET', auth: 'Bearer access-1', body: undefined },
      { url: '/auth/refresh', method: 'POST', auth: undefined, body: { refreshToken: 'refresh-1' } },
      { url: '/pets', method: 'GET', auth: 'Bearer access-2', body: undefined },
    ]);
    expect(secureStore.get(STORAGE_KEYS.refreshToken)).toBe('refresh-2');
  });

  test('동시에 여러 요청이 401을 받아도 갱신은 한 번만 한다 (갱신 토큰은 한 번 쓰면 바뀐다)', async () => {
    await loggedIn();
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (url.endsWith('/auth/refresh')) return ok(tokens(2));
      const auth = (init.headers as Record<string, string>).Authorization;
      return auth === 'Bearer access-2' ? ok('done') : fail(401, '만료');
    });

    await expect(Promise.all([api.get('/pets'), api.get('/favorites'), api.get('/my/reviews')])).resolves.toEqual([
      'done',
      'done',
      'done',
    ]);
    expect(calls(fetchMock).filter((c) => c.url === '/auth/refresh')).toHaveLength(1);
  });

  test('갱신 토큰도 만료·폐기되었으면 로그아웃하고 처음 요청의 401을 그대로 알린다', async () => {
    await loggedIn();
    fetchMock
      .mockResolvedValueOnce(fail(401, '로그인이 만료되었습니다. 다시 로그인해주세요.'))
      .mockResolvedValueOnce(fail(401, '로그인이 만료되었습니다. 다시 로그인해주세요.'));

    await expect(api.get('/pets')).rejects.toMatchObject({ status: 401 });
    expect(getSession()).toBeNull();
    expect(secureStore.size).toBe(0);
  });

  test('갱신하다 서버에 닿지 못하면(오프라인) 로그인은 그대로 둔다', async () => {
    await loggedIn();
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));

    await expect(refreshSession()).resolves.toBe(false);
    expect(getSession()?.refreshToken).toBe('refresh-1');
  });

  test('로그인하지 않은 요청이 401이면 갱신하지 않는다', async () => {
    fetchMock.mockResolvedValueOnce(fail(401, '이메일 또는 비밀번호가 올바르지 않습니다.'));
    await expect(login('a@petspot.com', 'wrong')).rejects.toMatchObject({ status: 401 });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  test('로그아웃: 기기에서 지우고 서버에 갱신 토큰 폐기를 알린다. 서버에 닿지 못해도 기기에서는 로그아웃', async () => {
    await loggedIn();
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));

    await logout();

    expect(calls(fetchMock)).toEqual([
      { url: '/auth/logout', method: 'POST', auth: undefined, body: { refreshToken: 'refresh-1' } },
    ]);
    expect(getSession()).toBeNull();
    expect(secureStore.size).toBe(0);
  });

  test('비밀번호 강제 변경 403(헤더)을 받으면 강제 변경 상태로, 바꾸면 새 토큰으로 풀린다', async () => {
    await loggedIn();
    fetchMock.mockResolvedValueOnce(fail(403, '비밀번호를 변경해야 합니다.', { 'X-Password-Change-Required': 'true' }));
    await expect(api.get('/pets')).rejects.toMatchObject({ status: 403 });
    await waitForSession((s) => !!s?.requiresPasswordChange);

    fetchMock.mockResolvedValueOnce(ok({ ...tokens(3), user: undefined }));
    await changePassword('NewPass1!', 'NewPass1!');

    expect(calls(fetchMock)[1]).toMatchObject({ url: '/auth/password', method: 'PATCH', auth: 'Bearer access-1' });
    expect(getSession()).toMatchObject({ accessToken: 'access-3', refreshToken: 'refresh-3', requiresPasswordChange: false });
    expect(JSON.parse(secureStore.get(STORAGE_KEYS.user)!)).toMatchObject({ requiresPasswordChange: false });
  });

  test('다른 이유의 403(권한 없음)은 강제 변경으로 보지 않는다', async () => {
    await loggedIn();
    fetchMock.mockResolvedValueOnce(fail(403, '권한이 없습니다.'));
    await expect(api.get('/admin/reports')).rejects.toMatchObject({ status: 403 });
    expect(getSession()?.requiresPasswordChange).toBe(false);
  });
});

async function waitForSession(predicate: (session: ReturnType<typeof getSession>) => boolean) {
  for (let i = 0; i < 10 && !predicate(getSession()); i++) await Promise.resolve();
  expect(predicate(getSession())).toBe(true);
}
