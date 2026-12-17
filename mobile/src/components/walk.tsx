import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { Character, type CharacterPose } from '@/components/Character';
import { colors } from '@/theme/colors';
import {
  bubbleLines,
  dayName,
  dayTopic,
  formatShortDate,
  formatTempRange,
  GRADE_COLORS,
  INDOOR_SHORTCUTS,
  isInBestTime,
  isIndoorRecommended,
  OUTDOOR_SHORTCUTS,
  pickBarHours,
  weatherIcon,
  type WalkForecastDay,
  type WalkGrade,
} from '@/walk/forecast';

/** 산책 예보 조각 (TSK-APP-008): 홈 카드와 산책 화면이 함께 쓴다 */

/** 콩이는 나가기 좋은 날, 나비는 확인이 필요한 날 (웹 WALK_GRADE_STYLES와 같음) */
const GRADE_POSE: Record<WalkGrade, CharacterPose> = {
  GOOD: 'kongi-sniff',
  NORMAL: 'kongi-curious',
  BAD: 'nabi-inspect',
  VERY_BAD: 'nabi-memo',
};

export function GradeBadge({ grade, label, score }: { grade: WalkGrade; label: string; score?: number }) {
  const tone = GRADE_COLORS[grade];
  return (
    <View style={[styles.badge, { backgroundColor: tone.bg }]}>
      <Text style={[styles.badgeText, { color: tone.fg }]}>
        {label}
        {score != null ? ` ${score}점` : ''}
      </Text>
    </View>
  );
}

/** 오늘·내일·모레 고르기 */
export function DayTabs({
  days,
  selected,
  onSelect,
  detailed,
}: {
  days: WalkForecastDay[];
  selected: number;
  onSelect: (index: number) => void;
  /** 산책 화면: 날짜·날씨 그림·기온까지 */
  detailed?: boolean;
}) {
  return (
    <View style={styles.tabs} accessibilityRole="tablist">
      {days.map((day, i) => {
        const on = i === selected;
        const icon = weatherIcon(day);
        return (
          <Pressable
            key={day.date}
            onPress={() => onSelect(i)}
            accessibilityRole="tab"
            accessibilityState={{ selected: on }}
            accessibilityLabel={`${dayName(i)} ${day.gradeLabel}`}
            style={[styles.tab, on && styles.tabOn]}
          >
            <Text style={[styles.tabName, on && styles.tabNameOn]}>{dayName(i)}</Text>
            {detailed ? (
              <>
                <Text style={styles.tabDate}>{formatShortDate(day.date)}</Text>
                <Ionicons name={icon.name} size={22} color={icon.color} />
                <Text style={styles.tabTemp}>{formatTempRange(day)}</Text>
              </>
            ) : null}
            <GradeBadge grade={day.grade} label={day.gradeLabel} />
          </Pressable>
        );
      })}
    </View>
  );
}

/** 말풍선: 누르면 그날의 다른 말(감점 이유)을 차례로 */
export function WalkBubble({ day, index }: { day: WalkForecastDay; index: number }) {
  const lines = bubbleLines(day, index);
  // 다른 날을 고르거나 예보가 바뀌면(내 위치로 보기) 첫 말부터
  const key = `${index}|${lines.join('|')}`;
  const [line, setLine] = useState({ key, n: 0 });
  const n = line.key === key ? line.n : 0;
  const tone = GRADE_COLORS[day.grade];
  return (
    <Pressable
      onPress={() => setLine({ key, n: n + 1 })}
      accessibilityRole="button"
      accessibilityHint={lines.length > 1 ? '누르면 다른 이야기를 해요' : undefined}
      style={styles.bubbleRow}
    >
      <Character pose={GRADE_POSE[day.grade]} height={64} />
      <View style={[styles.bubble, { backgroundColor: tone.bg }]}>
        <Text style={styles.bubbleText}>{lines[n % lines.length]}</Text>
      </View>
    </Pressable>
  );
}

/** 준비물 칩 */
export function PrepList({ items }: { items: string[] }) {
  if (items.length === 0) return null;
  return (
    <View style={styles.chips}>
      {items.map((item) => (
        <View key={item} style={styles.prep}>
          <Text style={styles.prepText}>{item}</Text>
        </View>
      ))}
    </View>
  );
}

