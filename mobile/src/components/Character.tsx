import { Image } from 'expo-image';
import { StyleSheet, Text, View, type StyleProp, type ViewStyle } from 'react-native';
import { colors } from '@/theme/colors';

/**
 * 브랜드 캐릭터 그림 (TSK-DES-003, 웹 assets/characters와 같은 파일, docs/1-product/BRAND.md).
 * 콩이(코기)는 나가기 좋은 날·찾아보기, 나비(고양이)는 확인·기록. 투명 배경 WebP, 원래 비율 그대로.
 */
const POSES = {
  'kongi-sniff': { source: require('../../assets/characters/kongi-sniff.webp'), ratio: 360 / 282 },
  'kongi-curious': { source: require('../../assets/characters/kongi-curious.webp'), ratio: 236 / 360 },
  'kongi-camera': { source: require('../../assets/characters/kongi-camera.webp'), ratio: 268 / 360 },
  'kongi-lost': { source: require('../../assets/characters/kongi-lost.webp'), ratio: 278 / 360 },
  'nabi-inspect': { source: require('../../assets/characters/nabi-inspect.webp'), ratio: 290 / 360 },
  'nabi-memo': { source: require('../../assets/characters/nabi-memo.webp'), ratio: 329 / 360 },
  'nabi-review': { source: require('../../assets/characters/nabi-review.webp'), ratio: 332 / 360 },
  'kongi-face': { source: require('../../assets/characters/kongi-face.webp'), ratio: 222 / 256 },
  'nabi-face': { source: require('../../assets/characters/nabi-face.webp'), ratio: 254 / 256 },
  'duo-together': { source: require('../../assets/characters/duo-together.webp'), ratio: 640 / 429 },
} as const;

export type CharacterPose = keyof typeof POSES;

/** height 기준으로 그린다 (폭은 그림 비율대로). 꾸밈 그림이라 화면 읽기에서는 건너뛴다 */
export function Character({ pose, height, style }: { pose: CharacterPose; height: number; style?: StyleProp<ViewStyle> }) {
  const { source, ratio } = POSES[pose];
  return (
    <View style={style} accessible={false} importantForAccessibility="no-hide-descendants">
      <Image source={source} style={{ height, width: Math.round(height * ratio) }} contentFit="contain" />
    </View>
  );
}

/** 빈 목록·오류 안내: 캐릭터 + 제목 + 설명 + (버튼 등) */
export function StateMessage({
  pose,
  title,
  text,
  tone = 'plain',
  children,
}: {
  pose: CharacterPose;
  title: string;
  text?: string;
  tone?: 'plain' | 'error';
  children?: React.ReactNode;
}) {
  return (
    <View style={styles.state}>
      <Character pose={pose} height={120} />
      <Text style={[styles.title, tone === 'error' && styles.titleError]} accessibilityRole={tone === 'error' ? 'alert' : 'text'}>
        {title}
      </Text>
      {text ? <Text style={styles.text}>{text}</Text> : null}
      {children}
    </View>
  );
}

const styles = StyleSheet.create({
  state: { alignItems: 'center', gap: 8, paddingVertical: 32, paddingHorizontal: 16 },
  title: { fontSize: 16, fontWeight: '800', color: colors.stone700, textAlign: 'center' },
  titleError: { color: colors.stone700 },
  text: { fontSize: 13, lineHeight: 19, color: colors.stone500, textAlign: 'center' },
});
