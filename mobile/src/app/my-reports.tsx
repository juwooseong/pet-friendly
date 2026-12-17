import { router, Stack } from 'expo-router';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { PrimaryButton } from '@/components/form';
import { proposalLines, REPORT_STATUS_LABEL, REPORT_TYPE_LABEL } from '@/my/reportRules';
import { useMyReports } from '@/my/useMy';
import { formatReviewDate } from '@/reviews/rules';
import { colors } from '@/theme/colors';
import type { ReportStatus } from '@/types/report';

const STATUS_STYLE: Record<ReportStatus, { bg: string; fg: string }> = {
  PENDING: { bg: colors.amber50, fg: colors.amber700 },
  APPROVED: { bg: colors.mint50, fg: colors.mint700 },
  REJECTED: { bg: colors.stone100, fg: colors.stone600 },
};

/** 내 제보 (TSK-APP-007, 웹 /mypage/reports): 보낸 값, 상태(확인 중·반영됨·반영 안 됨), 반영하지 않은 이유 */
export default function MyReportsScreen() {
  const insets = useSafeAreaInsets();
  const { reports, error, loading, retry } = useMyReports();

  return (
    <>
      <Stack.Screen options={{ title: '내 제보' }} />
      {loading ? (
        <View style={styles.center}>
          <ActivityIndicator color={colors.amber500} />
        </View>
      ) : error ? (
        <View style={styles.center}>
          <Text style={styles.error}>{error}</Text>
          <PrimaryButton title="다시 시도" onPress={retry} />
        </View>
      ) : (
        <FlatList
          style={styles.screen}
          contentContainerStyle={[styles.list, { paddingBottom: insets.bottom + 24 }]}
          data={reports}
          keyExtractor={(report) => report.id}
          ListHeaderComponent={<Text style={styles.hint}>관리자가 확인한 뒤에 장소 정보에 반영돼요.</Text>}
          ListEmptyComponent={
            <View style={styles.empty}>
              <Text style={styles.emptyTitle}>아직 보낸 제보가 없어요</Text>
              <Text style={styles.emptyText}>장소 정보가 다르면 상세 화면 아래 ‘제보하기’로 알려 주세요.</Text>
            </View>
          }
          renderItem={({ item }) => {
            const lines = proposalLines(item.proposed ?? {});
            const tone = STATUS_STYLE[item.status] ?? STATUS_STYLE.PENDING;
            return (
              <View style={styles.card} testID={`report-${item.id}`}>
                <View style={styles.head}>
                  <Pressable
                    onPress={() => router.push({ pathname: '/place/[id]', params: { id: item.placeId, name: item.placeName } })}
                    accessibilityRole="link"
                    style={styles.titleWrap}
                  >
                    <Text style={styles.place} numberOfLines={1}>
                      {item.placeName}
                    </Text>
                  </Pressable>
                  <View style={[styles.status, { backgroundColor: tone.bg }]}>
                    <Text style={[styles.statusText, { color: tone.fg }]}>{REPORT_STATUS_LABEL[item.status] ?? item.status}</Text>
                  </View>
                </View>
                <Text style={styles.type}>{REPORT_TYPE_LABEL[item.type] ?? item.type}</Text>
                {lines.map((line) => (
                  <Text key={line} style={styles.line}>
                    {line}
                  </Text>
                ))}
                {item.description ? <Text style={styles.description}>“{item.description}”</Text> : null}
                {item.status === 'REJECTED' && item.rejectReason ? (
                  <Text style={styles.reason}>반영하지 않은 이유: {item.rejectReason}</Text>
                ) : null}
                <Text style={styles.date}>
                  {formatReviewDate(item.createdAt)} 보냄
                  {item.processedAt ? ` · ${formatReviewDate(item.processedAt)} 처리` : ''}
                </Text>
              </View>
            );
          }}
        />
      )}
    </>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  list: { padding: 16, gap: 10 },
  center: { flex: 1, alignItems: 'stretch', justifyContent: 'center', gap: 14, padding: 24, backgroundColor: colors.cream50 },
  error: { fontSize: 13, color: colors.rose500, textAlign: 'center' },
  hint: { fontSize: 12, color: colors.stone500 },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 48 },
  emptyTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700 },
  emptyText: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
  card: { backgroundColor: colors.white, borderRadius: 18, padding: 16, gap: 4 },
  head: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  titleWrap: { flex: 1 },
  place: { fontSize: 15, fontWeight: '800', color: colors.stone800 },
  status: { borderRadius: 999, paddingHorizontal: 10, paddingVertical: 3 },
  statusText: { fontSize: 12, fontWeight: '800' },
  type: { fontSize: 12, fontWeight: '700', color: colors.amber700, marginBottom: 2 },
  line: { fontSize: 13, color: colors.stone700 },
  description: { fontSize: 13, color: colors.stone500, marginTop: 2 },
  reason: { fontSize: 13, color: colors.rose500, marginTop: 2 },
  date: { fontSize: 12, color: colors.stone400, marginTop: 4 },
});
