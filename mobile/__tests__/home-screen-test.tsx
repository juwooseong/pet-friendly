import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import HomeScreen from '@/app/(tabs)/index';

const jsonResponse = (status: number, body: unknown) =>
  ({ ok: status >= 200 && status < 300, status, json: async () => body }) as Response;

describe('<HomeScreen />', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('서버에서 받은 장소 수를 보여 준다', async () => {
    fetchMock.mockResolvedValue(jsonResponse(200, { success: true, data: { totalElements: 11757 }, error: null }));
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText('함께 갈 수 있는 곳 11,757곳')).toBeTruthy());
  });

  test('연결에 실패하면 안내와 다시 시도 버튼, 누르면 다시 부른다', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));
    await render(<HomeScreen />);
    await waitFor(() => expect(screen.getByText(/서버에 연결할 수 없어요/)).toBeTruthy());

    fetchMock.mockResolvedValue(jsonResponse(200, { success: true, data: { totalElements: 5 }, error: null }));
    fireEvent.press(screen.getByText('다시 시도'));
    await waitFor(() => expect(screen.getByText('함께 갈 수 있는 곳 5곳')).toBeTruthy());
  });
});
