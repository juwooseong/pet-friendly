import { router, Stack } from 'expo-router';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { PrimaryButton } from '@/components/form';
import { ReviewItem } from '@/components/ReviewItem';
import { useDeleteReview, useMyReviews } from '@/reviews/useReviews';
import { colors } from '@/theme/colors';

/** 내가 쓴 리뷰 (TSK-APP-006, 웹 /mypage/reviews): 장소 이름을 누르면 상세, 수정·삭제 */
export default function MyReviewsScreen() {
  const insets = useSafeAreaInsets();
  const { reviews, error, loading, retry } = useMyReviews();
  const remove = useDeleteReview();

  return (
    <>
      <Stack.Screen options={{ title: '내 리뷰' }} />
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
          data={reviews}
          keyExtractor={(review) => review.id}
          ListHeaderComponent={remove.error ? <Text style={styles.error}>{remove.error}</Text> : undefined}
          ListEmptyComponent={
            <View style={styles.empty}>
              <Text style={styles.emptyTitle}>아직 쓴 리뷰가 없어요</Text>
              <Text style={styles.emptyText}>다녀온 곳의 상세 화면에서 리뷰를 남겨 보세요.</Text>
              <Pressable onPress={() => router.navigate('/search')} accessibilityRole="link" hitSlop={8}>
                <Text style={styles.link}>장소 찾아보기</Text>
              </Pressable>
            </View>
          }
          renderItem={({ item }) => (
            <View style={styles.card}>
              <ReviewItem
                review={item}
                title={item.placeName}
                onPressTitle={() => router.push({ pathname: '/place/[id]', params: { id: item.placeId, name: item.placeName } })}
                onEdit={() =>
                  router.push({
                    pathname: '/place/[id]/review',
                    params: { id: item.placeId, name: item.placeName, reviewId: item.id },
                  })
                }
                onDelete={() => remove.confirmDelete(item)}
                busy={remove.deletingId === item.id}
              />
            </View>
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
  card: { backgroundColor: colors.white, borderRadius: 18, paddingHorizontal: 14, marginTop: -StyleSheet.hairlineWidth },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 48 },
  emptyTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700 },
  emptyText: { fontSize: 13, color: colors.stone500 },
  link: { fontSize: 14, fontWeight: '800', color: colors.amber600, paddingVertical: 6 },
});
