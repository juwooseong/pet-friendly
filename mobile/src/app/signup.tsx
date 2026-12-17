import { Link, router } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { Alert, KeyboardAvoidingView, ScrollView, StyleSheet, Text, View, type TextInputInstance } from 'react-native';
import { ApiError } from '@/api/client';
import { checkEmail, checkNickname, login, register } from '@/auth/authService';
import {
  isValidEmail,
  isValidNickname,
  isValidPassword,
  NICKNAME_MAX_LENGTH,
  NICKNAME_MIN_LENGTH,
  PASSWORD_RULE_MESSAGE,
} from '@/auth/validators';
import { ErrorBox, Field, PrimaryButton } from '@/components/form';
import { colors } from '@/theme/colors';

type Availability = 'unknown' | 'available' | 'taken';

const CHECK_DELAY_MS = 400;

/**
 * 입력이 멈추고 0.4초 뒤 서버에 사용 가능 여부를 묻는다 (웹 회원가입과 같음).
 * 늦게 온 이전 응답은 버린다. 확인 자체가 실패하면 조용히 넘어간다 — 가입할 때 서버가 다시 검사한다.
 */
function useAvailability(value: string, valid: boolean, check: (value: string) => Promise<{ available: boolean }>) {
  const [result, setResult] = useState<{ value: string; state: Availability }>({ value: '', state: 'unknown' });
  useEffect(() => {
    if (!valid) return;
    let cancelled = false;
    const timer = setTimeout(() => {
      check(value)
        .then((response) => {
          if (!cancelled) setResult({ value, state: response.available ? 'available' : 'taken' });
        })
        .catch(() => {});
    }, CHECK_DELAY_MS);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [value, valid, check]);
  // 지금 입력값에 대한 결과만 쓴다 (입력이 바뀌면 다시 확인할 때까지 모름)
  return valid && result.value === value ? result.state : 'unknown';
}

/** 회원가입 (TSK-APP-002). 가입하면 바로 로그인한다 */
export default function SignupScreen() {
  const [email, setEmail] = useState('');
  const [nickname, setNickname] = useState('');
  const [password, setPassword] = useState('');
  const [passwordConfirm, setPasswordConfirm] = useState('');
  const [errors, setErrors] = useState<{ email?: string; nickname?: string; password?: string; confirm?: string }>({});
  const [formError, setFormError] = useState('');
  const [loading, setLoading] = useState(false);

  const nicknameRef = useRef<TextInputInstance>(null);
  const passwordRef = useRef<TextInputInstance>(null);
  const confirmRef = useRef<TextInputInstance>(null);

  const emailState = useAvailability(email, isValidEmail(email), checkEmail);
  const nicknameState = useAvailability(nickname, isValidNickname(nickname), checkNickname);

  const emailError = errors.email ?? (emailState === 'taken' ? '이미 사용 중인 이메일입니다.' : undefined);
  const nicknameError = errors.nickname ?? (nicknameState === 'taken' ? '이미 사용 중인 닉네임입니다.' : undefined);

  const validate = () => {
    const next: typeof errors = {};
    if (!email.trim()) next.email = '이메일을 입력해 주세요.';
    else if (!isValidEmail(email)) next.email = '올바른 이메일 형식이 아닙니다.';
    if (!nickname.trim()) next.nickname = '닉네임을 입력해 주세요.';
    else if (!isValidNickname(nickname))
      next.nickname = `닉네임은 ${NICKNAME_MIN_LENGTH}자 이상 ${NICKNAME_MAX_LENGTH}자 이하로 입력해 주세요.`;
    if (!password) next.password = '비밀번호를 입력해 주세요.';
    else if (!isValidPassword(password)) next.password = PASSWORD_RULE_MESSAGE;
    if (!passwordConfirm) next.confirm = '비밀번호 확인을 입력해 주세요.';
    else if (password !== passwordConfirm) next.confirm = '비밀번호가 일치하지 않습니다.';
    setErrors(next);
    return Object.keys(next).length === 0 && emailState !== 'taken' && nicknameState !== 'taken';
  };

  const submit = async () => {
    setFormError('');
    if (!validate()) return;
    setLoading(true);
    try {
      await register(email, password, nickname);
    } catch (err) {
      const message = err instanceof ApiError ? err.message : '회원가입 처리 중 오류가 발생했어요.';
      if (message.includes('닉네임')) setErrors({ nickname: message });
      else if (message.includes('이메일')) setErrors({ email: message });
      else setFormError(message);
      setLoading(false);
      return;
    }
    try {
      await login(email, password);
      if (router.canGoBack()) router.back();
      else router.replace('/');
    } catch {
      // 가입은 됐으니 로그인 화면으로
      Alert.alert('회원가입 완료', '가입되었어요. 로그인해 주세요.');
      router.replace('/login');
    } finally {
      setLoading(false);
    }
  };

  const clearError = (key: keyof typeof errors) => setErrors((prev) => ({ ...prev, [key]: undefined }));

  return (
    <KeyboardAvoidingView style={styles.flex} behavior="padding">
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.heading}>
          <Text style={styles.title}>함께 시작해요</Text>
          <Text style={styles.subtitle}>반려동물과 갈 곳을 저장하고 후기를 남길 수 있어요.</Text>
        </View>

        {formError ? <ErrorBox message={formError} /> : null}

        <Field
          label="이메일 주소"
          value={email}
          onChangeText={(value) => {
            setEmail(value);
            clearError('email');
          }}
          placeholder="example@petspot.com"
          keyboardType="email-address"
          autoCapitalize="none"
          autoComplete="email"
          textContentType="emailAddress"
          returnKeyType="next"
          onSubmitEditing={() => nicknameRef.current?.focus()}
          submitBehavior="submit"
          error={emailError}
          hint={emailState === 'available' ? '사용할 수 있는 이메일이에요.' : undefined}
          hintTone="ok"
        />
        <Field
          ref={nicknameRef}
          label="닉네임"
          value={nickname}
          onChangeText={(value) => {
            setNickname(value);
            clearError('nickname');
          }}
          placeholder="댕댕이아빠"
          maxLength={NICKNAME_MAX_LENGTH}
          autoComplete="nickname"
          returnKeyType="next"
          onSubmitEditing={() => passwordRef.current?.focus()}
          submitBehavior="submit"
          error={nicknameError}
          hint={nicknameState === 'available' ? '사용할 수 있는 닉네임이에요.' : undefined}
          hintTone="ok"
        />
        <Field
          ref={passwordRef}
          label="비밀번호"
          value={password}
          onChangeText={(value) => {
            setPassword(value);
            clearError('password');
          }}
          placeholder="영문·숫자·특수문자 포함 8자 이상"
          secureTextEntry
          autoCapitalize="none"
          autoComplete="new-password"
          textContentType="newPassword"
          returnKeyType="next"
          onSubmitEditing={() => confirmRef.current?.focus()}
          submitBehavior="submit"
          error={errors.password}
        />
        <Field
          ref={confirmRef}
          label="비밀번호 확인"
          value={passwordConfirm}
          onChangeText={(value) => {
            setPasswordConfirm(value);
            clearError('confirm');
          }}
          secureTextEntry
          autoCapitalize="none"
          autoComplete="new-password"
          textContentType="newPassword"
          returnKeyType="go"
          onSubmitEditing={submit}
          error={errors.confirm}
        />
        <PrimaryButton title="가입하기" onPress={submit} loading={loading} />

        <View style={styles.footer}>
          <Text style={styles.footerText}>이미 계정이 있으신가요?</Text>
          <Link href="/login" replace style={styles.footerLink}>
            로그인하기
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
  subtitle: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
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
