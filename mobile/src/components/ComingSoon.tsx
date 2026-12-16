import { StyleSheet, Text, View } from 'react-native';
import { colors } from '@/theme/colors';

/** 아직 만들지 않은 탭 (다음 Task에서 채운다) */
export function ComingSoon({ title, task }: { title: string; task: string }) {
  return (
    <View style={styles.container}>
      <Text style={styles.title}>{title}</Text>
      <Text style={styles.note}>준비 중이에요 ({task})</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.cream50, gap: 8 },
  title: { fontSize: 20, fontWeight: '800', color: colors.stone800 },
  note: { fontSize: 14, color: colors.stone500 },
});
