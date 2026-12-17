import { act, fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { Alert } from 'react-native';
import MyScreen from '@/app/(tabs)/my';
import AccountScreen from '@/app/account';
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
});
