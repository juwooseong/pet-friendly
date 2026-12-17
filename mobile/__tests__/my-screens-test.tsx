import { act, fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { Alert } from 'react-native';
import MyScreen from '@/app/(tabs)/my';
import AccountScreen from '@/app/account';
import FavoritesScreen from '@/app/favorites';
import MyReportsScreen from '@/app/my-reports';
import PlaceReportScreen from '@/app/place/[id]/report';
import PetFormScreen from '@/app/pet-form';
import PetsScreen from '@/app/pets';
import { placeDetail } from '../test-utils/places';

let mockParams: Record<string, string> = {};
const mockSession = {
  user: { id: 'u1', email: 'me@petspot.test', nickname: '콩이아빠', avatarUrl: '/a.png' },
  requiresPasswordChange: false,
};

jest.mock('expo-router', () => {
  const { Text, View } = jest.requireActual('react-native');
  return {
    router: { push: jest.fn(), back: jest.fn(), replace: jest.fn(), navigate: jest.fn() },
    useLocalSearchParams: () => mockParams,
    Stack: { Screen: () => <View /> },
    Link: ({ children }: { children: React.ReactNode }) => <Text>{children}</Text>,
  };
});
jest.mock('@/auth/useSession', () => ({ useSession: () => mockSession }));
jest.mock('@/auth/session', () => ({ updateSessionUser: jest.fn(async () => {}) }));
jest.mock('@/auth/authService', () => ({ logout: jest.fn(), changePassword: jest.fn() }));

const { router } = jest.requireMock('expo-router');
const { updateSessionUser } = jest.requireMock('@/auth/session');
const { changePassword } = jest.requireMock('@/auth/authService');

const ok = (data: unknown) => ({ ok: true, status: 200, json: async () => ({ success: true, data, error: null }) });
const pet = (overrides: Record<string, unknown>) => ({
  id: 'pet1',
  name: '콩이',
  breed: '말티즈',
  gender: 'MALE',
  birthDate: null,
  weightKg: 4.2,
  sizeCategory: 'SMALL',
  neutered: false,
  representative: true,
  photoUrl: null,
  ...overrides,
});

type Route = (path: string, init: RequestInit) => unknown;

describe('마이 화면들', () => {
  const fetchMock = jest.fn();
  const routes = (handler: Route) =>
    fetchMock.mockImplementation(async (url: string, init: RequestInit) =>
      handler(String(url).replace('https://petspot.example/api/v1', ''), init)
    );
  const sent = (method: string, path: string) =>
    fetchMock.mock.calls.find(([u, init]) => String(u).endsWith(path) && init.method === method)?.[1];

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
    mockParams = {};
  });

  test('마이: 요약(대표 반려동물·수)과 메뉴', async () => {
    routes(() =>
      ok({
        userId: 'u1',
        email: 'me@petspot.test',
        nickname: '콩이아빠',
        avatarUrl: null,
        representativePet: { petId: 'pet1', petName: '콩이', breed: '말티즈', weightKg: 4.2, sizeCategory: 'SMALL' },
        petCount: 2,
        favoriteCount: 5,
        reviewCount: 1,
      })
    );
    await render(<MyScreen />);

    expect(await screen.findByText('대표 콩이 · 말티즈 · 4.2kg · 소형견')).toBeTruthy();
    expect(screen.getByLabelText('즐겨찾기 5')).toBeTruthy();
    await fireEvent.press(screen.getByLabelText('내 제보'));
    expect(router.push).toHaveBeenCalledWith('/my-reports');
  });

  test('반려동물: 대표로 지정하면 서버에 알리고 목록을 다시 받는다, 삭제는 묻고 나서', async () => {
    let representative = 'pet1';
    routes((path, init) => {
      if (path === '/pets' && init.method === 'GET')
        return ok([pet({ representative: representative === 'pet1' }), pet({ id: 'pet2', name: '나비', representative: representative === 'pet2' })]);
      if (path === '/pets/pet2/representative') {
        representative = 'pet2';
        return ok(null);
      }
      if (path === '/pets/pet2' && init.method === 'DELETE') return ok(null);
      throw new Error(path);
    });
    const alertSpy = jest.spyOn(Alert, 'alert');
    await render(<PetsScreen />);

    await fireEvent.press(await screen.findByText('대표로 지정'));
    await waitFor(() => expect(sent('PATCH', '/pets/pet2/representative')).toBeTruthy());
    // 다시 받은 목록에서는 콩이가 대표가 아니다
    await waitFor(() => expect(screen.getAllByText('대표로 지정')).toHaveLength(1));

    await fireEvent.press(screen.getAllByText('삭제')[1]);
    expect(sent('DELETE', '/pets/pet2')).toBeUndefined();
    await act(async () => {
      await alertSpy.mock.calls[0][2]!.find((b) => b.style === 'destructive')!.onPress!();
    });
    expect(sent('DELETE', '/pets/pet2')).toBeTruthy();
  });

  test('반려동물 등록: 빈 칸 안내, 체중으로 크기 미리 보기, 등록하면 돌아간다', async () => {
    routes((path, init) => (path === '/pets' && init.method === 'POST' ? ok(pet({})) : ok([])));
    await render(<PetFormScreen />);

    await fireEvent.press(screen.getByText('등록'));
    expect(screen.getByText('이름을 적어 주세요.')).toBeTruthy();

    await fireEvent.changeText(screen.getByLabelText('이름'), '나비');
    await fireEvent.changeText(screen.getByLabelText('품종'), '믹스');
    await fireEvent.press(screen.getByText('여아'));
    await fireEvent.changeText(screen.getByLabelText('체중 (kg)'), '12.5');
    expect(screen.getByText('중형견으로 등록돼요 (10kg 이하 소형, 20kg 이하 중형)')).toBeTruthy();
    await fireEvent.press(screen.getByText('등록'));

    await waitFor(() => expect(router.back).toHaveBeenCalled());
    expect(JSON.parse(String(sent('POST', '/pets')?.body))).toEqual({
      name: '나비',
      breed: '믹스',
      gender: 'FEMALE',
      birthDate: null,
      weightKg: 12.5,
      neutered: false,
      photoUrl: null,
    });
  });

  test('제보: 지금 값이 채워져 있고, 고친 칸만 보내고, 고맙다고 한다', async () => {
    mockParams = { id: 'p1' };
    routes((path, init) => {
      if (path === '/places/p1') return ok(placeDetail({ id: 'p1', name: '멍멍 카페', allowedSizes: ['SMALL'], isIndoorAllowed: false }));
      if (path === '/places/p1/reports' && init.method === 'POST') return ok({});
      throw new Error(path);
    });
    await render(<PlaceReportScreen />);

    const small = await screen.findByRole('checkbox', { name: '소형견' });
    expect(small.props.accessibilityState.checked).toBe(true);
    await fireEvent.press(screen.getByText('제보 보내기'));
    expect(screen.getByText('지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.')).toBeTruthy();

    await fireEvent.press(screen.getByRole('checkbox', { name: '중형견' }));
    await fireEvent.press(screen.getAllByText('가능')[0]);
    await fireEvent.press(screen.getByText('제보 보내기'));

    expect(await screen.findByText('제보를 받았어요. 고마워요!')).toBeTruthy();
    expect(JSON.parse(String(sent('POST', '/places/p1/reports')?.body))).toEqual({
      type: 'POLICY',
      policy: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: true },
    });
  });

  test('회원 정보: 닉네임을 바꾸면 프로필 사진은 그대로 보내고 저장된 회원 정보도 바꾼다', async () => {
    routes((path, init) => (path === '/users/me' && init.method === 'PUT' ? ok({ nickname: '나비엄마' }) : ok(null)));
    await render(<AccountScreen />);

    await fireEvent.changeText(screen.getByLabelText('닉네임'), ' 나비엄마 ');
    await fireEvent.press(screen.getByText('닉네임 저장'));

    await waitFor(() => expect(updateSessionUser).toHaveBeenCalledWith({ nickname: '나비엄마' }));
    expect(JSON.parse(String(sent('PUT', '/users/me')?.body))).toEqual({ nickname: '나비엄마', avatarUrl: '/a.png' });
    expect(screen.getByText('닉네임을 바꿨어요.')).toBeTruthy();
  });

  test('즐겨찾기: 누르면 상세, 하트로 빼면 목록을 다시 받는다', async () => {
    let saved = [
      { favoriteId: 'f1', placeId: 'p1', placeName: '멍멍 카페', category: 'CAFE', categoryName: '카페', address: '서울 마포구',
        imageUrl: null, imageCopyrightType: null, rating: 4.5, reviewCount: 2, createdAt: '2026-12-01T00:00:00', reviewImageUrl: null, reviewThumbnailUrl: null },
    ];
    routes((path, init) => {
      if (path === '/users/me/favorites') return ok(saved);
      if (path === '/favorites/p1' && init.method === 'DELETE') {
        saved = [];
        return ok(null);
      }
      throw new Error(path);
    });
    await render(<FavoritesScreen />);

    await fireEvent.press(await screen.findByLabelText('멍멍 카페'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]', params: { id: 'p1', name: '멍멍 카페' } });

    await fireEvent.press(screen.getByLabelText('멍멍 카페 즐겨찾기 해제'));
    expect(await screen.findByText('아직 저장한 장소가 없어요')).toBeTruthy();
  });

  test('즐겨찾기: 못 받으면 다시 시도할 수 있다', async () => {
    let fail = true;
    routes(() => (fail ? { ok: false, status: 500, json: async () => ({ success: false, data: null, error: { message: '서버 오류' } }) } : ok([])));
    await render(<FavoritesScreen />);
    await screen.findByText('다시 시도');
    fail = false;
    await fireEvent.press(screen.getByText('다시 시도'));
    expect(await screen.findByText('아직 저장한 장소가 없어요')).toBeTruthy();
  });

  test('내 제보: 보낸 값·상태·반영하지 않은 이유', async () => {
    routes(() =>
      ok([
        { id: 'r1', placeId: 'p1', placeName: '멍멍 카페', type: 'POLICY', proposed: { allowedSizes: ['MEDIUM', 'SMALL'], indoorAllowed: true },
          description: '어제 가 봄', status: 'REJECTED', rejectReason: '공식 안내와 달라요', createdAt: '2026-12-01T10:00:00', processedAt: '2026-12-02T10:00:00' },
        { id: 'r2', placeId: 'p2', placeName: '냥냥 공원', type: 'INFO', proposed: { phone: '02-123-4567' },
          description: null, status: 'APPROVED', rejectReason: null, createdAt: '2026-12-03T10:00:00', processedAt: null },
      ])
    );
    await render(<MyReportsScreen />);

    expect(await screen.findByText('반영 안 됨')).toBeTruthy();
    expect(screen.getByText('허용 크기: 소형·중형')).toBeTruthy();
    expect(screen.getByText('실내: 가능')).toBeTruthy();
    expect(screen.getByText('반영하지 않은 이유: 공식 안내와 달라요')).toBeTruthy();
    expect(screen.getByText('반영됨')).toBeTruthy();
    expect(screen.getByText('전화: 02-123-4567')).toBeTruthy();
  });

  test('회원 정보: 비밀번호 규칙·확인이 맞아야 바꾸고, 바꾸면 안내한다', async () => {
    routes(() => ok(null));
    changePassword.mockResolvedValueOnce({});
    await render(<AccountScreen />);

    await fireEvent.changeText(screen.getByLabelText('새 비밀번호'), 'short');
    await fireEvent.changeText(screen.getByLabelText('새 비밀번호 확인'), 'other');
    await fireEvent.press(screen.getByRole('button', { name: '비밀번호 바꾸기' }));
    expect(screen.getByText('비밀번호가 일치하지 않습니다.')).toBeTruthy();
    expect(changePassword).not.toHaveBeenCalled();

    await fireEvent.changeText(screen.getByLabelText('새 비밀번호'), 'Newpass1!');
    await fireEvent.changeText(screen.getByLabelText('새 비밀번호 확인'), 'Newpass1!');
    await fireEvent.press(screen.getByRole('button', { name: '비밀번호 바꾸기' }));
    expect(await screen.findByText('비밀번호를 바꿨어요. 다른 기기에서는 다시 로그인해야 해요.')).toBeTruthy();
    expect(changePassword).toHaveBeenCalledWith('Newpass1!', 'Newpass1!');
  });
});