/** 나쁜 날은 실내 동반 장소, 아니면 공원·카페 바로가기 (탐색 탭을 그 유형으로) */
export function PlaceShortcuts({ day, index }: { day: WalkForecastDay; index: number }) {
  const indoor = isIndoorRecommended(day.grade);
  const items = indoor ? INDOOR_SHORTCUTS : OUTDOOR_SHORTCUTS;
  return (
    <View style={styles.shortcuts} testID={indoor ? 'walk-indoor' : 'walk-outdoor'}>
      <Text style={[styles.shortcutTitle, indoor ? styles.indoorTitle : styles.outdoorTitle]}>
        {dayTopic(index)} {indoor ? '실내에서 함께 있어요' : '밖으로 나가요'}
      </Text>
      <View style={styles.chips}>
        {items.map((item) => (
          <Pressable
            key={item.category}
            onPress={() => router.navigate({ pathname: '/search', params: { category: item.category, t: String(Date.now()) } })}
            accessibilityRole="link"
            style={({ pressed }) => [styles.shortcut, pressed && styles.pressed]}
          >
            <Text style={styles.shortcutText}>{item.label}</Text>
          </Pressable>
        ))}
      </View>
    </View>
  );
}

/** 시간별 막대 (06~21시 3시간마다). 좋은 시간은 진하게 */
export function HourBars({ day, index }: { day: WalkForecastDay; index: number }) {
  const bars = pickBarHours(day.hours);
  if (bars.length === 0) return <Text style={styles.muted}>{dayTopic(index)} 낮 시간 예보가 남아 있지 않아요.</Text>;
  return (
    <View style={styles.bars}>
      {bars.map((bar) => {
        const best = isInBestTime(bar.hour, day.bestTime);
        const tone = GRADE_COLORS[bar.grade];
        return (
          <View
            key={bar.hour}
            style={styles.barCol}
            accessible
            accessibilityLabel={`${bar.hour}시 ${bar.score}점${best ? ', 추천' : ''}`}
          >
            <Text style={styles.barScore}>{bar.score}</Text>
            <View style={styles.barTrack}>
              <View style={[styles.bar, { height: `${Math.max(8, bar.score)}%`, backgroundColor: best ? tone.bar : tone.barLight }]} />
            </View>
            <Text style={[styles.barLabel, best && styles.barLabelBest]}>{bar.hour}시</Text>
          </View>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  badge: { alignSelf: 'center', borderRadius: 999, paddingHorizontal: 8, paddingVertical: 2 },
  badgeText: { fontSize: 11, fontWeight: '800' },
  tabs: { flexDirection: 'row', gap: 8 },
  tab: {
    flex: 1,
    alignItems: 'center',
    gap: 4,
    paddingVertical: 8,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: colors.stone200,
    backgroundColor: colors.white,
  },
  tabOn: { borderColor: colors.amber500, backgroundColor: colors.amber50 },
  tabName: { fontSize: 13, fontWeight: '700', color: colors.stone500 },
  tabNameOn: { color: colors.stone800 },
  tabDate: { fontSize: 11, color: colors.stone500 },
  tabTemp: { fontSize: 12, fontWeight: '700', color: colors.stone700 },
  bubbleRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  bubble: { flex: 1, borderRadius: 16, paddingHorizontal: 14, paddingVertical: 10 },
  bubbleText: { fontSize: 14, lineHeight: 20, fontWeight: '700', color: colors.stone800 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 6 },
  prep: { borderRadius: 999, backgroundColor: colors.stone100, paddingHorizontal: 10, paddingVertical: 5 },
  prepText: { fontSize: 12, fontWeight: '700', color: colors.stone700 },
  shortcuts: { gap: 8 },
  shortcutTitle: { fontSize: 14, fontWeight: '800' },
  indoorTitle: { color: colors.amber700 },
  outdoorTitle: { color: colors.mint700 },
  shortcut: {
    borderRadius: 999,
    borderWidth: 1,
    borderColor: '#bfe9d6',
    backgroundColor: colors.white,
    paddingHorizontal: 14,
    paddingVertical: 8,
  },
  shortcutText: { fontSize: 13, fontWeight: '600', color: colors.mint700 },
  pressed: { opacity: 0.7 },
  muted: { fontSize: 13, color: colors.stone500 },
  bars: { flexDirection: 'row', gap: 8, height: 150, alignItems: 'flex-end' },
  barCol: { flex: 1, alignItems: 'center', gap: 4, height: '100%' },
  barScore: { fontSize: 11, color: colors.stone500 },
  barTrack: { flex: 1, width: '70%', justifyContent: 'flex-end' },
  bar: { width: '100%', borderRadius: 8 },
  barLabel: { fontSize: 11, color: colors.stone500 },
  barLabelBest: { fontWeight: '800', color: colors.stone800 },
});
