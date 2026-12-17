import { Stack } from 'expo-router';
import { useRef, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, View, type TextInputInstance } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '@/api/client';
import { changePassword } from '@/auth/authService';
import { updateSessionUser } from '@/auth/session';
import { useSession } from '@/auth/useSession';
import { isValidNickname, isValidPassword, NICKNAME_MAX_LENGTH, NICKNAME_MIN_LENGTH, PASSWORD_RULE_MESSAGE } from '@/auth/validators';
import { Field, PrimaryButton } from '@/components/form';
import { errorMessage } from '@/data/useApiData';
import { colors } from '@/theme/colors';

/**
 * 회원 정보 (TSK-APP-007): 닉네임 바꾸기(웹 "내 정보 수정"), 비밀번호 바꾸기.
 * 비밀번호를 바꾸면 다른 기기의 로그인은 모두 풀리고 이 기기는 새 토큰으로 이어진다.
 */
export default function AccountScreen() {
  const insets = useSafeAreaInsets();
  const session = useSession();

  return (
    <>
      <Stack.Screen options={{ title: '회원 정보' }} />
      <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView
          style={styles.screen}
          contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 32 }]}
          keyboardShouldPersistTaps="handled"
        >
          {session ? (
            <>
              <View style={styles.card}>
                <Text style={styles.cardTitle}>이메일</Text>
                <Text style={styles.email}>{session.user.email}</Text>
              </View>
              <NicknameCard key={session.user.nickname} current={session.user.nickname} avatarUrl={session.user.avatarUrl} />
              <PasswordCard />
            </>
          ) : (
            <Text style={styles.muted}>로그인한 뒤에 볼 수 있어요.</Text>
          )}
        </ScrollView>
      </KeyboardAvoidingView>
    </>
  );
}

function NicknameCard({ current, avatarUrl }: { current: string; avatarUrl: string | null }) {
  const [nickname, setNickname] = useState(current);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);
  const [saving, setSaving] = useState(false);
  const changed = nickname.trim() !== current;

  const save = async () => {
    setDone(false);
    if (!isValidNickname(nickname)) {
      setError(`닉네임은 ${NICKNAME_MIN_LENGTH}~${NICKNAME_MAX_LENGTH}자로 적어 주세요.`);
      return;
    }
    setError('');
    setSaving(true);
    try {
      // 프로필 사진 주소는 그대로 보낸다 (빠뜨리면 지워진다)
      const result = await api.put<{ nickname: string }>('/users/me', { nickname: nickname.trim(), avatarUrl });
      await updateSessionUser({ nickname: result.nickname });
      setDone(true);
    } catch (err) {
      setError(errorMessage(err, '닉네임을 바꾸지 못했어요.'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <View style={styles.card}>
      <Text style={styles.cardTitle}>닉네임</Text>
      <Field
        label="닉네임"
        value={nickname}
        onChangeText={(text) => {
          setNickname(text);
          setDone(false);
        }}
        maxLength={NICKNAME_MAX_LENGTH}
        autoCapitalize="none"
        error={error}
        hint={done ? '닉네임을 바꿨어요.' : '리뷰에 보이는 이름이에요. 아이디 찾기에도 쓰여요.'}
        hintTone={done ? 'ok' : 'muted'}
      />
      <PrimaryButton title="닉네임 저장" onPress={save} loading={saving} disabled={!changed} />
    </View>
  );
}

function PasswordCard() {
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<{ password?: string; confirm?: string; form?: string }>({});
  const [done, setDone] = useState(false);
  const [saving, setSaving] = useState(false);
  const confirmRef = useRef<TextInputInstance>(null);

  const save = async () => {
    setDone(false);
    const next: typeof errors = {};
    if (!isValidPassword(password)) next.password = PASSWORD_RULE_MESSAGE;
    if (password !== confirm) next.confirm = '비밀번호가 일치하지 않습니다.';
    setErrors(next);
    if (Object.keys(next).length > 0) return;
    setSaving(true);
    try {
      await changePassword(password, confirm);
      setPassword('');
      setConfirm('');
      setDone(true);
    } catch (err) {
      setErrors({ form: errorMessage(err, '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.') });
    } finally {
      setSaving(false);
    }
  };

  return (
    <View style={styles.card}>
      <Text style={styles.cardTitle}>비밀번호 바꾸기</Text>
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
        onSubmitEditing={save}
        error={errors.confirm}
      />
      {errors.form ? <Text style={styles.error}>{errors.form}</Text> : null}
      {done ? <Text style={styles.ok}>비밀번호를 바꿨어요. 다른 기기에서는 다시 로그인해야 해요.</Text> : null}
      <PrimaryButton title="비밀번호 바꾸기" onPress={save} loading={saving} />
    </View>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  screen: { flex: 1, backgroundColor: colors.cream50 },
  content: { padding: 16, gap: 14 },
  card: { backgroundColor: colors.white, borderRadius: 20, padding: 16, gap: 12 },
  cardTitle: { fontSize: 16, fontWeight: '800', color: colors.stone800 },
  email: { fontSize: 14, color: colors.stone600 },
  muted: { fontSize: 14, color: colors.stone500, textAlign: 'center', marginTop: 40 },
  error: { fontSize: 13, color: colors.rose500 },
  ok: { fontSize: 13, color: colors.mint700 },
});
