import Ionicons from '@expo/vector-icons/Ionicons';
import { Image } from 'expo-image';
import { useState } from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { absoluteImageUrl } from '@/places/format';
import { formatReviewDate, reviewVisitChips } from '@/reviews/rules';
import { colors } from '@/theme/colors';
import type { Review } from '@/types/review';

/** 별 다섯 개 중 rating개 채움 */
export function Stars({ rating, size = 14 }: { rating: number; size?: number }) {
  return (
    <View style={styles.stars} accessibilityLabel={`별점 ${rating}점`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Ionicons key={n} name={n <= rating ? 'star' : 'star-outline'} size={size} color={colors.amber500} />
      ))}
    </View>
  );
}

/** 사진 크게 보기 (검은 화면, 자르지 않고) */
export function PhotoViewer({ uri, onClose }: { uri: string | null; onClose: () => void }) {
  const insets = useSafeAreaInsets();
  return (
    <Modal visible={!!uri} transparent={false} animationType="fade" onRequestClose={onClose}>
      <View style={styles.viewer}>
        {uri ? <Image source={{ uri }} style={styles.viewerImage} contentFit="contain" accessibilityLabel="리뷰 사진" /> : null}
        <Pressable
          onPress={onClose}
          accessibilityRole="button"
          accessibilityLabel="사진 닫기"
          hitSlop={12}
          style={[styles.viewerClose, { top: insets.top + 12 }]}
        >
          <Ionicons name="close" size={28} color={colors.white} />
        </Pressable>
      </View>
    </Modal>
  );
}

/**
 * 리뷰 한 개 (TSK-APP-006, 웹 상세·내 리뷰와 같은 내용): 닉네임(내 리뷰에서는 장소 이름)·별점·같이 다녀왔어요 칩·내용·날짜,
 * 사진 썸네일(누르면 크게). 내 리뷰면 수정·삭제.
 */
export function ReviewItem({
  review,
  title,
  onPressTitle,
  onEdit,
  onDelete,
  busy,
}: {
  review: Review;
  /** 위쪽 굵은 글자 (장소 상세는 닉네임, 내 리뷰는 장소 이름) */
  title: string;
  onPressTitle?: () => void;
  onEdit?: () => void;
  onDelete?: () => void;
  busy?: boolean;
}) {
  const [viewing, setViewing] = useState<string | null>(null);
  const thumb = absoluteImageUrl(review.thumbnailUrl ?? review.imageUrl);
  const full = absoluteImageUrl(review.imageUrl);
  const chips = reviewVisitChips(review.visit);

  return (
    <View style={styles.item} testID={`review-${review.id}`}>
      <View style={styles.main}>
        <View style={styles.head}>
          {onPressTitle ? (
            <Pressable onPress={onPressTitle} accessibilityRole="link" style={styles.titleWrap}>
              <Text style={[styles.title, styles.titleLink]} numberOfLines={1}>
                {title}
              </Text>
            </Pressable>
          ) : (
            <Text style={[styles.title, styles.titleWrap]} numberOfLines={1}>
              {title}
            </Text>
          )}
          <Stars rating={review.rating} />
        </View>
        {chips.length > 0 ? (
          <View style={styles.chips}>
            {chips.map((chip) => (
              <View key={chip} style={styles.chip}>
                <Text style={styles.chipText}>{chip}</Text>
              </View>
            ))}
          </View>
        ) : null}
        <Text style={styles.content}>{review.content}</Text>
        <View style={styles.foot}>
          <Text style={styles.date}>{formatReviewDate(review.createdAt)}</Text>
          {onEdit || onDelete ? (
            <View style={styles.mine}>
              {onEdit ? (
                <Pressable onPress={onEdit} disabled={busy} accessibilityRole="button" accessibilityLabel="리뷰 수정" hitSlop={8}>
                  <Text style={styles.mineAction}>수정</Text>
                </Pressable>
              ) : null}
              {onDelete ? (
                <Pressable onPress={onDelete} disabled={busy} accessibilityRole="button" accessibilityLabel="리뷰 삭제" hitSlop={8}>
                  <Text style={[styles.mineAction, styles.deleteAction]}>{busy ? '지우는 중…' : '삭제'}</Text>
                </Pressable>
              ) : null}
            </View>
          ) : null}
        </View>
      </View>
      {thumb ? (
        <Pressable
          onPress={() => setViewing(full ?? thumb)}
          accessibilityRole="imagebutton"
          accessibilityLabel={`${review.userNickname}님 리뷰 사진 크게 보기`}
        >
          <Image source={{ uri: thumb }} style={styles.thumb} contentFit="cover" />
        </Pressable>
      ) : null}
      <PhotoViewer uri={viewing} onClose={() => setViewing(null)} />
    </View>
  );
}

const styles = StyleSheet.create({
  stars: { flexDirection: 'row', gap: 1 },
  item: {
    flexDirection: 'row',
    gap: 12,
    paddingVertical: 12,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: colors.stone200,
  },
  main: { flex: 1, gap: 6 },
  head: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  titleWrap: { flexShrink: 1 },
  title: { fontSize: 14, fontWeight: '800', color: colors.stone700 },
  titleLink: { color: colors.stone800 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 4 },
  chip: { borderRadius: 999, backgroundColor: colors.amber50, borderWidth: 1, borderColor: '#fcd34d', paddingHorizontal: 8, paddingVertical: 2 },
  chipText: { fontSize: 11, fontWeight: '700', color: colors.amber700 },
  content: { fontSize: 14, lineHeight: 21, color: colors.stone600 },
  foot: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  date: { fontSize: 12, color: colors.stone400 },
  mine: { flexDirection: 'row', gap: 14 },
  mineAction: { fontSize: 13, fontWeight: '700', color: colors.stone500, paddingVertical: 4 },
  deleteAction: { color: colors.rose500 },
  thumb: { width: 64, height: 64, borderRadius: 12, backgroundColor: colors.stone100 },
  viewer: { flex: 1, backgroundColor: '#000' },
  viewerImage: { flex: 1 },
  viewerClose: { position: 'absolute', right: 16 },
});
