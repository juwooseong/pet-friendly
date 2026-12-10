/**
 * 산책 예보 화면 도우미 (TSK-FE-041). 점수 계산은 서버가 한다 (TSK-BE-043, docs/2-architecture/API.md).
 */
import type { WalkGrade } from '@/utils/walkIndex';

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

export interface WalkForecast {
  days: WalkForecastDay[];
  airRegion: string | null;
  forecastBaseTime: string | null;
  partial: boolean;
}

const DAY_NAMES = ['오늘', '내일', '모레'];
const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** 0 → 오늘, 1 → 내일, 2 → 모레 */
export const dayName = (index: number): string => DAY_NAMES[index] ?? '';

/** 0 → 오늘은, 1 → 내일은, 2 → 모레는 */
export const dayTopic = (index: number): string => ['오늘은', '내일은', '모레는'][index] ?? '';

/** "2026-12-10" → "12/10 (목)" */
export const formatShortDate = (date: string): string => {
  const [y, m, d] = date.split('-').map(Number);
  const weekday = WEEKDAYS[new Date(y, m - 1, d).getDay()];
  return `${m}/${d} (${weekday})`;
};

/** 13 → "오후 1시", 0 → "밤 12시", 9 → "오전 9시" */
const hourLabel = (hour: number): { period: string; h: number } => {
  const h = hour % 24;
  if (h === 0) return { period: '밤', h: 12 };
  if (h < 12) return { period: '오전', h };
  if (h === 12) return { period: '낮', h: 12 };
  return { period: '오후', h: h - 12 };
};

/** (13, 15) → "오후 1~3시", (11, 13) → "오전 11시~낮 1시" */
export const formatHourRange = (start: number, end: number): string => {
  const a = hourLabel(start);
  const b = hourLabel(end);
  return a.period === b.period ? `${a.period} ${a.h}~${b.h}시` : `${a.period} ${a.h}시~${b.period} ${b.h}시`;
};

/** "3 / 7℃" (최저 / 최고, 반올림). 값이 없으면 빈 문자열 */
export const formatTempRange = (day: Pick<WalkForecastDay, 'minTemperature' | 'maxTemperature'>): string => {
  if (day.minTemperature == null || day.maxTemperature == null) return '';
  return `${Math.round(day.minTemperature)} / ${Math.round(day.maxTemperature)}℃`;
};

/** 막대그래프에 쓸 시간: 06·09·12·15·18·21시 중 예보가 있는 시간 */
export const BAR_HOURS = [6, 9, 12, 15, 18, 21] as const;
export const pickBarHours = (hours: WalkForecastHour[]): WalkForecastHour[] =>
  BAR_HOURS.map((h) => hours.find((x) => x.hour === h)).filter((x): x is WalkForecastHour => !!x);

/** 막대가 좋은 시간 안에 드는지 */
export const isInBestTime = (hour: number, best: WalkForecastDay['bestTime']): boolean =>
  !!best && hour >= best.startHour && hour < best.endHour;

/** 날씨 그림 하나: 비·눈 > 흐림 > 맑음 */
export const weatherIcon = (day: WalkForecastDay): string => {
  if (day.precipitation === '눈' || day.precipitation === '비/눈') return 'ri-snowy-line';
  if (day.precipitation) return 'ri-showers-line';
  const daytime = day.hours.filter((h) => h.hour >= 7 && h.hour <= 21);
  const cloudy = daytime.filter((h) => h.sky === '흐림' || h.sky === '구름많음').length;
  return cloudy > daytime.length / 2 ? 'ri-cloudy-line' : 'ri-sun-line';
};

/** "2026-12-10" → "12월 10일 (목)" */
export const formatLongDate = (date: string): string => {
  const [y, m, d] = date.split('-').map(Number);
  return `${m}월 ${d}일 (${WEEKDAYS[new Date(y, m - 1, d).getDay()]})`;
};

/** 강수확률 한 칸: 없으면 "없음", 받지 못했으면 빈 문자열 */
export const formatRainChance = (day: Pick<WalkForecastDay, 'maxPrecipitationProbability'>): string => {
  const p = day.maxPrecipitationProbability;
  if (p == null) return '';
  return p <= 0 ? '없음' : `${p}%`;
};

/** 날씨 그림 색 */
export const WEATHER_ICON_COLORS: Record<string, string> = {
  'ri-sun-line': 'text-amber-600',
  'ri-cloudy-line': 'text-stone-500',
  'ri-showers-line': 'text-blue-600',
  'ri-snowy-line': 'text-sky-600',
};
