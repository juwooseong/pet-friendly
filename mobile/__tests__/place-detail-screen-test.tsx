import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { Linking, Share } from 'react-native';
import PlaceDetailScreen from '@/app/place/[id]/index';
import { placeDetail } from '../test-utils/places';

let mockSession: { user: { id: string }; requiresPasswordChange: boolean } | null = null;

jest.mock('expo-router', () => {
  const { View } = jest.requireActual('react-native');
  return {
    router: { push: jest.fn() },
    useLocalSearchParams: () => ({ id: 'p1', name: '멍멍 카페' }),
    Stack: { Screen: () => <View /> },
  };
});
jest.mock('expo-web-browser', () => ({ openBrowserAsync: jest.fn() }));
jest.mock('@/auth/useSession', () => ({ useSession: () => mockSession }));

const { router } = jest.requireMock('expo-router');

const ok = (data: unknown) => ({ ok: true, status: 200, json: async () => ({ success: true, data, error: null }) });
const fail = (status: number) => ({
  ok: false,
  status,
  json: async () => ({ success: false, data: null, error: '장소를 찾을 수 없습니다.' }),
});
const emptyPage = ok({ content: [], page: 0, size: 4, totalElements: 0, hasNext: false });

type Route = (url: string, init: RequestInit) => unknown;

describe('<PlaceDetailScreen />', () => {
  const fetchMock = jest.fn();
  const routes = (handler: Route) =>
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      const path = String(url).replace('https://petspot.example/api/v1', '');
      return handler(path, init);
    });

  beforeEach(() => {
    jest.clearAllMocks();
    mockSession = null;
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('동반 수칙·방문자 기록을 보여 주고, 로그인 전 즐겨찾기는 로그인 화면으로', async () => {
    routes((path) => {
      if (path === '/places/p1')
        return ok(
          placeDetail({
            id: 'p1',
            name: '멍멍 카페',
            allowedSizes: ['SMALL'],
            petPolicyDetail: { leashRequired: true },
            visitSummary: { count: 2, sizeCounts: { SMALL: 2, MEDIUM: 0, LARGE: 0 }, indoorYes: 0, indoorNo: 1, maxWeightKg: null },
          })
        );
      return emptyPage;
    });
    await render(<PlaceDetailScreen />);

    expect(await screen.findByText('목줄 필수')).toBeTruthy();
    expect(screen.getByText('소형견')).toBeTruthy();
    expect(screen.getByText('방문자 기록 2건')).toBeTruthy();
    expect(screen.getByText('소형 2가 다녀갔어요')).toBeTruthy();

    await fireEvent.press(screen.getByTestId('favorite-button'));
    expect(router.push).toHaveBeenCalledWith('/login');
  });

  test('동물병원은 진료 정보와 전화하기, 근처 병원에서 자기 자신은 뺀다', async () => {
    const openURL = jest.spyOn(Linking, 'openURL').mockResolvedValue(undefined);
    routes((path) => {
      if (path === '/places/p1')
        return ok(
          placeDetail({
            id: 'p1',
            name: '24시 동물병원',
            category: 'HOSPITAL',
            phone: '02-123-4567',
            operatingHours: '진료 시간: 매일 00:00~24:00',
            dataSource: 'MOIS',
          })
        );
      return ok({
        content: [placeDetail({ id: 'p1', name: '24시 동물병원' }), placeDetail({ id: 'h2', name: '옆 동물병원' })],
        page: 0,
        size: 4,
        totalElements: 2,
        hasNext: false,
      });
    });
    await render(<PlaceDetailScreen />);

    expect(await screen.findByText('진료 정보')).toBeTruthy();
    expect(screen.getByText('24시')).toBeTruthy();
    expect(screen.queryByText('반려동물 동반 수칙')).toBeNull();
    await fireEvent.press(screen.getByLabelText('전화하기 02-123-4567'));
    expect(openURL).toHaveBeenCalledWith('tel:021234567');

    await waitFor(() => expect(screen.getByText('옆 동물병원')).toBeTruthy());
    expect(screen.queryByTestId('place-p1')).toBeNull();
    const nearbyQuery = new URL(String(fetchMock.mock.calls.find(([u]) => String(u).includes('HOSPITAL'))[0])).searchParams;
    expect(Object.fromEntries(nearbyQuery)).toMatchObject({ radiusKm: '5', size: '4' });
  });

  test('로그인했으면 즐겨찾기 상태를 받아 오고, 누르면 서버에 반영된 뒤에 바뀐다', async () => {
    mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
    routes((path, init) => {
      if (path === '/places/p1') return ok(placeDetail({ id: 'p1' }));
      if (path === '/favorites/p1' && init.method === 'GET') return ok({ placeId: 'p1', favorited: false });
      if (path === '/favorites/p1' && init.method === 'POST') return ok({});
      return emptyPage;
    });
    await render(<PlaceDetailScreen />);

    await waitFor(() => expect(screen.getByLabelText('즐겨찾기에 담기')).toBeTruthy());
    await fireEvent.press(screen.getByTestId('favorite-button'));
    await waitFor(() => expect(screen.getByLabelText('즐겨찾기 해제')).toBeTruthy());
    expect(fetchMock.mock.calls.some(([u, init]) => String(u).endsWith('/favorites/p1') && init.method === 'POST')).toBe(true);
  });

  test('공유는 기기 공유 창에 이름·주소·웹 주소', async () => {
    const shareSpy = jest.spyOn(Share, 'share').mockResolvedValue({ action: 'sharedAction', activityType: undefined });
    routes((path) => (path === '/places/p1' ? ok(placeDetail({ id: 'p1', name: '멍멍 카페', address: '서울 마포구' })) : emptyPage));
    await render(<PlaceDetailScreen />);

    await fireEvent.press(await screen.findByLabelText('공유하기'));
    expect(shareSpy).toHaveBeenCalledWith({
      message: '[PetSpot] 멍멍 카페\n서울 마포구\nhttps://petspot.example/place/p1',
      title: '멍멍 카페',
    });
  });

  test('없는 장소면 안내', async () => {
    routes(() => fail(404));
    await render(<PlaceDetailScreen />);
    expect(await screen.findByText('장소 정보를 찾을 수 없어요')).toBeTruthy();
  });
});
