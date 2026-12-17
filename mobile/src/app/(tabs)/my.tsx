import { Link, router } from 'expo-router';
import { useState } from 'react';
import { Alert, Pressable, StyleSheet, Text, View } from 'react-native';
import { logout } from '@/auth/authService';
import { useSession } from '@/auth/useSession';
import { PrimaryButton } from '@/components/form';
import { colors } from '@/theme/colors';

/**
 * 마이 (TSK-APP-002: 로그인·로그아웃, TSK-APP-006: 내 리뷰). 반려동물·즐겨찾기·내 제보는 TSK-APP-007에서.
 */
export default function MyScreen() {
  const session = useSession();
  const [loggingOut, setLoggingOut] = useState(false);

  if (!session) {
    return (
      <View style={styles.center}>
        <Text style={styles.title}>로그인하고 더 편하게</Text>
        <Text style={styles.body}>가고 싶은 곳을 저장하고, 다녀온 곳에 후기를 남겨 보세요.</Text>
        <View style={styles.actions}>
          <PrimaryButton title="로그인" onPress={() => router.push('/login')} />
          <Link href="/signup" style={styles.signupLink}>
            처음이신가요? 회원가입
          </Link>
        </View>
      </View>
    );
  }

  const confirmLogout = () => {
    Alert.alert('로그아웃', '이 기기에서 로그아웃할까요?', [
      { text: '취소', style: 'cancel' },
      {
        text: '로그아웃',
        style: 'destructive',
        onPress: async () => {
          setLoggingOut(true);
          await logout();
          setLoggingOut(false);
        },
      },
    ]);
  };

  return (
    <View style={styles.container}>
      <View style={styles.profile}>
        <Text style={styles.nickname}>{session.user.nickname}님</Text>
        <Text style={styles.email}>{session.user.email}</Text>
      </View>
      <Pressable
        onPress={() => router.push('/my-reviews')}
        accessibilityRole="button"
        style={({ pressed }) => [styles.menu, pressed && styles.logoutPressed]}
      >
        <Text style={styles.menuText}>내 리뷰</Text>
        <Text style={styles.menuArrow}>›</Text>
      </Pressable>
      <Text style={styles.note}>반려동물·즐겨찾기는 곧 이 화면에 생겨요.</Text>
      <Pressable
        onPress={confirmLogout}
        disabled={loggingOut}
        accessibilityRole="button"
        style={({ pressed }) => [styles.logout, pressed && styles.logoutPressed]}
      >
        <Text style={styles.logoutText}>{loggingOut ? '로그아웃하는 중…' : '로그아웃'}</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  center: { flex: 1, justifyContent: 'center', padding: 24, gap: 10, backgroundColor: colors.cream50 },
  title: { fontSize: 22, fontWeight: '800', color: colors.stone800, textAlign: 'center' },
  body: { fontSize: 14, lineHeight: 20, color: colors.stone500, textAlign: 'center' },
  actions: { marginTop: 16, gap: 8 },
  signupLink: { alignSelf: 'center', fontSize: 14, fontWeight: '700', color: colors.amber600, paddingVertical: 10 },
  container: { flex: 1, padding: 24, gap: 16, backgroundColor: colors.cream50 },
  profile: { backgroundColor: colors.white, borderRadius: 24, padding: 20, gap: 4 },
  nickname: { fontSize: 20, fontWeight: '800', color: colors.stone800 },
  email: { fontSize: 13, color: colors.stone500 },
  note: { fontSize: 13, color: colors.stone500 },
  menu: {
    minHeight: 52,
    borderRadius: 16,
    paddingHorizontal: 18,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: colors.white,
  },
  menuText: { fontSize: 15, fontWeight: '700', color: colors.stone700 },
  menuArrow: { fontSize: 22, color: colors.stone400 },
  logout: {
    minHeight: 48,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: colors.stone200,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.white,
  },
  logoutPressed: { backgroundColor: colors.stone100 },
  logoutText: { fontSize: 15, fontWeight: '700', color: colors.stone600 },
});
