import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import ReviewFormScreen from '@/app/place/[id]/review';
import { review } from '../test-utils/reviews';

let mockParams: Record<string, string> = {};
const mockSession = { user: { id: 'u1' }, requiresPasswordChange: false };

jest.mock('expo-router', () => {
  const { View } = jest.requireActual('react-native');
  return {
    router: { push: jest.fn(), back: jest.fn() },
    useLocalSearchParams: () => mockParams,
    Stack: { Screen: () => <View /> },
  };
});
jest.mock('@/auth/useSession', () => ({ useSession: () => mockSession }));
jest.mock('expo-image-picker', () => ({
  launchImageLibraryAsync: jest.fn(async () => ({
    canceled: false,
    assets: [{ uri: 'file:///big.jpg', width: 4000, height: 3000 }],
  })),
}));
jest.mock('expo-image-manipulator', () => {
  const saveAsync = jest.fn(async () => ({ uri: 'file:///small.jpg', width: 1600, height: 1200 }));
  return {
    SaveFormat: { JPEG: 'jpeg' },
    ImageManipulator: { manipulate: jest.fn(() => ({ renderAsync: async () => ({ saveAsync }) })) },
  };
});

jest.mock('expo-file-system', () => ({
  File: class {
    uri: string;
    constructor(uri: string) {
      this.uri = uri;
    }
  },
}));

const { router } = jest.requireMock('expo-router');
const { ImageManipulator } = jest.requireMock('expo-image-manipulator');

const ok = (data: unknown) => ({ ok: true, status: 200, json: async () => ({ success: true, data, error: null }) });
const pets = [
  { id: 'pet0', name: '나비', sizeCategory: 'MEDIUM', representative: false },
  { id: 'pet1', name: '콩이', sizeCategory: 'SMALL', representative: true },
];

describe('<ReviewFormScreen />', () => {
  const fetchMock = jest.fn();
  const sent = (method: string, path: string) =>
    fetchMock.mock.calls.find(([u, init]) => String(u).endsWith(path) && init.method === method)?.[1];

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('새 리뷰: 별점·내용 확인 → 사진을 줄여 올리고 → 대표 반려동물과 같이 다녀왔어요를 함께 등록', async () => {
    mockParams = { id: 'p1', name: '멍멍 카페' };
    const appendSpy = jest.spyOn(FormData.prototype, 'append');
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (String(url).endsWith('/pets')) return ok(pets);
      if (String(url).endsWith('/review-images')) return ok({ imageUrl: '/img.jpg', thumbnailUrl: '/img_t.jpg' });
      if (String(url).endsWith('/reviews') && init.method === 'POST') return ok(review());
      throw new Error(`unexpected ${url}`);
    });
    await render(<ReviewFormScreen />);

    await fireEvent.press(screen.getByText('리뷰 등록'));
    expect(screen.getByText('별점을 골라 주세요.')).toBeTruthy();
    expect(sent('POST', '/reviews')).toBeUndefined();

    await fireEvent.press(screen.getByLabelText('별 5개'));
    await fireEvent.changeText(screen.getByLabelText('리뷰 내용'), '  대형견도 편해요 ');
    await fireEvent.press(screen.getByText('사진 고르기'));
    expect(await screen.findByLabelText('사진 빼기')).toBeTruthy();

    await fireEvent(await screen.findByLabelText('같이 다녀왔어요'), 'valueChange', true);
    expect(screen.getByRole('radio', { name: '콩이 · 소형견' }).props.accessibilityState.selected).toBe(true);
    await fireEvent.press(screen.getByText('실내 함께 들어갔어요'));

    await fireEvent.press(screen.getByText('리뷰 등록'));
    await waitFor(() => expect(router.back).toHaveBeenCalled());

    expect(ImageManipulator.manipulate).toHaveBeenCalledWith('file:///big.jpg', { maxWidth: 1600, maxHeight: 1600 });
    const form = sent('POST', '/review-images')?.body as FormData;
    expect(form).toBeInstanceOf(FormData);
    // 기기의 Expo fetch는 expo-file-system File(내용을 읽을 수 있는 파일)을 받아야 보낸다
    expect(appendSpy).toHaveBeenCalledWith('file', expect.objectContaining({ uri: 'file:///small.jpg' }));
    expect(JSON.parse(String(sent('POST', '/reviews')?.body))).toEqual({
      placeId: 'p1',
      rating: 5,
      content: '대형견도 편해요',
      imageUrl: '/img.jpg',
      visit: { petId: 'pet1', indoor: 'YES' },
    });
  });

  test('수정: 내 리뷰를 불러와 사진을 빼고 같이 다녀왔어요를 끄면 그대로 서버에 알린다', async () => {
    mockParams = { id: 'p1', name: '멍멍 카페', reviewId: 'r1' };
    const mine = review({
      id: 'r1',
      userId: 'u1',
      imageUrl: '/a.jpg',
      thumbnailUrl: '/a_t.jpg',
      visit: { petSize: 'SMALL', petWeightKg: 4, indoor: 'YES' },
    });
    fetchMock.mockImplementation(async (url: string, init: RequestInit) => {
      if (String(url).endsWith('/pets')) return ok(pets);
      if (String(url).endsWith('/users/me/reviews')) return ok([mine]);
      if (String(url).endsWith('/reviews/r1') && init.method === 'PUT') return ok(mine);
      throw new Error(`unexpected ${url}`);
    });
    await render(<ReviewFormScreen />);

    expect(await screen.findByText('지금 기록: 소형견과 다녀왔어요 · 실내 함께. 반려동물을 고르면 지금 크기·체중으로 다시 기록해요.')).toBeTruthy();
    expect(screen.getByDisplayValue('넓고 좋아요')).toBeTruthy();

    await fireEvent.press(screen.getByLabelText('사진 빼기'));
    await fireEvent(screen.getByLabelText('같이 다녀왔어요'), 'valueChange', false);
    await fireEvent.press(screen.getByText('수정하기'));
    await waitFor(() => expect(router.back).toHaveBeenCalled());

    expect(JSON.parse(String(sent('PUT', '/reviews/r1')?.body))).toEqual({
      rating: 4,
      content: '넓고 좋아요',
      imageUrl: '',
      removeVisit: true,
    });
    expect(sent('POST', '/review-images')).toBeUndefined();
  });
});
