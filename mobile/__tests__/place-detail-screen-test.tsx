import { act, fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { Alert, Linking, Share } from 'react-native';
import PlaceDetailScreen from '@/app/place/[id]/index';
import { placeDetail } from '../test-utils/places';
import { review } from '../test-utils/reviews';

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
    let favorited = false;
    routes((path, init) => {
      if (path === '/places/p1') return ok(placeDetail({ id: 'p1' }));
      if (path === '/favorites/p1' && init.method === 'GET') return ok({ placeId: 'p1', favorited });
      if (path === '/favorites/p1' && init.method === 'POST') {
        favorited = true;
        return ok({});
      }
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

  test('리뷰 목록: 내 리뷰는 수정·삭제, 지우면 목록과 평점을 다시 받는다', async () => {
    mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
    const alertSpy = jest.spyOn(Alert, 'alert');
    let deleted = false;
    routes((path, init) => {
      if (path === '/places/p1') return ok(placeDetail({ id: 'p1', name: '멍멍 카페' }));
      if (path === '/places/p1/reviews') {
        const others = review({ id: 'r1', userNickname: '나비맘', visit: { petSize: 'SMALL', petWeightKg: 3, indoor: 'YES' } });
        return ok(deleted ? [others] : [review({ id: 'r2', userId: 'u1', userNickname: '나' }), others]);
      }
      if (path === '/reviews/r2' && init.method === 'DELETE') {
        deleted = true;
        return ok(null);
      }
      if (path === '/favorites/p1') return ok({ favorited: false });
      return emptyPage;
    });
    await render(<PlaceDetailScreen />);

    expect(await screen.findByText('내 리뷰 수정')).toBeTruthy();
    expect(screen.getByText('소형견과 다녀왔어요')).toBeTruthy();
    expect(screen.getAllByLabelText('리뷰 삭제')).toHaveLength(1);

    await fireEvent.press(screen.getByLabelText('리뷰 수정'));
    expect(router.push).toHaveBeenCalledWith({
      pathname: '/place/[id]/review',
      params: { id: 'p1', name: '멍멍 카페', reviewId: 'r2' },
    });

    const placeCalls = () => fetchMock.mock.calls.filter(([u]) => String(u).endsWith('/places/p1')).length;
    const before = placeCalls();
    await fireEvent.press(screen.getByLabelText('리뷰 삭제'));
    const buttons = alertSpy.mock.calls[0][2]!;
    await act(async () => {
      await buttons.find((b) => b.style === 'destructive')!.onPress!();
    });

    await waitFor(() => expect(screen.getByText('리뷰 쓰기')).toBeTruthy());
    expect(screen.queryByLabelText('리뷰 삭제')).toBeNull();
    expect(placeCalls()).toBeGreaterThan(before);
  });

  test('없는 장소면 안내', async () => {
    routes(() => fail(404));
    await render(<PlaceDetailScreen />);
    expect(await screen.findByText('장소 정보를 찾을 수 없어요')).toBeTruthy();
  });

  describe('정보 최신성 (TSK-APP-009)', () => {
    const detailWith = (overrides: Record<string, unknown>, confirm?: () => unknown) =>
      routes((path, init) => {
        if (path === '/places/p1') return ok(placeDetail({ id: 'p1', name: '멍멍 카페', ...overrides }));
        if (path === '/places/p1/confirmations' && init.method === 'POST' && confirm) return confirm();
        return emptyPage;
      });

    test('오래된 정보면 위쪽 안내와 배지, 마지막 확인일을 보여 준다', async () => {
      detailWith({ lastCheckedAt: '2024-01-01T00:00:00+09:00', lastCheckedBy: 'OFFICIAL', stale: true });
      await render(<PlaceDetailScreen />);

      expect(await screen.findByTestId('stale-notice')).toBeTruthy();
      expect(screen.getByTestId('last-checked').props.children).toContain('공식 정보');
    });

    test('확인일이 없으면 정보 없음, 오래된 정보 안내는 없다', async () => {
      detailWith({ lastCheckedAt: null, lastCheckedBy: null, stale: false });
      await render(<PlaceDetailScreen />);

      expect(await screen.findByText('마지막 확인일 정보 없음')).toBeTruthy();
      expect(screen.queryByTestId('stale-notice')).toBeNull();
    });

    test('로그인하면 "그대로예요"가 확인 API를 부르고 확인일을 응답으로 바꾼다', async () => {
      mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
      detailWith({ lastCheckedAt: '2024-01-01T00:00:00+09:00', lastCheckedBy: 'OFFICIAL', stale: true }, () =>
        ok({ lastCheckedAt: new Date().toISOString(), lastCheckedBy: 'VISITOR', stale: false, alreadyConfirmedToday: false })
      );
      await render(<PlaceDetailScreen />);

      await fireEvent.press(await screen.findByTestId('confirm-same'));

      expect(await screen.findByText('마지막 확인 오늘 · 방문자 확인')).toBeTruthy();
      expect(screen.getByTestId('confirm-result').props.children).toContain('고마워요');
      expect(screen.queryByTestId('stale-notice')).toBeNull();
      expect(screen.queryByTestId('confirm-same')).toBeNull();
    });

    test('하루 한도(429)면 서버 문구를 보여 주고 버튼은 그대로', async () => {
      mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
      detailWith({}, () => ({
        ok: false,
        status: 429,
        json: async () => ({ success: false, data: null, error: '정보 확인은 하루 30곳까지 할 수 있어요. 내일 다시 눌러 주세요.' }),
      }));
      await render(<PlaceDetailScreen />);

      await fireEvent.press(await screen.findByTestId('confirm-same'));
      expect(await screen.findByText(/하루 30곳까지/)).toBeTruthy();
      expect(screen.getByTestId('confirm-same')).toBeTruthy();
    });

    test('로그인 전 "그대로예요"는 로그인 화면으로, "달라졌어요"도 로그인 화면으로', async () => {
      detailWith({});
      await render(<PlaceDetailScreen />);

      await fireEvent.press(await screen.findByTestId('confirm-same'));
      await fireEvent.press(screen.getByTestId('confirm-changed'));

      expect(router.push).toHaveBeenNthCalledWith(1, '/login');
      expect(router.push).toHaveBeenNthCalledWith(2, '/login');
      expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/confirmations'))).toBe(false);
    });

    test('로그인하면 "달라졌어요"가 제보 화면으로', async () => {
      mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };
      routes((path) => {
        if (path === '/places/p1') return ok(placeDetail({ id: 'p1', name: '멍멍 카페' }));
        if (path === '/favorites/p1') return ok({ favorited: false });
        return emptyPage;
      });
      await render(<PlaceDetailScreen />);

      await waitFor(() => expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/favorites/p1'))).toBe(true));
      await fireEvent.press(await screen.findByTestId('confirm-changed'));

      expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]/report', params: { id: 'p1' } });
    });
  });
});
