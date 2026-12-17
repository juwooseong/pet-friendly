import Ionicons from '@expo/vector-icons/Ionicons';
import { Image } from 'expo-image';
import { useState } from 'react';
import {
  FlatList,
  Modal,
  Pressable,
  StyleSheet,
  Text,
  useWindowDimensions,
  View,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { GalleryImage } from '@/places/detail';
import { isNoDerivativeLicense } from '@/places/format';
import { colors } from '@/theme/colors';

/**
 * 장소 사진 넘겨 보기 (TSK-APP-004). 가로로 넘기고, 누르면 검은 화면에 크게(자르지 않고).
 * 변경금지(공공누리 제3·4유형) 사진은 목록에서도 자르지 않는다 (ADR-012).
 * 사진이 없으면 "사진 준비 중".
 */
export function PhotoGallery({
  images,
  name,
  caption,
  onIndexChange,
}: {
  images: GalleryImage[];
  name: string;
  /** 크게 보기 아래 출처 문구 */
  caption?: string | null;
  onIndexChange?: (index: number) => void;
}) {
  const { width } = useWindowDimensions();
  const height = Math.round((width * 3) / 4);
  const [index, setIndex] = useState(0);
  const [viewerOpen, setViewerOpen] = useState(false);
  const [broken, setBroken] = useState<Set<string>>(() => new Set());

  const changeIndex = (next: number) => {
    if (next === index) return;
    setIndex(next);
    onIndexChange?.(next);
  };
  const onScrollEnd = (event: NativeSyntheticEvent<NativeScrollEvent>) =>
    changeIndex(Math.round(event.nativeEvent.contentOffset.x / width));

  if (images.length === 0) {
    return (
      <View style={[styles.placeholder, { height: Math.round(height * 0.6) }]} accessibilityLabel="사진 준비 중">
        <Ionicons name="paw" size={32} color={colors.amber500} />
        <Text style={styles.placeholderText}>사진 준비 중</Text>
      </View>
    );
  }

  const current = images[index];

  return (
    <View>
      <FlatList
        data={images}
        keyExtractor={(image, i) => `${i}:${image.uri}`}
        horizontal
        pagingEnabled
        showsHorizontalScrollIndicator={false}
        onMomentumScrollEnd={onScrollEnd}
        getItemLayout={(_, i) => ({ length: width, offset: width * i, index: i })}
        renderItem={({ item, index: i }) => (
          <Pressable
            onPress={() => setViewerOpen(true)}
            accessibilityRole="imagebutton"
            accessibilityLabel={`${name} 사진 ${i + 1}/${images.length}, 크게 보기`}
            style={{ width, height }}
          >
            {broken.has(item.uri) ? (
              <View style={[styles.placeholder, { height }]}>
                <Ionicons name="image-outline" size={28} color={colors.stone400} />
                <Text style={styles.placeholderText}>사진을 불러오지 못했어요</Text>
              </View>
            ) : (
              <>
                {/* 남는 칸은 같은 사진을 흐리게 (변경금지 사진은 크림색 그대로) */}
                {!isNoDerivativeLicense(item.copyrightType) ? (
                  <Image source={{ uri: item.uri }} style={StyleSheet.absoluteFill} contentFit="cover" blurRadius={24} />
                ) : null}
                <Image
                  source={{ uri: item.uri }}
                  style={StyleSheet.absoluteFill}
                  contentFit="contain"
                  transition={150}
                  testID={`photo-${i}`}
                  onError={() => setBroken((prev) => new Set(prev).add(item.uri))}
                />
              </>
            )}
          </Pressable>
        )}
        style={styles.strip}
        testID="photo-strip"
      />
      <View style={styles.counter} pointerEvents="none">
        <Ionicons name="expand-outline" size={12} color={colors.white} />
        <Text style={styles.counterText}>{images.length > 1 ? `${index + 1} / ${images.length}` : '크게 보기'}</Text>
      </View>
      {current?.visitor ? (
        <View style={styles.visitorTag} pointerEvents="none">
          <Text style={styles.visitorText}>방문자 사진</Text>
        </View>
      ) : null}

      <PhotoViewer
        visible={viewerOpen}
        images={images}
        startIndex={index}
        caption={[current?.visitor ? '방문자 사진' : null, caption].filter(Boolean).join(' · ')}
        onClose={() => setViewerOpen(false)}
      />
    </View>
  );
}

function PhotoViewer({
  visible,
  images,
  startIndex,
  caption,
  onClose,
}: {
  visible: boolean;
  images: GalleryImage[];
  startIndex: number;
  caption: string;
  onClose: () => void;
}) {
  const { width, height } = useWindowDimensions();
  const insets = useSafeAreaInsets();
  const [index, setIndex] = useState(startIndex);

  return (
    <Modal visible={visible} animationType="fade" onRequestClose={onClose} onShow={() => setIndex(startIndex)}>
      <View style={styles.viewer}>
        <FlatList
          data={images}
          keyExtractor={(image, i) => `${i}:${image.uri}`}
          horizontal
          pagingEnabled
          initialScrollIndex={startIndex}
          getItemLayout={(_, i) => ({ length: width, offset: width * i, index: i })}
          onMomentumScrollEnd={(e) => setIndex(Math.round(e.nativeEvent.contentOffset.x / width))}
          showsHorizontalScrollIndicator={false}
          renderItem={({ item }) => (
            <Image source={{ uri: item.uri }} style={{ width, height }} contentFit="contain" />
          )}
        />
        <View style={[styles.viewerTop, { paddingTop: insets.top + 8 }]}>
          <Text style={styles.viewerCount}>{images.length > 1 ? `${index + 1} / ${images.length}` : ''}</Text>
          <Pressable onPress={onClose} accessibilityRole="button" accessibilityLabel="닫기" hitSlop={12} style={styles.close}>
            <Ionicons name="close" size={26} color={colors.white} />
          </Pressable>
        </View>
        {caption ? (
          <Text style={[styles.viewerCaption, { paddingBottom: insets.bottom + 12 }]}>{caption}</Text>
        ) : null}
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  strip: { backgroundColor: colors.cream100 },
  placeholder: { alignItems: 'center', justifyContent: 'center', gap: 6, backgroundColor: colors.amber50 },
  placeholderText: { fontSize: 13, color: colors.stone500 },
  counter: {
    position: 'absolute',
    right: 12,
    bottom: 12,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    backgroundColor: 'rgba(41,37,36,0.65)',
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  counterText: { fontSize: 12, fontWeight: '700', color: colors.white },
  visitorTag: {
    position: 'absolute',
    left: 12,
    bottom: 12,
    backgroundColor: 'rgba(41,37,36,0.65)',
    borderRadius: 999,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  visitorText: { fontSize: 12, fontWeight: '700', color: colors.white },
  viewer: { flex: 1, backgroundColor: '#000' },
  viewerTop: {
    position: 'absolute',
    top: 0,
    left: 0,
    right: 0,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 16,
  },
  viewerCount: { fontSize: 14, fontWeight: '700', color: colors.white },
  close: { padding: 4 },
  viewerCaption: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    paddingTop: 12,
    paddingHorizontal: 16,
    fontSize: 12,
    color: '#d6d3d1',
    textAlign: 'center',
    backgroundColor: 'rgba(0,0,0,0.5)',
  },
});
