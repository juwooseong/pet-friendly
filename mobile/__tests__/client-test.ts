import { ApiError, api, buildUrl, setTokenProvider } from '@/api/client';

const jsonResponse = (status: number, body: unknown) =>
  ({ ok: status >= 200 && status < 300, status, json: async () => body }) as Response;

describe('api client', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    setTokenProvider(() => null);
  });

  test('주소에 API 기본 주소를 붙이고 빈 값은 쿼리에서 뺀다', () => {
    expect(buildUrl('/places/search', { keyword: '카페 윤', size: 1, category: undefined, sizeCategory: '' })).toBe(
      'https://petspot.example/api/v1/places/search?keyword=%EC%B9%B4%ED%8E%98%20%EC%9C%A4&size=1'
    );
  });

  test('성공하면 data만 돌려준다', async () => {
    fetchMock.mockResolvedValue(jsonResponse(200, { success: true, data: { totalElements: 3 }, error: null }));
    await expect(api.get('/places/search')).resolves.toEqual({ totalElements: 3 });
  });

  test('실패하면 서버 메시지와 상태를 담은 ApiError', async () => {
    fetchMock.mockResolvedValue(jsonResponse(401, { success: false, data: null, error: '로그인이 만료되었습니다.' }));
    const error = (await api.post('/auth/refresh', { refreshToken: 'x' }).catch((e: ApiError) => e)) as ApiError;
    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(401);
    expect(error.message).toBe('로그인이 만료되었습니다.');
  });

  test('사진 올리기는 FormData 그대로, Content-Type은 fetch가 정하게 둔다', async () => {
    fetchMock.mockResolvedValue(jsonResponse(201, { success: true, data: { imageUrl: '/a.jpg' }, error: null }));
    const form = new FormData();
    await expect(api.upload('/review-images', form)).resolves.toEqual({ imageUrl: '/a.jpg' });
    const [, init] = fetchMock.mock.calls[0];
    expect(init.method).toBe('POST');
    expect(init.body).toBe(form);
    expect(init.headers['Content-Type']).toBeUndefined();
  });

  test('서버에 닿지 못하면 상태 0과 연결 안내', async () => {
    fetchMock.mockRejectedValue(new TypeError('Network request failed'));
    const error = (await api.get('/places/search').catch((e: ApiError) => e)) as ApiError;
    expect(error.isNetworkError).toBe(true);
    expect(error.message).toContain('서버에 연결할 수 없어요');
  });

  test('토큰이 있으면 Authorization 헤더, 본문은 JSON', async () => {
    setTokenProvider(async () => 'access-token');
    fetchMock.mockResolvedValue(jsonResponse(200, { success: true, data: null, error: null }));
    await api.post('/places/p1/reports', { type: 'CLOSED' });
    const [, init] = fetchMock.mock.calls[0];
    expect(init.headers.Authorization).toBe('Bearer access-token');
    expect(init.headers['Content-Type']).toBe('application/json');
    expect(init.body).toBe('{"type":"CLOSED"}');
  });
});
