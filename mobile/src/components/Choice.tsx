import { Pressable, StyleSheet, Text } from 'react-native';
import { colors } from '@/theme/colors';

/** 하나 또는 여럿을 고르는 둥근 칩 (선택하면 앰버) */
export function Choice({
  label,
  selected,
  onPress,
  role = 'radio',
}: {
  label: string;
  selected: boolean;
  onPress: () => void;
  role?: 'radio' | 'checkbox';
}) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole={role}
      accessibilityState={role === 'checkbox' ? { checked: selected } : { selected }}
      style={[styles.choice, selected && styles.choiceOn]}
    >
      <Text style={[styles.choiceText, selected && styles.choiceTextOn]}>{label}</Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  choice: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  choiceOn: { backgroundColor: colors.amber500, borderColor: colors.amber500 },
  choiceText: { fontSize: 13, fontWeight: '700', color: colors.stone600 },
  choiceTextOn: { color: colors.white },
});
