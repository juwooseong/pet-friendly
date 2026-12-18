import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Character } from '@/components/Character';
import { ReasonChips } from '@/components/recommend';
import { formatRating } from '@/places/format';
import { STALE_LABEL } from '@/places/freshness';
import { HOME_COUNT, reasonChips, recommendSummary, recommendTitle, type RecommendItem, type Recommendation } from '@/places/recommend';
import { useRecommendations } from '@/places/useRecommendations';
import { colors } from '@/theme/colors';
import { PlaceImage } from './PlaceImage';

/**
 * 홈 맞춤 추천 (TSK-APP-010, 웹 RecommendSection과 같은 내용, ROADMAP v2.1.0 "맞춤 추천 설계" B안):
 * "콩이에게 맞는 곳" + 조건 요약, 옆으로 넘기는 카드 5곳, "전체 10곳" → 묶음 화면(/recommendations).
 */
export function RecommendSection({ refreshKey = 0 }: { refreshKey?: number }) {
  const { state, coords, seoulFallback, notice, locating, locateMe, retry, loggedIn } = useRecommendations(undefined, refreshKey);
  const data = state.status === 'ready' ? state.data : null;
  const title = data ? recommendTitle(data) : '오늘 가기 좋은 곳';

  const openAll = () => {
    if (!coords) return;
    router.push({
      pathname: '/recommendations',
      params: { lat: String(coords.latitude), lng: String(coords.longitude), ...(seoulFallback ? { seoul: '1' } : {}) },
    });
  };

  return (
    <View style={styles.section} testID="recommend-section">
      <View style={styles.head}>
        <Character pose={data?.mode === 'PET' ? 'kongi-face' : 'nabi-face'} height={36} />
        <View style={styles.headText}>
          <Text style={styles.title} accessibilityRole="header">
            {title}
          </Text>
          {data ? (
            <Text style={styles.summary} numberOfLines={2} testID="recommend-summary">
              {recommendSummary(data, seoulFallback)}
            </Text>
          ) : null}
        </View>
        {data && data.places.length > 0 ? (
          <Pressable onPress={openAll} accessibilityRole="link" style={styles.allButton} testID="recommend-all" hitSlop={8}>
            <Text style={styles.allText}>전체 {data.places.length}곳</Text>
            <Ionicons name="chevron-forward" size={14} color={colors.amber600} />
          </Pressable>
        ) : null}
      </View>

      {seoulFallback && state.status !== 'loading' ? (
        <Pressable
          onPress={locateMe}
          disabled={locating}
          accessibilityRole="button"
          style={styles.locate}
          testID="recommend-locate"
        >
          <Ionicons name="location-outline" size={14} color={colors.mint700} />
          <Text style={styles.locateText}>{locating ? '내 위치 찾는 중…' : '내 위치로 다시 고르기'}</Text>
        </Pressable>
      ) : null}
      {notice ? <Text style={styles.notice}>{notice}</Text> : null}

      {state.status === 'loading' ? <ActivityIndicator color={colors.amber500} style={styles.loading} /> : null}

      {state.status === 'error' ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorText}>{state.message}</Text>
          <Pressable style={styles.retry} onPress={retry} accessibilityRole="button">
            <Text style={styles.retryText}>다시 시도</Text>
          </Pressable>
        </View>
      ) : null}

      {data?.expanded ? (
        <Text style={styles.notice} testID="recommend-expanded">
          가까운 곳에 맞는 곳이 적어서 {data.radiusKm}km까지 넓혔어요.
        </Text>
      ) : null}

      {data && data.places.length > 0 ? (
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.cards}
          style={styles.cardsScroll}
          testID="recommend-list"
        >
          {data.places.slice(0, HOME_COUNT).map((item) => (
            <RecommendCard key={item.place.id} item={item} rec={data} />
          ))}
        </ScrollView>
      ) : null}

      {data && data.places.length === 0 ? (
        <View style={styles.empty} testID="recommend-empty">
          <Character pose="kongi-lost" height={80} />
          <Text style={styles.emptyText}>{data.radiusKm}km 안에 맞는 곳이 아직 없어요.</Text>
          <Pressable onPress={() => router.navigate({ pathname: '/search', params: { t: String(Date.now()) } })} accessibilityRole="link">
            <Text style={styles.link}>탐색에서 찾아보기</Text>
          </Pressable>
        </View>
      ) : null}

      {data && !loggedIn ? (
        <Pressable onPress={() => router.push('/login')} accessibilityRole="link" style={styles.prompt} testID="recommend-login">
          <Text style={styles.promptText}>로그인하고 반려동물을 등록하면 크기에 맞는 곳만 골라 드려요</Text>
          <Ionicons name="chevron-forward" size={14} color={colors.amber600} />
        </Pressable>
      ) : null}
      {data && loggedIn && data.mode === 'NO_PET' ? (
        <Pressable onPress={() => router.push('/pet-form')} accessibilityRole="link" style={styles.prompt} testID="recommend-pet">
          <Text style={styles.promptText}>반려동물을 등록하면 크기에 맞는 곳만 골라 드려요</Text>
          <Ionicons name="chevron-forward" size={14} color={colors.amber600} />
        </Pressable>
      ) : null}
    </View>
  );
}

