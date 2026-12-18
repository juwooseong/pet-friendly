import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Character, StateMessage } from '@/components/Character';
import { PlaceImage } from '@/components/PlaceImage';
import { ReasonChips } from '@/components/recommend';
import { formatRating } from '@/places/format';
import { STALE_LABEL } from '@/places/freshness';
import { groupItems, readCoords, reasonChips, recommendSummary, recommendTitle } from '@/places/recommend';
import { useRecommendations } from '@/places/useRecommendations';
import { colors } from '@/theme/colors';

const DOT = { amber: colors.amber500, mint: colors.mint500, stone: colors.stone400 } as const;

/**
 * 맞춤 추천 전체 보기 (TSK-APP-010, 웹 /recommendations와 같은 묶음): 홈의 "전체 10곳".
 * 묶음 순서 고정(비 오는 날 실내 → 산책하기 좋은 날 → 가까운 곳 → 최근 확인 → 크기 확인 필요 → 그 밖에), 빈 묶음은 숨김.
 * 좌표는 홈이 넘긴 값(없거나 국내 밖이면 서울시청).
 */
export default function RecommendationsScreen() {
  const params = useLocalSearchParams<{ lat?: string; lng?: string; seoul?: string }>();
  const [fixed] = useState(() => readCoords(params.lat, params.lng));
  const { state, retry } = useRecommendations(fixed);
  const seoulFallback = !fixed || params.seoul === '1';

  if (state.status === 'loading') return <ActivityIndicator color={colors.amber500} style={styles.loading} />;
  if (state.status === 'error') {
    return (
      <StateMessage pose="kongi-lost" title="추천 장소를 불러오지 못했어요" text={state.message} tone="error">
        <Pressable style={styles.retry} onPress={retry} accessibilityRole="button">
          <Text style={styles.retryText}>다시 시도</Text>
        </Pressable>
      </StateMessage>
    );
  }

  const data = state.data;
  const groups = groupItems(data.places);

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.container}>
      <Text style={styles.heading} accessibilityRole="header" testID="recommend-heading">
        {recommendTitle(data)} {data.places.length}곳
      </Text>
      <View style={styles.summaryCard}>
        <Character pose={data.mode === 'PET' ? 'kongi-face' : 'nabi-face'} height={40} />
        <View style={styles.summaryText}>
          <Text style={styles.summary} testID="recommend-summary">
            {recommendSummary(data, seoulFallback)}
          </Text>
          {data.expanded ? <Text style={styles.small}>가까운 곳에 맞는 곳이 적어서 {data.radiusKm}km까지 넓혔어요.</Text> : null}
        </View>
      </View>

      {groups.map((g) => (
        <View key={g.group} style={styles.group} testID={`group-${g.group}`}>
          <View style={styles.groupHead}>
            <View style={[styles.dot, { backgroundColor: DOT[g.dot] }]} />
            <Text style={styles.groupTitle}>{g.title}</Text>
            <Text style={styles.small}>{g.items.length}곳</Text>
          </View>
          <Text style={styles.small}>{g.description}</Text>
          <View style={styles.list}>
            {g.items.map((item, i) => (
              <Pressable
                key={item.place.id}
                onPress={() => router.push({ pathname: '/place/[id]', params: { id: item.place.id, name: item.place.name } })}
                accessibilityRole="button"
                accessibilityLabel={[item.place.categoryName, item.place.name].filter(Boolean).join(', ')}
                style={({ pressed }) => [styles.row, i > 0 && styles.rowBorder, pressed && styles.pressed]}
                testID={`recommend-${item.place.id}`}
              >
                <PlaceImage place={item.place} style={styles.thumb} />
                <View style={styles.rowBody}>
                  <Text style={styles.name} numberOfLines={1}>
                    {item.place.name}
                  </Text>
                  <Text style={styles.small} numberOfLines={1}>
                    {item.place.categoryName} · ★ {formatRating(item.place.rating, item.place.reviewCount)}
                    {item.place.stale ? <Text style={styles.stale}> · {STALE_LABEL}</Text> : null}
                  </Text>
                  <ReasonChips chips={reasonChips(item, data)} />
                </View>
              </Pressable>
            ))}
          </View>
        </View>
      ))}

      {groups.length === 0 ? (
        <View testID="recommend-empty">
          <StateMessage pose="kongi-lost" title={`${data.radiusKm}km 안에 맞는 곳이 아직 없어요`} text="탐색에서 다른 곳을 찾아보세요." />
        </View>
      ) : null}

      <Text style={styles.small}>동반 조건은 바뀔 수 있어요. 가기 전에 한 번 더 확인해요.</Text>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  container: { padding: 16, gap: 16, paddingBottom: 32 },
  loading: { paddingVertical: 48 },
  retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: colors.amber500 },
  retryText: { color: colors.white, fontWeight: '700' },
  heading: { fontSize: 20, fontWeight: '800', color: colors.stone800 },
  summaryCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    padding: 14,
    borderRadius: 20,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.stone100,
  },
  summaryText: { flex: 1, gap: 2 },
  summary: { fontSize: 14, lineHeight: 20, color: colors.stone600 },
  small: { fontSize: 12, color: colors.stone500 },
  group: { gap: 6 },
  groupHead: { flexDirection: 'row', alignItems: 'center', gap: 6 },
  dot: { width: 8, height: 8, borderRadius: 4 },
  groupTitle: { fontSize: 16, fontWeight: '800', color: colors.stone800 },
  list: { backgroundColor: colors.white, borderRadius: 20, borderWidth: 1, borderColor: colors.stone100, paddingHorizontal: 12 },
  row: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 12 },
  rowBorder: { borderTopWidth: 1, borderTopColor: colors.stone100 },
  pressed: { opacity: 0.85 },
  thumb: { width: 64, height: 64, borderRadius: 14 },
  rowBody: { flex: 1, gap: 4 },
  name: { fontSize: 15, fontWeight: '800', color: colors.stone800 },
  stale: { color: colors.amber700, fontWeight: '700' },
});
