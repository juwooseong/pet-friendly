import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import LoginScreen from '@/app/login';
import { login } from '@/auth/authService';
import { ApiError } from '@/api/client';

jest.mock('@/auth/authService', () => ({ login: jest.fn() }));
jest.mock('expo-web-browser', () => ({ openBrowserAsync: jest.fn() }));
jest.mock('expo-router', () => ({
  router: { back: jest.fn(), replace: jest.fn(), canGoBack: () => true },
  Link: ({ children }: { children: React.ReactNode }) => {
    const { Text } = jest.requireActual('react-native');
    return <Text>{children}</Text>;
  },
}));

const loginMock = login as jest.Mock;
const { router } = jest.requireMock('expo-router');
const { openBrowserAsync } = jest.requireMock('expo-web-browser');

describe('<LoginScreen />', () => {
  beforeEach(() => jest.clearAllMocks());

  test('비우고 누르면 서버에 보내지 않고 안내한다', async () => {
    await render(<LoginScreen />);
    await fireEvent.press(screen.getByRole('button', { name: '로그인' }));
    expect(await screen.findByText('이메일과 비밀번호를 입력해 주세요.')).toBeTruthy();
    expect(loginMock).not.toHaveBeenCalled();
  });

  test('서버가 거절하면 그 메시지를 보여 주고, 성공하면 이전 화면으로 돌아간다', async () => {
    loginMock.mockRejectedValueOnce(new ApiError(401, '이메일 또는 비밀번호가 올바르지 않습니다.'));
    await render(<LoginScreen />);
    await fireEvent.changeText(screen.getByLabelText('이메일 주소'), 'a@petspot.com');
    await fireEvent.changeText(screen.getByLabelText('비밀번호'), 'wrong');
    await fireEvent.press(screen.getByRole('button', { name: '로그인' }));
    expect(await screen.findByText('이메일 또는 비밀번호가 올바르지 않습니다.')).toBeTruthy();

    loginMock.mockResolvedValueOnce({});
    await fireEvent.press(screen.getByRole('button', { name: '로그인' }));
    await waitFor(() => expect(router.back).toHaveBeenCalled());
    expect(loginMock).toHaveBeenLastCalledWith('a@petspot.com', 'wrong');
  });

  test('비밀번호 찾기는 웹 화면을 연다', async () => {
    await render(<LoginScreen />);
    await fireEvent.press(screen.getByText('비밀번호 찾기'));
    expect(openBrowserAsync).toHaveBeenCalledWith('https://petspot.example/find-password');
  });
});
