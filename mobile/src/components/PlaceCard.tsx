import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import { memo } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import {
  formatDistance,
  formatRating,
  isOpen24Hours,
  isSizeUnverified,
  sizeLabel,
} from '@/places/format';
import { STALE_LABEL } from '@/places/freshness';
import { colors } from '@/theme/colors';
import type { PlaceSummary, SizeCategory } from '@/types/place';
import { PlaceImage } from './PlaceImage';

type BadgeTone = 'mint' | 'stone' | 'visitor' | 'rose' | 'stale';

function Badge({ label, tone }: { label: string; tone: BadgeTone }) {
  return (
    <View style={[styles.badge, badgeStyles[tone]]}>
      <Text style={[styles.badgeText, badgeTextStyles[tone]]}>{label}</Text>
    </View>
  );
}

/**
 * 장소 목록 한 칸 (웹 검색 결과 휴대폰 화면과 같은 모양): 왼쪽 작은 사진, 유형·이름·주소, 배지, 평점·거리.
 * 배지: 24시, 허용 크기(공식), 크기 조건 확인 필요(정보 없음), 방문자 확인(같이 다녀왔어요 기록, 공식과 구분해 점선),
 * 오래된 정보(마지막 확인일이 1년보다 전, TSK-APP-009).
 */
export const PlaceCard = memo(function PlaceCard({
  place,
  sizeCategory = null,
}: {
  place: PlaceSummary;
  /** 검색에서 고른 크기 (있을 때만 크기 관련 배지) */
  sizeCategory?: SizeCategory | null;
}) {
  const distance = formatDistance(place.distanceKm);
  const rating = formatRating(place.rating, place.reviewCount);
  const summary = [place.categoryName, place.name, `평점 ${rating}`, distance && `거리 ${distance}`]
    .filter(Boolean)
    .join(', ');

  return (
    <Pressable
      onPress={() => router.push({ pathname: '/place/[id]', params: { id: place.id, name: place.name } })}
      accessibilityRole="button"
      accessibilityLabel={summary}
      style={({ pressed }) => [styles.card, pressed && styles.pressed]}
      testID={`place-${place.id}`}
    >
      <PlaceImage place={place} style={styles.thumb} />
      <View style={styles.body}>
        {place.categoryName ? <Text style={styles.category}>{place.categoryName}</Text> : null}
        <Text style={styles.name} numberOfLines={1}>
          {place.name}
        </Text>
        {place.address ? (
          <Text style={styles.address} numberOfLines={1}>
            {place.address}
          </Text>
        ) : null}
        <View style={styles.badges}>
          {isOpen24Hours(place.operatingHours) ? <Badge label="24시" tone="rose" /> : null}
          {(place.allowedSizes ?? []).map((size) => (
            <Badge key={size} label={sizeLabel(size)} tone="mint" />
          ))}
          {isSizeUnverified(place, sizeCategory) ? <Badge label="크기 조건 확인 필요" tone="stone" /> : null}
          {place.visitorSizeConfirmed && sizeCategory ? (
            <Badge label={`방문자 확인: ${sizeLabel(sizeCategory)} 다녀감`} tone="visitor" />
          ) : null}
          {place.stale ? <Badge label={STALE_LABEL} tone="stale" /> : null}
        </View>
        <View style={styles.meta}>
          <View style={styles.rating}>
            <Ionicons name="star" size={12} color={colors.amber500} />
            <Text style={styles.ratingText}>{rating}</Text>
          </View>
          {distance ? <Text style={styles.distance}>{distance}</Text> : null}
        </View>
      </View>
    </Pressable>
  );
});

const styles = StyleSheet.create({
  card: {
    flexDirection: 'row',
    gap: 12,
    padding: 12,
    backgroundColor: colors.white,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: colors.stone100,
  },
  pressed: { backgroundColor: colors.cream100 },
  thumb: { width: 92, height: 92, borderRadius: 14 },
  body: { flex: 1, minWidth: 0, gap: 2 },
  category: { fontSize: 11, fontWeight: '700', color: colors.amber700 },
  name: { fontSize: 16, fontWeight: '800', color: colors.stone800 },
  address: { fontSize: 12, color: colors.stone500 },
  badges: { flexDirection: 'row', flexWrap: 'wrap', gap: 4, marginTop: 4 },
  badge: { borderRadius: 999, borderWidth: 1, paddingHorizontal: 7, paddingVertical: 2 },
  badgeText: { fontSize: 10, fontWeight: '700' },
  meta: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginTop: 'auto', paddingTop: 4 },
  rating: { flexDirection: 'row', alignItems: 'center', gap: 3 },
  ratingText: { fontSize: 12, color: colors.amber600, fontWeight: '700' },
  distance: { fontSize: 12, color: colors.stone500 },
});

const badgeStyles = StyleSheet.create({
  mint: { backgroundColor: colors.mint50, borderColor: '#bfe9d6' },
  stone: { backgroundColor: colors.stone100, borderColor: colors.stone200 },
  visitor: { backgroundColor: colors.amber50, borderColor: '#fcd34d', borderStyle: 'dashed' },
  rose: { backgroundColor: '#fff1f2', borderColor: '#fecdd3' },
  stale: { backgroundColor: colors.amber50, borderColor: '#fde68a' },
});

const badgeTextStyles = StyleSheet.create({
  mint: { color: colors.mint700 },
  stone: { color: colors.stone500 },
  visitor: { color: colors.amber700 },
  rose: { color: '#e11d48' },
  stale: { color: colors.amber700 },
});