function RecommendCard({ item, rec }: { item: RecommendItem; rec: Recommendation }) {
  const { place } = item;
  return (
    <Pressable
      onPress={() => router.push({ pathname: '/place/[id]', params: { id: place.id, name: place.name } })}
      accessibilityRole="button"
      accessibilityLabel={[place.categoryName, place.name].filter(Boolean).join(', ')}
      style={({ pressed }) => [styles.card, pressed && styles.pressed]}
      testID={`recommend-${place.id}`}
    >
      <PlaceImage place={place} style={styles.cardImage} />
      <View style={styles.cardBody}>
        {place.categoryName ? <Text style={styles.category}>{place.categoryName}</Text> : null}
        <Text style={styles.name} numberOfLines={1}>
          {place.name}
        </Text>
        <ReasonChips chips={reasonChips(item, rec)} />
        <Text style={styles.meta}>
          ★ {formatRating(place.rating, place.reviewCount)}
          {place.stale ? <Text style={styles.stale}> · {STALE_LABEL}</Text> : null}
        </Text>
      </View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  section: { gap: 10 },
  head: { flexDirection: 'row', alignItems: 'center', gap: 10, marginTop: 4 },
  headText: { flex: 1, gap: 2 },
  title: { fontSize: 19, fontWeight: '800', color: colors.stone800 },
  summary: { fontSize: 12, color: colors.stone500 },
  allButton: { flexDirection: 'row', alignItems: 'center', gap: 2, minHeight: 44 },
  allText: { fontSize: 13, fontWeight: '800', color: colors.amber600 },
  locate: { flexDirection: 'row', alignItems: 'center', gap: 4, alignSelf: 'flex-start', minHeight: 32 },
  locateText: { fontSize: 12, fontWeight: '700', color: colors.mint700 },
  notice: { fontSize: 12, color: colors.stone500 },
  loading: { paddingVertical: 32 },
  errorBox: { alignItems: 'center', gap: 10, paddingVertical: 24 },
  errorText: { fontSize: 14, color: colors.rose500, textAlign: 'center' },
  retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: colors.amber500 },
  retryText: { color: colors.white, fontWeight: '700' },
  cardsScroll: { marginHorizontal: -16 },
  cards: { gap: 10, paddingHorizontal: 16 },
  card: { width: 220, backgroundColor: colors.white, borderRadius: 20, borderWidth: 1, borderColor: colors.stone100, overflow: 'hidden' },
  pressed: { opacity: 0.85 },
  cardImage: { width: '100%', height: 120, borderRadius: 0 },
  cardBody: { padding: 12, gap: 6 },
  category: { fontSize: 11, fontWeight: '700', color: colors.mint700 },
  name: { fontSize: 15, fontWeight: '800', color: colors.stone800 },
  meta: { fontSize: 12, color: colors.stone500 },
  stale: { color: colors.amber700, fontWeight: '700' },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 20, backgroundColor: colors.white, borderRadius: 20 },
  emptyText: { fontSize: 14, color: colors.stone600 },
  link: { fontSize: 14, fontWeight: '700', color: colors.amber600, paddingVertical: 8 },
  prompt: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    backgroundColor: colors.amber50,
    borderRadius: 14,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  promptText: { flex: 1, fontSize: 12, fontWeight: '600', color: colors.amber700 },
});
