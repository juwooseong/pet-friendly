import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import RecommendationsScreen from '@/app/recommendations';
import { RecommendSection } from '@/components/RecommendSection';
import { groupItems, readCoords, reasonChips, recommendDistance, recommendSummary, type Recommendation, type RecommendItem } from '@/places/recommend';
import { place } from '../test-utils/places';

jest.mock('expo-router', () => ({
  router: { push: jest.fn(), navigate: jest.fn() },
  useLocalSearchParams: jest.fn(() => ({})),
}));
jest.mock('expo-location', () => ({
  getForegroundPermissionsAsync: jest.fn(async () => ({ granted: false })),
  getLastKnownPositionAsync: jest.fn(async () => null),
}));
jest.mock('@/places/location', () => ({
  ...jest.requireActual('@/places/location'),
  getCurrentCoords: jest.fn(async () => ({ coords: { latitude: 35.1, longitude: 129.04 }, fallbackReason: null })),
}));
let mockSession: unknown = null;
jest.mock('@/auth/useSession', () => ({ useSession: () => mockSession }));

const { router, useLocalSearchParams } = jest.requireMock('expo-router');
const { getForegroundPermissionsAsync, getLastKnownPositionAsync } = jest.requireMock('expo-location');

const item = (i: number, over: Partial<RecommendItem> = {}): RecommendItem => ({
  place: place({ id: `p${i}`, name: `장소${i}`, distanceKm: 0.43 }),
  score: 90 - i,
  reasons: ['NEAR'],
  group: 'NEAR',
  ...over,
});
const rec = (over: Partial<Recommendation> = {}): Recommendation => ({
  mode: 'GUEST',
  pet: null,
  weather: { grade: 'GOOD', gradeLabel: '좋음' },
  radiusKm: 10,
  expanded: false,
  places: Array.from({ length: 10 }, (_, i) => item(i)),
  ...over,
});
const ok = (data: unknown) => ({ ok: true, status: 200, json: async () => ({ success: true, data, error: null }) });
const fail = { ok: false, status: 500, json: async () => ({ success: false, data: null, error: { message: '잠시 후 다시 시도해 주세요.' } }) };

describe('맞춤 추천 규칙 (TSK-APP-010, 웹과 같음)', () => {
  test('거리·이유 태그·요약·묶음·좌표 읽기', () => {
    expect(recommendDistance(0.432)).toBe('430m');
    expect(recommendDistance(6.27)).toBe('6.3km');
    const pet = { name: '콩이', sizeCategory: 'SMALL' as const, weightKg: 6.2 };
    expect(
      reasonChips(item(1, { reasons: ['SIZE_OK', 'NEAR', 'RAINY_INDOOR', 'FRESH'] }), { pet }).map((c) => [c.label, c.tone])
    ).toEqual([['소형견 OK', 'mint'], ['430m', 'stone'], ['비 오는 날 실내', 'amber']]);
    expect(recommendSummary(rec({ mode: 'PET', pet, weather: { grade: 'BAD', gradeLabel: '나쁨' } }))).toBe(
      '소형견 · 6.2kg · 내 위치 10km 안 · 산책 예보 나쁨, 실내 먼저'
    );
    expect(groupItems([item(1, { group: 'MORE' }), item(2, { group: 'RAINY_INDOOR' })]).map((g) => g.group)).toEqual(['RAINY_INDOOR', 'MORE']);
    expect(readCoords('35.1', '129')).toEqual({ latitude: 35.1, longitude: 129 });
    expect(readCoords('10', '129')).toBeNull();
    expect(readCoords(undefined, undefined)).toBeNull();
  });
});

