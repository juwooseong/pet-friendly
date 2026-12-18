import { router, Stack, useSegments } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';
import { initAuth } from '@/auth/authService';
import { useSession, useSessionLoaded } from '@/auth/useSession';
import { colors } from '@/theme/colors';

// 저장된 로그인을 읽을 때까지 스플래시를 둔다 (로그아웃 화면이 잠깐 보이지 않게)
void SplashScreen.preventAutoHideAsync().catch(() => {});

export default function RootLayout() {
  const loaded = useSessionLoaded();
  const session = useSession();
  const segments = useSegments();
  const mustChangePassword = !!session?.requiresPasswordChange;
  const onChangePasswordScreen = segments[0] === 'change-password';

  useEffect(() => {
    initAuth().finally(() => SplashScreen.hide());
  }, []);

  // 임시 비밀번호 로그인: 비밀번호를 바꾸기 전에는 변경 화면만 (서버도 다른 API를 403으로 막는다)
  useEffect(() => {
    if (!loaded) return;
    if (mustChangePassword && !onChangePasswordScreen) router.replace('/change-password');
    else if (!mustChangePassword && onChangePasswordScreen) router.replace('/');
  }, [loaded, mustChangePassword, onChangePasswordScreen]);

  return (
    <>
      <StatusBar style="dark" />
      <Stack
        screenOptions={{
          headerTitleStyle: { fontWeight: '800', color: colors.stone800 },
          headerTintColor: colors.stone800,
          contentStyle: { backgroundColor: colors.cream50 },
        }}
      >
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
        <Stack.Screen name="place/[id]/index" options={{ title: '장소' }} />
        <Stack.Screen name="place/[id]/report" options={{ title: '정보 수정 제보' }} />
        <Stack.Screen name="place/[id]/review" options={{ title: '리뷰 쓰기' }} />
        <Stack.Screen name="my-reviews" options={{ title: '내 리뷰' }} />
        <Stack.Screen name="pets" options={{ title: '반려동물' }} />
        <Stack.Screen name="pet-form" options={{ title: '반려동물 등록' }} />
        <Stack.Screen name="favorites" options={{ title: '즐겨찾기' }} />
        <Stack.Screen name="my-reports" options={{ title: '내 제보' }} />
        <Stack.Screen name="account" options={{ title: '회원 정보' }} />
        <Stack.Screen name="walk" options={{ title: '산책 예보' }} />
        <Stack.Screen name="recommendations" options={{ title: '맞춤 추천' }} />
        <Stack.Screen name="login" options={{ title: '로그인', presentation: 'modal' }} />
        <Stack.Screen name="signup" options={{ title: '회원가입', presentation: 'modal' }} />
        <Stack.Screen
          name="change-password"
          options={{ title: '비밀번호 변경', headerBackVisible: false, gestureEnabled: false }}
        />
      </Stack>
    </>
  );
}
