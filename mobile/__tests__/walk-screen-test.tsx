import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import WalkScreen from '@/app/walk';
import { WalkCard } from '@/components/WalkCard';
import { clearWalkCacheForTest } from '@/walk/useWalkForecast';
import { walkDay, walkForecast } from '../test-utils/walk';

jest.mock('expo-router', () => {
  const { View } = jest.requireActual('react-native');
  return { router: { push: jest.fn(), navigate: jest.fn() }, Stack: { Screen: () => <View /> } };
});
jest.mock('expo-location', () => ({
  getForegroundPermissionsAsync: jest.fn(async () => ({ granted: false })),
  getLastKnownPositionAsync: jest.fn(async () => null),
}));
jest.mock('@/places/location', () => ({
  ...jest.requireActual('@/places/location'),
  getCurrentCoords: jest.fn(async () => ({ coords: { latitude: 35.1, longitude: 129.04 }, fallbackReason: null })),
}));

const { router } = jest.requireMock('expo-router');
const { getForegroundPermissionsAsync } = jest.requireMock('expo-location');

const ok = (data: unknown) => ({ ok: true, status: 200, json: async () => ({ success: true, data, error: null }) });
const unavailable = { ok: false, status: 503, json: async () => ({ success: false, data: null, error: '예보 없음' }) };

describe('산책 예보', () => {
  const fetchMock = jest.fn();
  const queried = () => fetchMock.mock.calls.map(([u]) => Object.fromEntries(new URL(String(u)).searchParams));

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    clearWalkCacheForTest();
  });

  test('권한 창 없이 서울 기준으로 보여 주고, 내 위치로 보기를 누르면 그곳 예보로 바꾼다', async () => {
    fetchMock.mockImplementation(async (url: string) =>
      String(url).includes('lat=35.1')
        ? ok(walkForecast([walkDay({ grade: 'BAD', gradeLabel: '나쁨', message: '비가 와요.', bestTime: null })]))
        : ok(
            walkForecast([
              walkDay({ bestTime: { startHour: 12, endHour: 15, grade: 'GOOD' } }),
              walkDay({ date: '2026-12-18', grade: 'NORMAL', gradeLabel: '보통' }),
            ])
          )
    );
    await render(<WalkScreen />);

    expect(await screen.findByText('오늘은 산책하기 좋은 날이에요. 낮 12시~오후 3시에 나가요!')).toBeTruthy();
    expect(queried()[0]).toEqual({ lat: '37.5665', lng: '126.978' });
    expect(screen.getByText('서울 기준 · 미세먼지 서울 권역')).toBeTruthy();
    // 좋은 시간(12~15시) 막대만 추천
    expect(screen.getByLabelText('12시 85점, 추천')).toBeTruthy();
    expect(screen.getByLabelText('15시 88점')).toBeTruthy();
    expect(screen.getByText('오늘은 밖으로 나가요')).toBeTruthy();

    // 말풍선을 누르면 이유
    await fireEvent.press(screen.getByText('오늘은 산책하기 좋은 날이에요. 낮 12시~오후 3시에 나가요!'));
    expect(screen.getByText('쌀쌀해요. 체온을 잘 지켜 줘요.')).toBeTruthy();

    await fireEvent.press(screen.getByText('내 위치로 보기'));
    expect(await screen.findByText('오늘은 비가 와요.')).toBeTruthy();
    expect(screen.getByText('내 위치 기준 · 미세먼지 서울 권역')).toBeTruthy();
    // 나쁜 날은 실내 동반 장소로
    await fireEvent.press(screen.getByText('문화시설'));
    expect(router.navigate).toHaveBeenCalledWith({ pathname: '/search', params: { category: 'CULTURE', t: expect.any(String) } });
  });

  test('이미 허락했으면 내 위치로 받고, 못 받으면 서울로 다시 받는다', async () => {
    getForegroundPermissionsAsync.mockResolvedValueOnce({ granted: true });
    const { getLastKnownPositionAsync } = jest.requireMock('expo-location');
    getLastKnownPositionAsync.mockResolvedValueOnce({ coords: { latitude: 51.5, longitude: -0.1 } });
    fetchMock.mockImplementation(async (url: string) => (String(url).includes('lat=51.5') ? unavailable : ok(walkForecast())));
    await render(<WalkScreen />);

    expect(await screen.findByText('내 위치의 예보를 받지 못해 서울 기준으로 보여 드려요.')).toBeTruthy();
    expect(queried().map((q) => q.lat)).toEqual(['51.5', '37.5665']);
  });

  test('홈 카드는 예보를 못 받으면 숨는다', async () => {
    fetchMock.mockResolvedValue(unavailable);
    await render(<WalkCard />);
    await waitFor(() => expect(fetchMock).toHaveBeenCalled());
    expect(screen.queryByTestId('walk-card')).toBeNull();
  });

  test('홈 카드: 날짜를 고르면 그날 예보로, 자세히 보기는 산책 화면', async () => {
    fetchMock.mockResolvedValue(
      ok(walkForecast([walkDay(), walkDay({ date: '2026-12-18', grade: 'BAD', gradeLabel: '나쁨', minTemperature: -9, maxTemperature: -3, bestTime: null })]))
    );
    await render(<WalkCard />);

    expect(await screen.findByTestId('walk-card')).toBeTruthy();
    expect(screen.getByText(/좋은 시간/)).toBeTruthy();
    await fireEvent.press(screen.getByRole('tab', { name: '내일 나쁨' }));
    expect(screen.getByRole('tab', { name: '내일 나쁨' }).props.accessibilityState.selected).toBe(true);
    expect(screen.queryByText(/좋은 시간/)).toBeNull();

    await fireEvent.press(screen.getByText('시간별 예보 자세히 보기'));
    expect(router.push).toHaveBeenCalledWith('/walk');
  });
});
