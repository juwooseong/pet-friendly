import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import { useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { DayTabs, PlaceShortcuts, PrepList, WalkBubble } from '@/components/walk';
import { colors } from '@/theme/colors';
import { areaLabel, formatHourRange, formatRainChance, formatTempRange } from '@/walk/forecast';
import { useWalkForecast } from '@/walk/useWalkForecast';

/**
 * 홈 "콩이의 산책 예보" 카드 (TSK-APP-008, 웹 WalkIndexCard와 같은 내용).
 * 예보를 받지 못하면 카드를 숨긴다 — 홈의 다른 내용은 그대로.
 */
export function WalkCard() {
  const { state } = useWalkForecast();
  const [selected, setSelected] = useState(0);

  if (state.status !== 'ready') return null;
  const { forecast, usingMyLocation } = state;
  const index = Math.min(selected, forecast.days.length - 1);
  const day = forecast.days[index];
  const temp = formatTempRange(day);
  const rain = formatRainChance(day);

  return (
    <View style={styles.card} testID="walk-card">
      <View style={styles.head}>
        <Text style={styles.title}>콩이의 산책 예보</Text>
        <Text style={styles.area}>{areaLabel(usingMyLocation, null)}</Text>
      </View>
      <DayTabs days={forecast.days} selected={index} onSelect={setSelected} />
      <WalkBubble day={day} index={index} />
      <View style={styles.facts}>
        <Fact label="기온" value={temp || '정보 없음'} />
        <Fact label="비" value={rain ? (day.precipitation && rain !== '없음' ? `${day.precipitation} ${rain}` : rain) : '정보 없음'} />
        <Fact label="미세먼지" value={day.air?.gradeLabel ?? '정보 없음'} />
      </View>
      {day.bestTime ? (
        <Text style={styles.best}>좋은 시간 {formatHourRange(day.bestTime.startHour, day.bestTime.endHour)}</Text>
      ) : null}
      {day.prep.length > 0 ? (
        <View style={styles.block}>
          <Text style={styles.blockTitle}>산책 준비물</Text>
          <PrepList items={day.prep} />
        </View>
      ) : null}
      <PlaceShortcuts day={day} index={index} />
      <Pressable
        onPress={() => router.push('/walk')}
        accessibilityRole="link"
        style={({ pressed }) => [styles.more, pressed && styles.pressed]}
      >
        <Text style={styles.moreText}>시간별 예보 자세히 보기</Text>
        <Ionicons name="chevron-forward" size={16} color={colors.amber600} />
      </Pressable>
    </View>
  );
}

function Fact({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.fact}>
      <Text style={styles.factLabel}>{label}</Text>
      <Text style={styles.factValue}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.white, borderRadius: 24, padding: 16, gap: 12 },
  head: { flexDirection: 'row', alignItems: 'baseline', justifyContent: 'space-between' },
  title: { fontSize: 17, fontWeight: '800', color: colors.stone800 },
  area: { fontSize: 12, color: colors.stone500 },
  facts: { flexDirection: 'row', gap: 8 },
  fact: { flex: 1, backgroundColor: colors.cream50, borderRadius: 12, paddingVertical: 8, alignItems: 'center', gap: 2 },
  factLabel: { fontSize: 11, color: colors.stone500 },
  factValue: { fontSize: 13, fontWeight: '800', color: colors.stone700 },
  best: { fontSize: 13, fontWeight: '700', color: colors.mint700 },
  block: { gap: 6 },
  blockTitle: { fontSize: 13, fontWeight: '800', color: colors.stone700 },
  more: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 4, paddingVertical: 6 },
  moreText: { fontSize: 14, fontWeight: '800', color: colors.amber600 },
  pressed: { opacity: 0.7 },
});
