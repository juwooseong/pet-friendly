import { StyleSheet, Text, View } from 'react-native';
import type { ReasonChip } from '@/places/recommend';
import { colors } from '@/theme/colors';

/** 이유 태그 줄 (TSK-APP-010, 웹 ReasonChips와 같은 색) */
export function ReasonChips({ chips }: { chips: ReasonChip[] }) {
  if (chips.length === 0) return null;
  return (
    <View style={styles.row} testID="reason-chips">
      {chips.map((chip) => (
        <View key={chip.code} style={[styles.chip, chipStyles[chip.tone]]}>
          <Text style={[styles.text, textStyles[chip.tone]]} numberOfLines={1}>
            {chip.label}
          </Text>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: 4 },
  chip: { borderRadius: 999, paddingHorizontal: 8, paddingVertical: 3, borderWidth: 1 },
  text: { fontSize: 11, fontWeight: '700' },
});

const chipStyles = StyleSheet.create({
  mint: { backgroundColor: colors.mint50, borderColor: colors.mint50 },
  amber: { backgroundColor: colors.amber50, borderColor: colors.amber100 },
  stone: { backgroundColor: colors.stone100, borderColor: colors.stone100 },
  visitor: { backgroundColor: colors.white, borderColor: colors.amber500, borderStyle: 'dashed' },
});

const textStyles = StyleSheet.create({
  mint: { color: colors.mint700 },
  amber: { color: colors.amber700 },
  stone: { color: colors.stone600 },
  visitor: { color: colors.amber700 },
});
