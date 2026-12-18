import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import { useEffect, useState } from 'react';
import { Pressable, RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { api } from '@/api/client';
import { Character } from '@/components/Character';
import { RecommendSection } from '@/components/RecommendSection';
import { WalkCard } from '@/components/WalkCard';
import { colors } from '@/theme/colors';
import type { PageResponse } from '@/types/api';
import type { PlaceCategory, PlaceSummary } from '@/types/place';

type IconName = React.ComponentProps<typeof Ionicons>['name'];

/** 장소 유형 바로가기 (웹 홈과 같은 순서). 마지막 "전체"는 유형 없이 탐색을 연다 */
const SHORTCUTS: { category: PlaceCategory | null; label: string; icon: IconName }[] = [
  { category: 'CAFE', label: '음식점·카페', icon: 'restaurant-outline' },
  { category: 'HOTEL', label: '숙소', icon: 'bed-outline' },
  { category: 'PARK', label: '공원', icon: 'leaf-outline' },
  { category: 'CULTURE', label: '문화시설', icon: 'business-outline' },
  { category: 'SHOPPING', label: '쇼핑', icon: 'bag-handle-outline' },
  { category: 'HOSPITAL', label: '동물병원', icon: 'medkit-outline' },
  { category: 'SALON', label: '미용', icon: 'cut-outline' },
  { category: null, label: '전체', icon: 'apps-outline' },
];

/** 첫 화면 "함께 갈 수 있는 곳 N곳" (못 받으면 숨김) */
async function fetchTotal(): Promise<number | null> {
  try {
    const page = await api.get<PageResponse<PlaceSummary>>('/places/search', { page: 0, size: 1 });
    return page.totalElements;
  } catch {
    return null;
  }
}

function openSearch(category: PlaceCategory | null) {
  // t: 같은 바로가기를 다시 눌러도 탐색 화면이 그 유형으로 바뀌게
  router.navigate({ pathname: '/search', params: { category: category ?? '', t: String(Date.now()) } });
}

/**
 * 홈 (TSK-APP-003): 첫 화면 문구, 유형 바로가기, 산책 예보 카드(TSK-APP-008, 못 받으면 숨김),
 * 맞춤 추천(TSK-APP-010, 예전 인기순 "추천 동반 장소"를 대신한다).
 * 산책 예보 카드는 TSK-APP-008, 캐릭터 그림은 TSK-DES-003.
 */
export default function HomeScreen() {
  const [total, setTotal] = useState<number | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    fetchTotal().then((next) => {
      if (!cancelled) setTotal(next);
    });
    return () => {
      cancelled = true;
    };
  }, []);

  const refresh = async () => {
    setRefreshing(true);
    setRefreshKey((n) => n + 1);
    setTotal(await fetchTotal());
    setRefreshing(false);
  };

  return (
    <ScrollView
      style={styles.screen}
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={refresh} colors={[colors.amber500]} />}
    >
      <View style={styles.hero}>
        <Character pose="duo-together" height={150} style={styles.heroArt} />
        <Text style={styles.heroBadge}>🐾 콩이와 나비가 먼저 다녀왔어요</Text>
        <Text style={styles.heroTitle}>헛걸음 없는{'\n'}반려동물 여행</Text>
        <Text style={styles.heroBody}>
          우리 아이 크기로 함께 갈 수 있는 곳만 골라 보세요. 공공데이터로 전국 동반 장소와 동반 조건을 알려 드려요.
        </Text>
        {total ? <Text style={styles.heroStat}>함께 갈 수 있는 곳 {total.toLocaleString('ko-KR')}곳</Text> : null}
        <Pressable
          onPress={() => openSearch(null)}
          accessibilityRole="button"
          style={({ pressed }) => [styles.heroButton, pressed && styles.heroButtonPressed]}
        >
          <Ionicons name="search" size={16} color={colors.white} />
          <Text style={styles.heroButtonText}>지금 장소 찾아보기</Text>
        </Pressable>
      </View>

      <View style={styles.grid} accessibilityLabel="장소 유형 바로가기">
        {SHORTCUTS.map((item) => (
          <Pressable
            key={item.label}
            onPress={() => openSearch(item.category)}
            accessibilityRole="button"
            accessibilityLabel={`${item.label} 찾기`}
            style={({ pressed }) => [styles.shortcut, pressed && styles.shortcutPressed]}
          >
            <Ionicons name={item.icon} size={24} color={colors.mint500} />
            <Text style={styles.shortcutText} numberOfLines={1}>
              {item.label}
            </Text>
          </Pressable>
        ))}
      </View>

      <WalkCard />

      <RecommendSection refreshKey={refreshKey} />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  container: { padding: 16, gap: 16, paddingBottom: 32 },
  hero: {
    backgroundColor: colors.cream100,
    borderRadius: 28,
    borderWidth: 1,
    borderColor: colors.amber100,
    padding: 20,
    gap: 10,
  },
  heroArt: { alignSelf: 'center' },
  heroBadge: {
    alignSelf: 'flex-start',
    fontSize: 12,
    fontWeight: '600',
    color: colors.mint700,
    backgroundColor: colors.mint50,
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 4,
    overflow: 'hidden',
  },
  heroTitle: { fontSize: 28, lineHeight: 36, fontWeight: '800', color: colors.stone800 },
  heroBody: { fontSize: 14, lineHeight: 20, color: colors.stone600 },
  heroStat: { fontSize: 14, fontWeight: '700', color: colors.amber700 },
  heroButton: {
    alignSelf: 'flex-start',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: colors.amber500,
    borderRadius: 14,
    paddingHorizontal: 16,
    minHeight: 44,
    marginTop: 4,
  },
  heroButtonPressed: { backgroundColor: colors.amber600 },
  heroButtonText: { fontSize: 15, fontWeight: '800', color: colors.white },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  shortcut: {
    width: '23%',
    flexGrow: 1,
    alignItems: 'center',
    gap: 6,
    paddingVertical: 12,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: colors.stone100,
    backgroundColor: colors.white,
  },
  shortcutPressed: { backgroundColor: colors.mint50 },
  shortcutText: { fontSize: 12, fontWeight: '600', color: colors.stone700 },
});
