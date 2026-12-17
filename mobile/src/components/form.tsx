import { forwardRef } from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  type TextInputInstance,
  type TextInputProps,
} from 'react-native';
import { colors } from '@/theme/colors';

/** 입력 칸: 이름표, 입력, 오류·안내 한 줄 (웹 BaseInput과 같은 모양) */
export interface FieldProps extends TextInputProps {
  label: string;
  error?: string;
  hint?: string;
  hintTone?: 'ok' | 'muted';
}

export const Field = forwardRef<TextInputInstance, FieldProps>(function Field(
  { label, error, hint, hintTone = 'muted', style, ...input },
  ref
) {
  return (
    <View style={styles.field}>
      <Text style={styles.label}>{label}</Text>
      <TextInput
        ref={ref}
        placeholderTextColor={colors.stone400}
        accessibilityLabel={label}
        style={[styles.input, error ? styles.inputError : null, style]}
        {...input}
      />
      {error ? (
        <Text style={styles.error} accessibilityLiveRegion="polite">
          {error}
        </Text>
      ) : hint ? (
        <Text style={hintTone === 'ok' ? styles.hintOk : styles.hint}>{hint}</Text>
      ) : null}
    </View>
  );
});

export function PrimaryButton({
  title,
  onPress,
  loading,
  disabled,
}: {
  title: string;
  onPress: () => void;
  loading?: boolean;
  disabled?: boolean;
}) {
  const inactive = disabled || loading;
  return (
    <Pressable
      onPress={onPress}
      disabled={inactive}
      accessibilityRole="button"
      accessibilityLabel={title}
      accessibilityState={{ disabled: !!inactive, busy: !!loading }}
      style={({ pressed }) => [styles.button, pressed && styles.buttonPressed, inactive && styles.buttonDisabled]}
    >
      {loading ? <ActivityIndicator color={colors.white} /> : <Text style={styles.buttonText}>{title}</Text>}
    </Pressable>
  );
}

/** 화면 위쪽 오류 상자 */
export function ErrorBox({ message }: { message: string }) {
  return (
    <View style={styles.errorBox} accessibilityRole="alert">
      <Text style={styles.errorBoxText}>{message}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  field: { gap: 6 },
  label: { fontSize: 13, fontWeight: '700', color: colors.stone700 },
  input: {
    minHeight: 48,
    borderWidth: 1,
    borderColor: colors.stone200,
    borderRadius: 14,
    paddingHorizontal: 14,
    fontSize: 16,
    color: colors.stone800,
    backgroundColor: colors.white,
  },
  inputError: { borderColor: colors.rose500 },
  error: { fontSize: 12, color: colors.rose500 },
  hint: { fontSize: 12, color: colors.stone500 },
  hintOk: { fontSize: 12, color: colors.mint700 },
  button: {
    minHeight: 52,
    borderRadius: 16,
    backgroundColor: colors.amber500,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 16,
  },
  buttonPressed: { backgroundColor: colors.amber600 },
  buttonDisabled: { opacity: 0.6 },
  buttonText: { fontSize: 16, fontWeight: '800', color: colors.white },
  errorBox: { backgroundColor: '#fff1f2', borderRadius: 14, padding: 12 },
  errorBoxText: { fontSize: 13, color: '#be123c' },
});