describe('맞춤 추천 화면 (TSK-APP-010)', () => {
  const fetchMock = jest.fn();
  const queried = () => fetchMock.mock.calls.map(([u]) => Object.fromEntries(new URL(String(u)).searchParams));

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    mockSession = null;
    useLocalSearchParams.mockReturnValue({});
  });

  test('홈: 권한 창 없이 서울시청 기준 5곳, 전체 보기로 좌표를 넘기고 카드는 상세로', async () => {
    fetchMock.mockResolvedValue(ok(rec()));
    await render(<RecommendSection />);
    expect(await screen.findByText('오늘 가기 좋은 곳')).toBeTruthy();
    expect(screen.getByTestId('recommend-summary').props.children).toBe('서울시청 10km 안 · 산책하기 좋은 날');
    expect(queried()[0]).toEqual({ lat: '37.5665', lng: '126.978' });
    expect(screen.getAllByTestId(/^recommend-p\d$/)).toHaveLength(5);
    expect(screen.getByTestId('recommend-login')).toBeTruthy();

    await fireEvent.press(screen.getByText('전체 10곳'));
    expect(router.push).toHaveBeenCalledWith({
      pathname: '/recommendations',
      params: { lat: '37.5665', lng: '126.978', seoul: '1' },
    });
    await fireEvent.press(screen.getByTestId('recommend-p0'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]', params: { id: 'p0', name: '장소0' } });
  });

  test('홈: "내 위치로 다시 고르기"를 누를 때만 위치를 묻고 그곳으로 다시 받는다', async () => {
    fetchMock.mockResolvedValue(ok(rec()));
    await render(<RecommendSection />);
    await fireEvent.press(await screen.findByText('내 위치로 다시 고르기'));
    await waitFor(() => expect(queried().at(-1)).toEqual({ lat: '35.1', lng: '129.04' }));
    await waitFor(() => expect(screen.getByTestId('recommend-summary').props.children).toContain('내 위치 10km 안'));
    expect(screen.queryByTestId('recommend-locate')).toBeNull();
  });

  test('홈: 이미 허락했고 반려동물이 있으면 이름 제목, 넓혔으면 안내, 로그인 안내 없음', async () => {
    getForegroundPermissionsAsync.mockResolvedValueOnce({ granted: true });
    getLastKnownPositionAsync.mockResolvedValueOnce({ coords: { latitude: 35.1, longitude: 129.04 } });
    mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
    fetchMock.mockResolvedValue(
      ok(rec({ mode: 'PET', pet: { name: '콩이', sizeCategory: 'SMALL', weightKg: 6.2 }, expanded: true, radiusKm: 30 }))
    );
    await render(<RecommendSection />);
    expect(await screen.findByText('콩이에게 맞는 곳')).toBeTruthy();
    expect(queried()[0]).toEqual({ lat: '35.1', lng: '129.04' });
    expect(screen.getByTestId('recommend-expanded')).toBeTruthy();
    expect(screen.queryByTestId('recommend-login')).toBeNull();
    expect(screen.queryByTestId('recommend-pet')).toBeNull();
  });

  test('홈: 로그인했는데 반려동물이 없으면 등록 안내, 결과가 없으면 탐색 안내', async () => {
    mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
    fetchMock.mockResolvedValue(ok(rec({ mode: 'NO_PET', places: [] })));
    await render(<RecommendSection />);
    await fireEvent.press(await screen.findByTestId('recommend-pet'));
    expect(router.push).toHaveBeenCalledWith('/pet-form');
    expect(screen.getByTestId('recommend-empty')).toBeTruthy();
    expect(screen.queryByText(/전체 \d+곳/)).toBeNull();
  });

  test('홈: 실패하면 다시 시도', async () => {
    fetchMock.mockResolvedValueOnce(fail).mockResolvedValue(ok(rec()));
    await render(<RecommendSection />);
    await fireEvent.press(await screen.findByText('다시 시도'));
    expect(await screen.findByText('전체 10곳')).toBeTruthy();
  });

  test('전체 보기: 넘긴 좌표로 받아 묶음을 정해진 순서로, 행을 누르면 상세로', async () => {
    useLocalSearchParams.mockReturnValue({ lat: '35.1', lng: '129.04' });
    fetchMock.mockResolvedValue(
      ok(
        rec({
          mode: 'PET',
          pet: { name: '콩이', sizeCategory: 'SMALL', weightKg: null },
          weather: { grade: 'BAD', gradeLabel: '나쁨' },
          places: [
            item(1, { group: 'MORE' }),
            item(2, { group: 'RAINY_INDOOR', reasons: ['RAINY_INDOOR', 'SIZE_OK'] }),
            item(3, { group: 'SIZE_CHECK', reasons: ['SIZE_UNKNOWN'] }),
          ],
        })
      )
    );
    await render(<RecommendationsScreen />);
    expect(await screen.findByText('콩이에게 맞는 곳 3곳')).toBeTruthy();
    expect(queried()[0]).toEqual({ lat: '35.1', lng: '129.04' });
    expect(screen.getByTestId('recommend-summary').props.children).toBe('소형견 · 내 위치 10km 안 · 산책 예보 나쁨, 실내 먼저');
    expect(screen.getAllByTestId(/^group-/).map((g) => g.props.testID)).toEqual(['group-RAINY_INDOOR', 'group-SIZE_CHECK', 'group-MORE']);
    expect(screen.getByText('소형견 OK')).toBeTruthy();
    await fireEvent.press(screen.getByTestId('recommend-p2'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]', params: { id: 'p2', name: '장소2' } });
  });

  test('전체 보기: 좌표가 국내 밖이면 서울시청, 결과가 없으면 안내', async () => {
    useLocalSearchParams.mockReturnValue({ lat: '51.5', lng: '-0.1' });
    fetchMock.mockResolvedValue(ok(rec({ places: [] })));
    await render(<RecommendationsScreen />);
    expect(await screen.findByTestId('recommend-empty')).toBeTruthy();
    expect(queried()[0]).toEqual({ lat: '37.5665', lng: '126.978' });
    expect(screen.getByTestId('recommend-summary').props.children).toContain('서울시청');
  });
});
