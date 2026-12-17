import Ionicons from '@expo/vector-icons/Ionicons';
import { Stack } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { PrimaryButton } from '@/components/form';
import { DayTabs, GradeBadge, HourBars, PlaceShortcuts, PrepList, WalkBubble } from '@/components/walk';
import { colors } from '@/theme/colors';
import { areaLabel, dayName, formatHourRange } from '@/walk/forecast';
import { useWalkForecast } from '@/walk/useWalkForecast';

/**
 * 산책 예보 (TSK-APP-008, 웹 /walk와 같은 내용): 오늘·내일·모레, 말풍선, 시간별 막대(좋은 시간 강조), 준비물,
 * 실내/야외 장소 바로가기, 출처. 위치는 이미 허락했으면 내 위치, 아니면 서울 — "내 위치로 보기"에서만 권한을 묻는다.
 */
export default function WalkScreen() {
  const insets = useSafeAreaInsets();
  const { state, notice, locating, locateMe, retry } = useWalkForecast();
  const [selected, setSelected] = useState(0);

  let body: React.ReactNode;
  if (state.status === 'loading') {
    body = (
      <View style={styles.center} accessibilityLabel="산책 예보를 불러오는 중">
        <ActivityIndicator color={colors.amber500} />
      </View>
    );
  } else if (state.status === 'error') {
    body = (
      <View style={styles.center}>
        <Text style={styles.errorTitle}>지금은 산책 예보를 불러올 수 없어요.</Text>
        <Text style={styles.muted}>기상청 예보를 받지 못했어요. 잠시 뒤 다시 시도해 주세요.</Text>
        <PrimaryButton title="다시 시도" onPress={retry} />
      </View>
    );
  } else {
    const { forecast, usingMyLocation } = state;
    const index = Math.min(selected, forecast.days.length - 1);
    const day = forecast.days[index];
    body = (
      <ScrollView style={styles.screen} contentContainerStyle={[styles.content, { paddingBottom: insets.bottom + 32 }]}>
        <View style={styles.areaRow}>
          <Text style={styles.area}>{areaLabel(usingMyLocation, forecast.airRegion)}</Text>
          {!usingMyLocation ? (
            <Pressable onPress={locateMe} disabled={locating} accessibilityRole="button" hitSlop={8} style={styles.locate}>
              <Ionicons name="locate" size={14} color={colors.amber600} />
              <Text style={styles.locateText}>{locating ? '위치 확인 중...' : '내 위치로 보기'}</Text>
            </Pressable>
          ) : null}
        </View>
        {notice ? <Text style={styles.notice}>{notice}</Text> : null}

        <DayTabs days={forecast.days} selected={index} onSelect={setSelected} detailed />

        <View style={styles.card}>
          <View style={styles.cardHead}>
            <Text style={styles.cardTitle}>{dayName(index)} 산책 지수</Text>
            <GradeBadge grade={day.grade} label={day.gradeLabel} score={day.score} />
          </View>
          <WalkBubble day={day} index={index} />
          <Text style={styles.summary}>
            {[
              day.maxPrecipitationProbability != null ? `강수확률 ${day.maxPrecipitationProbability}%` : '',
              day.air ? `미세먼지 ${day.air.gradeLabel}` : '',
            ]
              .filter(Boolean)
              .join(' · ')}
          </Text>
        </View>

        <View style={styles.card}>
          <View style={styles.cardHead}>
            <Text style={styles.cardTitle}>{dayName(index)} 시간별 산책 지수</Text>
            {day.bestTime ? (
              <Text style={styles.best}>좋은 시간 {formatHourRange(day.bestTime.startHour, day.bestTime.endHour)}</Text>
            ) : null}
          </View>
          <HourBars day={day} index={index} />
        </View>

        {day.prep.length > 0 ? (
          <View style={styles.card}>
            <Text style={styles.cardTitle}>{dayName(index)} 산책 준비물</Text>
            <PrepList items={day.prep} />
          </View>
        ) : null}

        <View style={styles.card}>
          <PlaceShortcuts day={day} index={index} />
        </View>

        <Text style={styles.source}>
          정보 출처 기상청 단기예보 · 에어코리아 미세먼지 예보. 예보는 바뀔 수 있어요.
          {forecast.partial ? ' 미세먼지 예보가 아직 없는 날은 날씨로만 계산했어요.' : ''}
        </Text>
      </ScrollView>
    );
  }

  return (
    <>
      <Stack.Screen options={{ title: '산책 예보' }} />
      {body}
    </>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.cream50 },
  content: { padding: 16, gap: 14 },
  center: { flex: 1, alignItems: 'stretch', justifyContent: 'center', gap: 12, padding: 24, backgroundColor: colors.cream50 },
  errorTitle: { fontSize: 16, fontWeight: '800', color: colors.stone700, textAlign: 'center' },
  muted: { fontSize: 13, color: colors.stone500, textAlign: 'center' },
  areaRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  area: { flex: 1, fontSize: 12, color: colors.stone500 },
  locate: { flexDirection: 'row', alignItems: 'center', gap: 4, paddingVertical: 4 },
  locateText: { fontSize: 13, fontWeight: '700', color: colors.amber600 },
  notice: { fontSize: 12, color: colors.amber700 },
  card: { backgroundColor: colors.white, borderRadius: 20, padding: 16, gap: 12 },
  cardHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  cardTitle: { fontSize: 15, fontWeight: '800', color: colors.stone800 },
  summary: { fontSize: 12, color: colors.stone500 },
  best: { fontSize: 12, fontWeight: '800', color: colors.mint700 },
  source: { fontSize: 11, lineHeight: 17, color: colors.stone400 },
});
