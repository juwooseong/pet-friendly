import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import HomeScreen from '@/app/(tabs)/index';
import { place } from '../test-utils/places';

jest.mock('expo-router', () => ({ router: { navigate: jest.fn(), push: jest.fn() } }));
const { router } = jest.requireMock('expo-router');

const jsonResponse = (status: number, body: unknown) =>
  ({ ok: status >= 200 && status < 300, status, json: async () => body }) as Response;

const recommended = (total: number) =>
  jsonResponse(200, {
    success: true,
    data: { content: [place({ id: 'p1', name: '멍멍 카페' })], page: 0, size: 6, totalElements: total, hasNext: true },
    error: null,
  });

describe('<HomeScreen />', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    jest.clearAllMocks();
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('전체 장소 수와 추천 장소, 누르면 상세로', async () => {
    fetchMock.mockResolvedValue(recommended(11757));
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText('함께 갈 수 있는 곳 11,757곳')).toBeTruthy());
    expect(String(fetchMock.mock.calls[0][0])).toContain('size=6');

    await fireEvent.press(screen.getByTestId('place-p1'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/place/[id]', params: { id: 'p1', name: '멍멍 카페' } });
  });

  test('유형 바로가기는 그 유형으로 탐색을 연다', async () => {
    fetchMock.mockResolvedValue(recommended(1));
    await render(<HomeScreen />);
    await fireEvent.press(screen.getByLabelText('동물병원 찾기'));
    expect(router.navigate).toHaveBeenCalledWith({
      pathname: '/search',
      params: expect.objectContaining({ category: 'HOSPITAL' }),
    });
  });

  test('연결에 실패하면 안내와 다시 시도 버튼, 누르면 다시 부른다', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText(/서버에 연결할 수 없어요/)).toBeTruthy());

    fetchMock.mockResolvedValue(recommended(5));
    await fireEvent.press(screen.getByText('다시 시도'));
    await waitFor(() => expect(screen.getByText('함께 갈 수 있는 곳 5곳')).toBeTruthy());
  });
});
