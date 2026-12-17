import Ionicons from '@expo/vector-icons/Ionicons';
import { Link, router, type Href } from 'expo-router';
import { useState } from 'react';
import { Alert, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { logout } from '@/auth/authService';
import { useSession } from '@/auth/useSession';
import { AppVersion } from '@/components/AppVersion';
import { Character } from '@/components/Character';
import { PrimaryButton } from '@/components/form';
import { useMySummary } from '@/my/useMy';
import { sizeLabel } from '@/places/format';
import { colors } from '@/theme/colors';

type IconName = React.ComponentProps<typeof Ionicons>['name'];

/**
 * 마이 (TSK-APP-002 로그인·로그아웃, TSK-APP-006 내 리뷰, TSK-APP-007 나머지 — 웹 MyPage와 같은 내용):
 * 닉네임·이메일, 대표 반려동물, 반려동물·즐겨찾기·리뷰 수, 메뉴(반려동물·즐겨찾기·내 리뷰·내 제보·회원 정보), 로그아웃, 앱 버전(TSK-INF-008).
 */
export default function MyScreen() {
  const session = useSession();
  const summary = useMySummary();
  const [loggingOut, setLoggingOut] = useState(false);

  if (!session) {
    return (
      <View style={styles.center}>
        <Character pose="duo-together" height={170} style={styles.art} />
        <Text style={styles.title}>로그인하고 더 편하게</Text>
        <Text style={styles.body}>가고 싶은 곳을 저장하고, 다녀온 곳에 후기를 남겨 보세요.</Text>
        <View style={styles.actions}>
          <PrimaryButton title="로그인" onPress={() => router.push('/login')} />
          <Link href="/signup" style={styles.signupLink}>
            처음이신가요? 회원가입
          </Link>
        </View>
        <AppVersion />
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

  const data = summary.data;
  const pet = data?.representativePet ?? null;
  const count = (n: number | undefined) => (n == null ? '-' : String(n));

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.container}>
      <View style={styles.profile}>
        <Text style={styles.nickname}>{session.user.nickname}님</Text>
        <Text style={styles.email}>{session.user.email}</Text>
        {pet ? (
          <View style={styles.pet} testID="representative-pet">
            <Ionicons name="paw" size={14} color={colors.amber600} />
            <Text style={styles.petText}>
              대표 {pet.petName} · {pet.breed} · {pet.weightKg}kg · {sizeLabel(pet.sizeCategory)}
            </Text>
          </View>
        ) : null}
        <View style={styles.counts}>
          <Count label="반려동물" value={count(data?.petCount)} />
          <Count label="즐겨찾기" value={count(data?.favoriteCount)} />
          <Count label="리뷰" value={count(data?.reviewCount)} />
        </View>
        {summary.error ? <Text style={styles.error}>{summary.error}</Text> : null}
      </View>

      <View style={styles.menuGroup}>
        <MenuItem icon="paw-outline" label="반려동물" note="등록·수정, 대표 지정" href="/pets" />
        <MenuItem icon="heart-outline" label="즐겨찾기" note="저장한 장소" href="/favorites" />
        <MenuItem icon="chatbubble-ellipses-outline" label="내 리뷰" note="쓴 리뷰 보기·고치기" href="/my-reviews" />
        <MenuItem icon="flag-outline" label="내 제보" note="보낸 제보가 반영됐는지" href="/my-reports" />
        <MenuItem icon="person-circle-outline" label="회원 정보" note="닉네임, 비밀번호" href="/account" last />
      </View>

      <Pressable
        onPress={confirmLogout}
        disabled={loggingOut}
        accessibilityRole="button"
        style={({ pressed }) => [styles.logout, pressed && styles.pressed]}
      >
        <Text style={styles.logoutText}>{loggingOut ? '로그아웃하는 중…' : '로그아웃'}</Text>
      </Pressable>
      <AppVersion />
    </ScrollView>
  );
}

function Count({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.count} accessibilityLabel={`${label} ${value}`}>
      <Text style={styles.countValue}>{value}</Text>
      <Text style={styles.countLabel}>{label}</Text>
    </View>
  );
}

function MenuItem({ icon, label, note, href, last }: { icon: IconName; label: string; note: string; href: Href; last?: boolean }) {
  return (
    <Pressable
      onPress={() => router.push(href)}
      accessibilityRole="button"
      accessibilityLabel={label}
      style={({ pressed }) => [styles.menu, !last && styles.menuBorder, pressed && styles.pressed]}
    >
      <Ionicons name={icon} size={20} color={colors.amber600} />
      <View style={styles.menuBody}>
        <Text style={styles.menuText}>{label}</Text>
        <Text style={styles.menuNote}>{note}</Text>
      </View>
      <Ionicons name="chevron-forward" size={18} color={colors.stone400} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  center: { flex: 1, justifyContent: 'center', padding: 24, gap: 10, backgroundColor: colors.cream50 },
  art: { alignSelf: 'center' },
  title: { fontSize: 22, fontWeight: '800', color: colors.stone800, textAlign: 'center' },
  body: { fontSize: 14, lineHeight: 20, color: colors.stone500, textAlign: 'center' },
  actions: { marginTop: 16, gap: 8 },
  signupLink: { alignSelf: 'center', fontSize: 14, fontWeight: '700', color: colors.amber600, paddingVertical: 10 },
  screen: { flex: 1, backgroundColor: colors.cream50 },
  container: { padding: 20, gap: 16 },
  profile: { backgroundColor: colors.white, borderRadius: 24, padding: 20, gap: 4 },
  nickname: { fontSize: 20, fontWeight: '800', color: colors.stone800 },
  email: { fontSize: 13, color: colors.stone500 },
  pet: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    marginTop: 10,
    alignSelf: 'flex-start',
    backgroundColor: colors.amber50,
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 5,
  },
  petText: { fontSize: 12, fontWeight: '700', color: colors.amber700 },
  counts: {
    flexDirection: 'row',
    marginTop: 14,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: colors.stone200,
    paddingTop: 12,
  },
  count: { flex: 1, alignItems: 'center', gap: 2 },
  countValue: { fontSize: 18, fontWeight: '800', color: colors.stone800 },
  countLabel: { fontSize: 12, color: colors.stone500 },
  error: { fontSize: 12, color: colors.rose500, marginTop: 6 },
  menuGroup: { backgroundColor: colors.white, borderRadius: 20, paddingHorizontal: 16 },
  menu: { flexDirection: 'row', alignItems: 'center', gap: 12, minHeight: 60, paddingVertical: 10 },
  menuBorder: { borderBottomWidth: StyleSheet.hairlineWidth, borderBottomColor: colors.stone200 },
  menuBody: { flex: 1, gap: 2 },
  menuText: { fontSize: 15, fontWeight: '700', color: colors.stone700 },
  menuNote: { fontSize: 12, color: colors.stone500 },
  pressed: { opacity: 0.7 },
  logout: {
    minHeight: 48,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: colors.stone200,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.white,
  },
  logoutText: { fontSize: 15, fontWeight: '700', color: colors.stone600 },
});
