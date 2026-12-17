import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import SearchScreen from '@/app/(tabs)/search';
import { place } from '../test-utils/places';

let mockParams: Record<string, string> = {};
let mockPet: { id: string; name: string; sizeCategory: string; representative: boolean } | null = null;

jest.mock('expo-router', () => ({
  router: { push: jest.fn() },
  useLocalSearchParams: () => mockParams,
}));
jest.mock('@/places/useRepresentativePet', () => ({ useRepresentativePet: () => mockPet }));
jest.mock('@/places/location', () => ({
  ...jest.requireActual('@/places/location'),
  getCurrentCoords: jest.fn(async () => ({ coords: { latitude: 37.5665, longitude: 126.978 }, fallbackReason: 'denied' })),
}));

const results = (total: number) => ({
  ok: true,
  status: 200,
  json: async () => ({
    success: true,
    data: { content: [place({ id: 'p1' })], page: 0, size: 20, totalElements: total, hasNext: false },
    error: null,
  }),
});

const lastQuery = (fetchMock: jest.Mock) =>
  Object.fromEntries(new URL(String(fetchMock.mock.calls.at(-1)[0])).searchParams);

describe('<SearchScreen />', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    mockParams = {};
    mockPet = null;
    fetchMock.mockReset();
    fetchMock.mockResolvedValue(results(12));
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('홈 바로가기 유형으로 찾고, 대표 반려동물 크기를 기본으로 고른다', async () => {
    mockParams = { category: 'CAFE', t: '1' };
    mockPet = { id: 'pet1', name: '콩이', sizeCategory: 'MEDIUM', representative: true };
    await render(<SearchScreen />);

    await waitFor(() => expect(screen.getByText('12곳')).toBeTruthy());
    expect(lastQuery(fetchMock)).toMatchObject({ category: 'CAFE', sizeCategory: 'MEDIUM', page: '0' });
    expect(screen.getByText('콩이')).toBeTruthy();

    // 크기를 끄면 대표 반려동물 안내도 사라진다
    await fireEvent.press(screen.getByLabelText('중형견'));
    await waitFor(() => expect(lastQuery(fetchMock).sizeCategory).toBeUndefined());
    expect(screen.queryByText('콩이')).toBeNull();
  });

  test('동물병원을 고르면 크기 칩을 숨기고 크기 조건을 보내지 않는다', async () => {
    mockPet = { id: 'pet1', name: '콩이', sizeCategory: 'SMALL', representative: true };
    await render(<SearchScreen />);
    await fireEvent.press(screen.getByLabelText('동물병원'));

    await waitFor(() => expect(lastQuery(fetchMock)).toMatchObject({ category: 'HOSPITAL' }));
    expect(lastQuery(fetchMock).sizeCategory).toBeUndefined();
    expect(screen.queryByLabelText('소형견')).toBeNull();
  });

  test('내 근처: 위치 권한을 거절하면 서울 시청 기준으로 찾고 안내한다', async () => {
    await render(<SearchScreen />);
    await fireEvent.press(screen.getByLabelText('내 근처'));

    await waitFor(() => expect(lastQuery(fetchMock)).toMatchObject({ latitude: '37.5665', radiusKm: '3' }));
    expect(screen.getByText(/위치 권한이 없어 서울 시청 근처로/)).toBeTruthy();

    await fireEvent.press(screen.getByLabelText('10km'));
    await waitFor(() => expect(lastQuery(fetchMock)).toMatchObject({ radiusKm: '10' }));
  });
});
