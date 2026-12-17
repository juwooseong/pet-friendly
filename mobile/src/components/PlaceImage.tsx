import Ionicons from '@expo/vector-icons/Ionicons';
import { Image } from 'expo-image';
import { useState } from 'react';
import { StyleSheet, Text, View, type StyleProp, type ViewStyle } from 'react-native';
import { imageSources, isNoDerivativeLicense } from '@/places/format';
import { colors } from '@/theme/colors';
import type { PlaceSummary } from '@/types/place';

/**
 * 장소 사진 (웹 PlaceImage와 같은 순서): 공식 사진 → 방문자 사진, 깨지면 다음 것.
 * 하나도 없으면 "사진 준비 중" (캐릭터 그림은 TSK-DES-003에서).
 */
export function PlaceImage({
  place,
  preferThumbnail = true,
  style,
}: {
  place: PlaceSummary;
  preferThumbnail?: boolean;
  style?: StyleProp<ViewStyle>;
}) {
  const sources = imageSources(place, preferThumbnail);
  // 장소가 바뀌면(목록 칸 재사용) 처음 사진부터 다시
  const [failed, setFailed] = useState<{ id: string; count: number }>({ id: place.id, count: 0 });
  const index = failed.id === place.id ? failed.count : 0;
  const source = sources[index];

  return (
    <View style={[styles.frame, style]}>
      {source ? (
        <>
          <Image
            source={{ uri: source.uri }}
            recyclingKey={`${place.id}:${index}`}
            contentFit={isNoDerivativeLicense(place.imageCopyrightType) && !source.visitor ? 'contain' : 'cover'}
            transition={150}
            style={StyleSheet.absoluteFill}
            accessibilityLabel={`${place.name} 사진`}
            onError={() => setFailed({ id: place.id, count: index + 1 })}
          />
          {source.visitor ? (
            <View style={styles.visitorTag}>
              <Text style={styles.visitorText}>방문자 사진</Text>
            </View>
          ) : null}
        </>
      ) : (
        <View style={styles.placeholder} accessibilityLabel="사진 준비 중">
          <Ionicons name="paw" size={22} color={colors.amber500} />
          <Text style={styles.placeholderText}>사진 준비 중</Text>
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  frame: { overflow: 'hidden', backgroundColor: colors.stone100 },
  placeholder: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 4, backgroundColor: colors.amber50 },
  placeholderText: { fontSize: 11, color: colors.stone500 },
  visitorTag: {
    position: 'absolute',
    left: 4,
    bottom: 4,
    backgroundColor: 'rgba(41,37,36,0.7)',
    borderRadius: 6,
    paddingHorizontal: 5,
    paddingVertical: 2,
  },
  visitorText: { fontSize: 9, fontWeight: '700', color: colors.white },
});
