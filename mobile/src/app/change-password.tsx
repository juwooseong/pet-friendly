import { useRef, useState } from 'react';
import { KeyboardAvoidingView, Pressable, ScrollView, StyleSheet, Text, View, type TextInputInstance } from 'react-native';
import { ApiError } from '@/api/client';
import { changePassword, logout } from '@/auth/authService';
import { isValidPassword, PASSWORD_RULE_MESSAGE } from '@/auth/validators';
import { ErrorBox, Field, PrimaryButton } from '@/components/form';
import { colors } from '@/theme/colors';

/**
 * 임시 비밀번호로 로그인했을 때 강제 비밀번호 변경 (TSK-APP-002, 웹 ForcePasswordChangeModal과 같음).
 * 바꾸기 전에는 서버가 다른 API를 403으로 막으므로, 루트 레이아웃이 이 화면만 열어 둔다.
 * 다 바꾸면 강제 변경 상태가 풀려 루트 레이아웃이 원래 화면으로 돌려보낸다.
 */
export default function ChangePasswordScreen() {
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<{ password?: string; confirm?: string }>({});
  const [formError, setFormError] = useState('');
  const [loading, setLoading] = useState(false);
  const confirmRef = useRef<TextInputInstance>(null);

  const submit = async () => {
    const next: typeof errors = {};
    if (!isValidPassword(password)) next.password = PASSWORD_RULE_MESSAGE;
    if (password !== confirm) next.confirm = '비밀번호가 일치하지 않습니다.';
    setErrors(next);
    setFormError('');
    if (Object.keys(next).length > 0) return;

    setLoading(true);
    try {
      await changePassword(password, confirm);
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior="padding">
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.notice}>
          <Text style={styles.noticeTitle}>새 비밀번호를 정해 주세요</Text>
          <Text style={styles.noticeText}>
            임시 비밀번호로 로그인했어요. 계정을 지키기 위해 새 비밀번호로 바꿔야 계속 쓸 수 있어요.
          </Text>
        </View>

        {formError ? <ErrorBox message={formError} /> : null}

        <Field
          label="새 비밀번호"
          value={password}
          onChangeText={setPassword}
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
          label="새 비밀번호 확인"
          value={confirm}
          onChangeText={setConfirm}
          secureTextEntry
          autoCapitalize="none"
          autoComplete="new-password"
          textContentType="newPassword"
          returnKeyType="go"
          onSubmitEditing={submit}
          error={errors.confirm}
        />
        <PrimaryButton title="비밀번호 바꾸기" onPress={submit} loading={loading} />

        <Pressable onPress={() => void logout()} accessibilityRole="button" style={styles.logout} hitSlop={8}>
          <Text style={styles.logoutText}>다음에 할게요 (로그아웃)</Text>
        </Pressable>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: colors.cream50 },
  container: { padding: 24, gap: 16 },
  notice: { backgroundColor: colors.amber50, borderRadius: 16, padding: 16, gap: 6 },
  noticeTitle: { fontSize: 17, fontWeight: '800', color: colors.amber700 },
  noticeText: { fontSize: 13, lineHeight: 19, color: colors.stone700 },
  logout: { alignSelf: 'center', paddingVertical: 8 },
  logoutText: { fontSize: 13, color: colors.stone500, textDecorationLine: 'underline' },
});
