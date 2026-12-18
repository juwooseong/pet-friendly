import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import HomeScreen from '@/app/(tabs)/index';
import { place } from '../test-utils/places';

jest.mock('expo-router', () => ({ router: { navigate: jest.fn(), push: jest.fn() } }));
jest.mock('expo-location', () => ({
  getForegroundPermissionsAsync: jest.fn(async () => ({ granted: false })),
  getLastKnownPositionAsync: jest.fn(async () => null),
}));
const { router } = jest.requireMock('expo-router');

const jsonResponse = (status: number, body: unknown) =>
  ({ ok: status >= 200 && status < 300, status, json: async () => body }) as Response;

const searchPage = (total: number) =>
  jsonResponse(200, {
    success: true,
    data: { content: [place()], page: 0, size: 1, totalElements: total, hasNext: true },
    error: null,
  });
const recommendations = jsonResponse(200, {
  success: true,
  data: {
    mode: 'GUEST', pet: null, weather: null, radiusKm: 10, expanded: false,
    places: [{ place: place({ id: 'p1', name: '멍멍 카페' }), score: 80, reasons: ['NEAR'], group: 'NEAR' }],
  },
  error: null,
});

/** 주소별 응답 (산책 예보는 못 받아 카드를 숨긴다) */
const routes = (total: number) => async (url: string) => {
  const u = String(url);
  if (u.includes('/places/search')) return searchPage(total);
  if (u.includes('/recommendations')) return recommendations;
  return jsonResponse(503, { success: false, data: null, error: null });
};

describe('<HomeScreen />', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('전체 장소 수와 맞춤 추천, 카드를 누르면 상세로 (TSK-APP-010)', async () => {
    fetchMock.mockImplementation(routes(11757));
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText('함께 갈 수 있는 곳 11,757곳')).toBeTruthy());
    const urls = fetchMock.mock.calls.map(([u]) => String(u));
    expect(urls.find((u) => u.includes('/places/search'))).toContain('size=1');
    expect(screen.queryByText('추천 동반 장소')).toBeNull();

    await fireEvent.press(await screen.findByTestId('recommend-p1'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]', params: { id: 'p1', name: '멍멍 카페' } });
  });

  test('유형 바로가기는 그 유형으로 탐색을 연다', async () => {
    fetchMock.mockImplementation(routes(1));
    await render(<HomeScreen />);
    await fireEvent.press(screen.getByLabelText('동물병원 찾기'));
    expect(router.navigate).toHaveBeenCalledWith({
      pathname: '/search',
      params: expect.objectContaining({ category: 'HOSPITAL' }),
    });
  });

  test('추천을 받지 못하면 안내와 다시 시도 버튼, 누르면 다시 부른다', async () => {
    fetchMock.mockImplementation(async (url: string) =>
      String(url).includes('/recommendations') ? Promise.reject(new TypeError('Network request failed')) : routes(5)(url)
    );
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText(/서버에 연결할 수 없어요/)).toBeTruthy());

    fetchMock.mockImplementation(routes(5));
    await fireEvent.press(screen.getByText('다시 시도'));
    expect(await screen.findByTestId('recommend-p1')).toBeTruthy();
  });
});
