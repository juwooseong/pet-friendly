import { Link, router } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';
import { useRef, useState } from 'react';
import { KeyboardAvoidingView, Pressable, ScrollView, StyleSheet, Text, View, type TextInputInstance } from 'react-native';
import { ApiError } from '@/api/client';
import { login } from '@/auth/authService';
import { ErrorBox, Field, PrimaryButton } from '@/components/form';
import { WEB_BASE_URL } from '@/config';
import { colors } from '@/theme/colors';

/** 로그인 (TSK-APP-002). 아이디·비밀번호 찾기는 웹 화면을 연다 */
export default function LoginScreen() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const passwordRef = useRef<TextInputInstance>(null);

  const submit = async () => {
    if (!email.trim() || !password) {
      setError('이메일과 비밀번호를 입력해 주세요.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      await login(email, password);
      // 임시 비밀번호면 루트 레이아웃이 비밀번호 변경 화면으로 보낸다
      if (router.canGoBack()) router.back();
      else router.replace('/');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '로그인하지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setLoading(false);
    }
  };

  const openWeb = (path: string) => {
    void WebBrowser.openBrowserAsync(`${WEB_BASE_URL}${path}`);
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior="padding">
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.heading}>
          <Text style={styles.title}>반가워요!</Text>
          <Text style={styles.subtitle}>PetSpot 계정으로 로그인해 주세요.</Text>
        </View>

        {error ? <ErrorBox message={error} /> : null}

        <Field
          label="이메일 주소"
          value={email}
          onChangeText={setEmail}
          placeholder="example@petspot.com"
          keyboardType="email-address"
          autoCapitalize="none"
          autoComplete="email"
          textContentType="emailAddress"
          returnKeyType="next"
          onSubmitEditing={() => passwordRef.current?.focus()}
          submitBehavior="submit"
        />
        <Field
          ref={passwordRef}
          label="비밀번호"
          value={password}
          onChangeText={setPassword}
          placeholder="••••••••"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="current-password"
          textContentType="password"
          returnKeyType="go"
          onSubmitEditing={submit}
        />
        <PrimaryButton title="로그인" onPress={submit} loading={loading} />

        <View style={styles.links}>
          <Pressable onPress={() => openWeb('/find-id')} accessibilityRole="link" hitSlop={8}>
            <Text style={styles.link}>아이디 찾기</Text>
          </Pressable>
          <Text style={styles.divider}>|</Text>
          <Pressable onPress={() => openWeb('/find-password')} accessibilityRole="link" hitSlop={8}>
            <Text style={styles.link}>비밀번호 찾기</Text>
          </Pressable>
        </View>

        <View style={styles.footer}>
          <Text style={styles.footerText}>계정이 없으신가요?</Text>
          <Link href="/signup" replace style={styles.footerLink}>
            회원가입하기
          </Link>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: colors.cream50 },
  container: { padding: 24, gap: 16 },
  heading: { alignItems: 'center', gap: 4, marginTop: 8, marginBottom: 8 },
  title: { fontSize: 24, fontWeight: '800', color: colors.stone800 },
  subtitle: { fontSize: 13, color: colors.stone500 },
  links: { flexDirection: 'row', justifyContent: 'center', gap: 16, paddingVertical: 4 },
  link: { fontSize: 13, color: colors.stone500, paddingVertical: 6 },
  divider: { fontSize: 13, color: colors.stone200, paddingVertical: 6 },
  footer: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    gap: 6,
    borderTopWidth: 1,
    borderTopColor: colors.stone100,
    paddingTop: 12,
  },
  footerText: { fontSize: 13, color: colors.stone500 },
  footerLink: { fontSize: 13, fontWeight: '800', color: colors.amber600, paddingVertical: 6 },
});
