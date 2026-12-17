import type Ionicons from '@expo/vector-icons/Ionicons';
import type { ComponentProps } from 'react';
import type { PlaceCategory } from '@/types/place';

/**
 * 산책 예보 도우미 (TSK-APP-008, 웹 utils/walkForecast.ts·walkIndex.ts와 같은 문구). 점수 계산은 서버가 한다.
 */

export type WalkGrade = 'GOOD' | 'NORMAL' | 'BAD' | 'VERY_BAD';

export interface WalkForecastHour {
  hour: number;
  score: number;
  grade: WalkGrade;
  temperature: number | null;
  precipitationProbability: number | null;
  precipitation: string | null;
  rainfallMm: number | null;
  sky: string | null;
}

export interface WalkForecastDay {
  /** yyyy-MM-dd */
  date: string;
  score: number;
  grade: WalkGrade;
  gradeLabel: string;
  message: string;
  reasons: string[];
  minTemperature: number | null;
  maxTemperature: number | null;
  maxPrecipitationProbability: number | null;
  precipitation: string | null;
  air: { grade: number; gradeLabel: string } | null;
  bestTime: { startHour: number; endHour: number; grade: WalkGrade } | null;
  prep: string[];
  hours: WalkForecastHour[];
}

/** GET /walk-forecast?lat=&lng= */
export interface WalkForecast {
  days: WalkForecastDay[];
  airRegion: string | null;
  forecastBaseTime: string | null;
  partial: boolean;
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** 0 → 오늘, 1 → 내일, 2 → 모레 */
export const dayName = (index: number): string => ['오늘', '내일', '모레'][index] ?? '';
/** 0 → 오늘은 */
export const dayTopic = (index: number): string => ['오늘은', '내일은', '모레는'][index] ?? '';

/** "2026-12-10" → "12/10 (목)" */
export function formatShortDate(date: string): string {
  const [y, m, d] = date.split('-').map(Number);
  return `${m}/${d} (${WEEKDAYS[new Date(y, m - 1, d).getDay()]})`;
}

const hourLabel = (hour: number): { period: string; h: number } => {
  const h = hour % 24;
  if (h === 0) return { period: '밤', h: 12 };
  if (h < 12) return { period: '오전', h };
  if (h === 12) return { period: '낮', h: 12 };
  return { period: '오후', h: h - 12 };
};

/** (13, 15) → "오후 1~3시", (11, 13) → "오전 11시~낮 1시" */
export function formatHourRange(start: number, end: number): string {
  const a = hourLabel(start);
  const b = hourLabel(end);
  return a.period === b.period ? `${a.period} ${a.h}~${b.h}시` : `${a.period} ${a.h}시~${b.period} ${b.h}시`;
}

/** "3 / 7℃" (최저 / 최고). 값이 없으면 빈 문자열 */
export function formatTempRange(day: Pick<WalkForecastDay, 'minTemperature' | 'maxTemperature'>): string {
  if (day.minTemperature == null || day.maxTemperature == null) return '';
  return `${Math.round(day.minTemperature)} / ${Math.round(day.maxTemperature)}℃`;
}

/** 강수확률: 없으면 "없음", 받지 못했으면 빈 문자열 */
export function formatRainChance(day: Pick<WalkForecastDay, 'maxPrecipitationProbability'>): string {
  const p = day.maxPrecipitationProbability;
  if (p == null) return '';
  return p <= 0 ? '없음' : `${p}%`;
}

/** 첫 말: "내일은 산책하기 좋은 날이에요. 오후 1~3시에 나가요!" */
export function bubbleLine(day: WalkForecastDay, index: number): string {
  const first = `${dayTopic(index)} ${day.message}`;
  return day.bestTime ? `${first} ${formatHourRange(day.bestTime.startHour, day.bestTime.endHour)}에 나가요!` : first;
}

/** 말풍선 차례: 첫 말, 그다음 감점 이유들 (캐릭터를 누를 때마다) */
export function bubbleLines(day: WalkForecastDay, index: number): string[] {
  return [bubbleLine(day, index), ...day.reasons];
}

/** 막대그래프 시간: 06·09·12·15·18·21시 중 예보가 있는 시간 */
export const BAR_HOURS = [6, 9, 12, 15, 18, 21] as const;
export function pickBarHours(hours: WalkForecastHour[]): WalkForecastHour[] {
  return BAR_HOURS.map((h) => hours.find((x) => x.hour === h)).filter((x): x is WalkForecastHour => !!x);
}

export const isInBestTime = (hour: number, best: WalkForecastDay['bestTime']): boolean =>
  !!best && hour >= best.startHour && hour < best.endHour;

type IconName = ComponentProps<typeof Ionicons>['name'];

/** 날씨 그림 하나: 비·눈 > 흐림 > 맑음 */
export function weatherIcon(day: WalkForecastDay): { name: IconName; color: string } {
  if (day.precipitation === '눈' || day.precipitation === '비/눈') return { name: 'snow-outline', color: '#0284c7' };
  if (day.precipitation) return { name: 'rainy-outline', color: '#2563eb' };
  const daytime = day.hours.filter((h) => h.hour >= 7 && h.hour <= 21);
  const cloudy = daytime.filter((h) => h.sky === '흐림' || h.sky === '구름많음').length;
  return cloudy > daytime.length / 2 ? { name: 'cloudy-outline', color: '#78716c' } : { name: 'sunny-outline', color: '#d97706' };
}

/** 등급 색: 배지 바탕·글자, 막대 진한·옅은 색 */
export const GRADE_COLORS: Record<WalkGrade, { bg: string; fg: string; bar: string; barLight: string }> = {
  GOOD: { bg: '#eefbf5', fg: '#1d7758', bar: '#2fb585', barLight: '#a7e6cb' },
  NORMAL: { bg: '#fffbeb', fg: '#b45309', bar: '#f59e0b', barLight: '#fde68a' },
  BAD: { bg: '#fff7ed', fg: '#c2410c', bar: '#ea580c', barLight: '#fed7aa' },
  VERY_BAD: { bg: '#fef2f2', fg: '#b91c1c', bar: '#dc2626', barLight: '#fecaca' },
};

/** "나쁨" 이하면 실내에서 함께 있을 곳을, 아니면 밖으로 나갈 곳을 권한다 */
export const isIndoorRecommended = (grade: WalkGrade): boolean => grade === 'BAD' || grade === 'VERY_BAD';

export const INDOOR_SHORTCUTS: { category: PlaceCategory; label: string }[] = [
  { category: 'CAFE', label: '음식점·카페' },
  { category: 'CULTURE', label: '문화시설' },
  { category: 'SHOPPING', label: '쇼핑' },
];

export const OUTDOOR_SHORTCUTS: { category: PlaceCategory; label: string }[] = [
  { category: 'PARK', label: '근처 공원' },
  { category: 'CAFE', label: '음식점·카페' },
];

/** 기준 위치 한 줄: "내 위치 기준 · 미세먼지 서울 권역" */
export function areaLabel(usingMyLocation: boolean, airRegion: string | null): string {
  const base = usingMyLocation ? '내 위치 기준' : '서울 기준';
  return airRegion ? `${base} · 미세먼지 ${airRegion} 권역` : base;
}
