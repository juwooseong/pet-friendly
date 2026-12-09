/**
 * 홈 "오늘 산책 지수" 카드 도우미 (TSK-FE-040). 점수 계산은 서버가 한다 (TSK-BE-042, docs/2-architecture/API.md).
 */
import type { CharacterPose } from '@/assets/characters';

export type WalkGrade = 'GOOD' | 'NORMAL' | 'BAD' | 'VERY_BAD';

export interface WalkIndex {
  score: number;
  grade: WalkGrade;
  gradeLabel: string;
  message: string;
  reasons: string[];
  partial: boolean;
  weather: {
    temperature: number | null;
    rainfallMm: number | null;
    precipitation: string | null;
    windSpeed: number | null;
    humidity: number | null;
    observedAt: string | null;
  } | null;
  air: {
    stationName: string;
    distanceKm: number | null;
    pm10: number | null;
    pm25: number | null;
    grade: number | null;
    gradeLabel: string | null;
    measuredAt: string | null;
  } | null;
}

/** 위치 권한이 없거나 위치를 못 받을 때 쓰는 기준 위치: 서울시청 */
export const SEOUL_CITY_HALL = { latitude: 37.5665, longitude: 126.978 } as const;

interface GradeStyle {
  /** 콩이는 나가기 좋은 날, 나비는 확인이 필요한 날 */
  pose: CharacterPose;
  badgeClass: string;
  /** 캐릭터 말풍선 바탕 */
  bubbleClass: string;
}

export const WALK_GRADE_STYLES: Record<WalkGrade, GradeStyle> = {
  GOOD: { pose: 'kongi-sniff', badgeClass: 'bg-mint-50 text-mint-700 border-mint-200', bubbleClass: 'bg-mint-50' },
  NORMAL: { pose: 'kongi-curious', badgeClass: 'bg-amber-50 text-amber-700 border-amber-200', bubbleClass: 'bg-amber-50' },
  BAD: { pose: 'nabi-inspect', badgeClass: 'bg-orange-50 text-orange-700 border-orange-200', bubbleClass: 'bg-orange-50' },
  VERY_BAD: { pose: 'nabi-memo', badgeClass: 'bg-red-50 text-red-700 border-red-200', bubbleClass: 'bg-red-50' },
};

/** "나쁨" 이하면 실내 동반 장소 바로가기를 보여 준다 */
export const isIndoorRecommended = (grade: WalkGrade): boolean => grade === 'BAD' || grade === 'VERY_BAD';

/** 실내에서 함께 있을 수 있는 장소 유형 */
export const INDOOR_SHORTCUTS = [
  { category: 'CAFE', label: '음식점·카페' },
  { category: 'CULTURE', label: '문화시설' },
  { category: 'SHOPPING', label: '쇼핑' },
] as const;

/** 날씨 한 줄: "6℃ · 비 0.1mm · 바람 2m/s". 받지 못한 값은 빼고, 아무것도 없으면 빈 문자열 */
export const formatWeatherSummary = (weather: WalkIndex['weather']): string => {
  if (!weather) return '';
  const parts: string[] = [];
  if (weather.temperature != null) parts.push(`${Math.round(weather.temperature * 10) / 10}℃`);
  if (weather.precipitation && weather.precipitation !== '없음') {
    const amount = weather.rainfallMm != null && weather.rainfallMm > 0 ? ` ${weather.rainfallMm}mm` : '';
    parts.push(`${weather.precipitation}${amount}`);
  }
  if (weather.windSpeed != null) parts.push(`바람 ${weather.windSpeed}m/s`);
  return parts.join(' · ');
};

/** 미세먼지 한 줄: "미세먼지 좋음 (중구 측정소)" */
export const formatAirSummary = (air: WalkIndex['air']): string => {
  if (!air || !air.gradeLabel) return '';
  return `미세먼지 ${air.gradeLabel} (${air.stationName} 측정소)`;
};
