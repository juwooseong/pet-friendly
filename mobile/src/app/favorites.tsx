import Ionicons from '@expo/vector-icons/Ionicons';
import { router, Stack } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { PrimaryButton } from '@/components/form';
import { PlaceImage } from '@/components/PlaceImage';
import { errorMessage } from '@/data/useApiData';
import { removeFavorite, useFavorites, type Favorite } from '@/my/useMy';
import { formatRating } from '@/places/format';
import { colors } from '@/theme/colors';
import type { PlaceSummary } from '@/types/place';

/** 즐겨찾기 칸을 장소 사진 컴포넌트가 읽는 모양으로 (공식 사진 → 방문자 사진) */
function asPlace(favorite: Favorite): PlaceSummary {
  return {
    id: favorite.placeId,
    imageUrl: favorite.imageUrl,
    thumbnailUrl: null,
    imageCopyrightType: favorite.imageCopyrightType,
    reviewImageUrl: favorite.reviewImageUrl,
    reviewThumbnailUrl: favorite.reviewThumbnailUrl,
  } as PlaceSummary;
}

/** 즐겨찾기 (TSK-APP-007, 웹 /favorites): 저장한 순서대로, 누르면 상세, 하트로 빼기 */
export default function FavoritesScreen() {
  const insets = useSafeAreaInsets();
  const { favorites, error, loading, retry } = useFavorites();
  const [removingId, setRemovingId] = useState<string | null>(null);
  const [actionError, setActionError] = useState('');

  const remove = async (favorite: Favorite) => {
    setRemovingId(favorite.placeId);
    setActionError('');
    try {
      await removeFavorite(favorite.placeId);
    } catch (err) {
      setActionError(errorMessage(err, '즐겨찾기를 해제하지 못했어요.'));
    } finally {
      setRemovingId(null);
    }
  };

  return (
    <>
      <Stack.Screen options={{ title: '즐겨찾기' }} />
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
          data={favorites}
          keyExtractor={(favorite) => favorite.favoriteId}
          ListHeaderComponent={actionError ? <Text style={styles.error}>{actionError}</Text> : undefined}
          ListEmptyComponent={
            <View style={styles.empty}>
              <Ionicons name="heart-outline" size={32} color={colors.rose500} />
              <Text style={styles.emptyTitle}>아직 저장한 장소가 없어요</Text>
              <Text style={styles.emptyText}>가고 싶은 곳의 상세 화면에서 즐겨찾기를 눌러 보세요.</Text>
              <Pressable onPress={() => router.navigate('/search')} accessibilityRole="link" hitSlop={8}>
                <Text style={styles.link}>장소 찾아보기</Text>
              </Pressable>
            </View>
          }
          renderItem={({ item }) => (
            <Pressable
              onPress={() => router.push({ pathname: '/place/[id]', params: { id: item.placeId, name: item.placeName } })}
              accessibilityRole="button"
              accessibilityLabel={item.placeName}
              style={({ pressed }) => [styles.card, pressed && styles.pressed]}
              testID={`favorite-${item.placeId}`}
            >
              <PlaceImage place={asPlace(item)} style={styles.thumb} />
              <View style={styles.body}>
                {item.categoryName ? <Text style={styles.category}>{item.categoryName}</Text> : null}
                <Text style={styles.name} numberOfLines={1}>
                  {item.placeName}
                </Text>
                {item.address ? (
                  <Text style={styles.address} numberOfLines={1}>
                    {item.address}
                  </Text>
                ) : null}
                <Text style={styles.rating}>★ {formatRating(item.rating, item.reviewCount)}</Text>
              </View>
              <Pressable
                onPress={() => remove(item)}
                disabled={removingId === item.placeId}
                accessibilityRole="button"
                accessibilityLabel={`${item.placeName} 즐겨찾기 해제`}
                hitSlop={10}
                style={styles.heart}
              >
                <Ionicons name="heart" size={22} color={removingId === item.placeId ? colors.stone400 : colors.rose500} />
              </Pressable>
            </Pressable>
          )}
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
  empty: { alignItems: 'center', gap: 8, paddingVertical: 48 },
  emptyTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700 },
  emptyText: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
  link: { fontSize: 14, fontWeight: '800', color: colors.amber600, paddingVertical: 6 },
  card: { flexDirection: 'row', alignItems: 'center', gap: 12, backgroundColor: colors.white, borderRadius: 18, padding: 12 },
  pressed: { opacity: 0.75 },
  thumb: { width: 72, height: 72, borderRadius: 14 },
  body: { flex: 1, gap: 2 },
  category: { fontSize: 11, fontWeight: '700', color: colors.amber700 },
  name: { fontSize: 15, fontWeight: '800', color: colors.stone800 },
  address: { fontSize: 12, color: colors.stone500 },
  rating: { fontSize: 12, fontWeight: '700', color: colors.amber600 },
  heart: { padding: 6 },
});
