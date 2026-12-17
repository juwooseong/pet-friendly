import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import { Alert } from 'react-native';
import RootLayout from '@/app/_layout';
import ChangePasswordScreen from '@/app/change-password';
import SignupScreen from '@/app/signup';
import { ApiError } from '@/api/client';

let mockSegments: string[] = ['(tabs)'];
let mockSession: { requiresPasswordChange: boolean } | null = null;

jest.mock('expo-router', () => {
  const { Text, View } = jest.requireActual('react-native');
  const Stack = ({ children }: { children: React.ReactNode }) => <View>{children}</View>;
  Stack.Screen = () => <View />;
  return {
    router: { back: jest.fn(), replace: jest.fn(), canGoBack: () => true },
    useSegments: () => mockSegments,
    Stack,
    Link: ({ children }: { children: React.ReactNode }) => <Text>{children}</Text>,
  };
});
jest.mock('expo-splash-screen', () => ({ preventAutoHideAsync: jest.fn(async () => {}), hide: jest.fn() }));
jest.mock('@/auth/useSession', () => ({ useSession: () => mockSession, useSessionLoaded: () => true }));
jest.mock('@/auth/authService', () => ({
  initAuth: jest.fn(async () => {}),
  checkEmail: jest.fn(),
  checkNickname: jest.fn(),
  register: jest.fn(),
  login: jest.fn(),
  changePassword: jest.fn(),
  logout: jest.fn(async () => {}),
}));

const { router } = jest.requireMock('expo-router');
const auth = jest.requireMock('@/auth/authService');

describe('회원가입', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    auth.checkEmail.mockResolvedValue({ available: true });
    auth.checkNickname.mockResolvedValue({ available: true });
  });

  const fill = async (email: string, nickname: string, password: string, confirm = password) => {
    await fireEvent.changeText(screen.getByLabelText('이메일 주소'), email);
    await fireEvent.changeText(screen.getByLabelText('닉네임'), nickname);
    await fireEvent.changeText(screen.getByLabelText('비밀번호'), password);
    await fireEvent.changeText(screen.getByLabelText('비밀번호 확인'), confirm);
  };

  test('입력이 멈추면 중복을 확인하고, 이미 쓰는 이메일이면 가입을 보내지 않는다', async () => {
    auth.checkEmail.mockResolvedValue({ available: false });
    await render(<SignupScreen />);
    await fill('me@petspot.test', '콩이아빠', 'Pass1234!');

    expect(await screen.findByText('이미 사용 중인 이메일입니다.')).toBeTruthy();
    expect(await screen.findByText('사용할 수 있는 닉네임이에요.')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '가입하기' }));
    expect(auth.register).not.toHaveBeenCalled();
  });

  test('규칙에 맞지 않으면 칸마다 알려 준다', async () => {
    await render(<SignupScreen />);
    await fill('me', '콩', 'short', 'other');
    await fireEvent.press(screen.getByRole('button', { name: '가입하기' }));

    expect(screen.getByText('올바른 이메일 형식이 아닙니다.')).toBeTruthy();
    expect(screen.getByText('비밀번호는 8자 이상, 영문/숫자/특수문자를 모두 포함해야 합니다.')).toBeTruthy();
    expect(screen.getByText('비밀번호가 일치하지 않습니다.')).toBeTruthy();
    expect(auth.register).not.toHaveBeenCalled();
  });

  test('가입하면 바로 로그인하고 이전 화면으로, 서버가 닉네임을 거절하면 닉네임 칸에', async () => {
    auth.register.mockRejectedValueOnce(new ApiError(409, '이미 사용 중인 닉네임입니다.'));
    await render(<SignupScreen />);
    await fill('me@petspot.test', '콩이아빠', 'Pass1234!');
    await fireEvent.press(screen.getByRole('button', { name: '가입하기' }));
    expect(await screen.findByText('이미 사용 중인 닉네임입니다.')).toBeTruthy();

    auth.register.mockResolvedValueOnce(undefined);
    auth.login.mockResolvedValueOnce({});
    await fireEvent.changeText(screen.getByLabelText('닉네임'), '콩이엄마');
    await fireEvent.press(screen.getByRole('button', { name: '가입하기' }));
    await waitFor(() => expect(router.back).toHaveBeenCalled());
    expect(auth.register).toHaveBeenLastCalledWith('me@petspot.test', 'Pass1234!', '콩이엄마');
    expect(auth.login).toHaveBeenCalledWith('me@petspot.test', 'Pass1234!');
  });

  test('가입은 됐는데 로그인이 안 되면 로그인 화면으로', async () => {
    const alert = jest.spyOn(Alert, 'alert').mockImplementation(() => {});
    auth.register.mockResolvedValueOnce(undefined);
    auth.login.mockRejectedValueOnce(new Error('offline'));
    await render(<SignupScreen />);
    await fill('me@petspot.test', '콩이아빠', 'Pass1234!');
    await fireEvent.press(screen.getByRole('button', { name: '가입하기' }));

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith('/login'));
    expect(alert).toHaveBeenCalledWith('회원가입 완료', '가입되었어요. 로그인해 주세요.');
  });
});

describe('임시 비밀번호 로그인', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockSegments = ['(tabs)'];
    mockSession = null;
  });

  test('바꿔야 하면 변경 화면으로 보내고, 바꾼 뒤 변경 화면에 있으면 홈으로', async () => {
    mockSession = { requiresPasswordChange: true };
    const { rerender } = await render(<RootLayout />);
    expect(router.replace).toHaveBeenCalledWith('/change-password');

    router.replace.mockClear();
    mockSegments = ['change-password'];
    await rerender(<RootLayout />);
    expect(router.replace).not.toHaveBeenCalled();

    mockSession = { requiresPasswordChange: false };
    await rerender(<RootLayout />);
    expect(router.replace).toHaveBeenCalledWith('/');
  });

  test('보통 로그인이면 어디로도 보내지 않는다', async () => {
    mockSession = { requiresPasswordChange: false };
    await render(<RootLayout />);
    expect(router.replace).not.toHaveBeenCalled();
    expect(auth.initAuth).toHaveBeenCalled();
  });

  test('변경 화면: 규칙을 지켜야 보내고, 서버 오류는 보여 주고, 나중에 하면 로그아웃', async () => {
    auth.changePassword.mockRejectedValueOnce(new ApiError(400, '이전 비밀번호와 같아요.'));
    await render(<ChangePasswordScreen />);

    await fireEvent.changeText(screen.getByLabelText('새 비밀번호'), 'short');
    await fireEvent.press(screen.getByRole('button', { name: '비밀번호 바꾸기' }));
    expect(screen.getByText('비밀번호는 8자 이상, 영문/숫자/특수문자를 모두 포함해야 합니다.')).toBeTruthy();
    expect(auth.changePassword).not.toHaveBeenCalled();

    await fireEvent.changeText(screen.getByLabelText('새 비밀번호'), 'Newpass1!');
    await fireEvent.changeText(screen.getByLabelText('새 비밀번호 확인'), 'Newpass1!');
    await fireEvent.press(screen.getByRole('button', { name: '비밀번호 바꾸기' }));
    expect(await screen.findByText('이전 비밀번호와 같아요.')).toBeTruthy();

    await fireEvent.press(screen.getByText('다음에 할게요 (로그아웃)'));
    expect(auth.logout).toHaveBeenCalled();
  });
});
