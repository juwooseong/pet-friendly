import type { PlaceSummary, SizeCategory } from '@/types/place';

/**
 * 맞춤 추천 (TSK-APP-010, 웹 utils/recommend.ts와 같은 규칙, API `GET /recommendations` TSK-BE-050).
 * 서버는 이유·묶음을 코드로만 주고, 문구는 여기서 만든다.
 */

export type RecommendMode = 'PET' | 'NO_PET' | 'GUEST';
export type RecommendReason = 'SIZE_OK' | 'SIZE_UNKNOWN' | 'NEAR' | 'RAINY_INDOOR' | 'GOOD_WALK' | 'FRESH' | 'VISITED' | 'LIKE_TYPE';
export type RecommendGroup = 'RAINY_INDOOR' | 'GOOD_WALK' | 'NEAR' | 'RECENT' | 'SIZE_CHECK' | 'MORE';

export interface RecommendItem {
  place: PlaceSummary;
  score: number;
  reasons: RecommendReason[];
  group: RecommendGroup;
}

export interface Recommendation {
  mode: RecommendMode;
  pet: { name: string; sizeCategory: SizeCategory; weightKg: number | null } | null;
  weather: { grade: string; gradeLabel: string } | null;
  radiusKm: number;
  expanded: boolean;
  places: RecommendItem[];
}

/** 홈에 옆으로 넘겨 보이는 수 */
export const HOME_COUNT = 5;

const SIZE_WORD: Record<SizeCategory, string> = { SMALL: '소형견', MEDIUM: '중형견', LARGE: '대형견' };
const BAD_WEATHER = ['BAD', 'VERY_BAD'];

/** 이유 태그 색: 공식 정보(민트)·날씨(앰버)·정보 없음/거리(회색)·방문자(점선) */
export type ReasonTone = 'mint' | 'amber' | 'stone' | 'visitor';
export interface ReasonChip {
  code: RecommendReason;
  label: string;
  tone: ReasonTone;
}

/** 1km 안은 m(10 단위), 10km 안은 소수 한 자리 (웹과 같음) */
export function recommendDistance(km: number | null | undefined): string | null {
  if (km == null) return null;
  if (km < 1) return `${Math.max(10, Math.round((km * 1000) / 10) * 10)}m`;
  return `${km < 10 ? km.toFixed(1) : Math.round(km)}km`;
}

export function reasonChip(code: RecommendReason, item: RecommendItem, rec: Pick<Recommendation, 'pet'>): ReasonChip | null {
  const place = item.place;
  switch (code) {
    case 'SIZE_OK': {
      const size = rec.pet ? SIZE_WORD[rec.pet.sizeCategory] : null;
      const label = place.maxWeightLimitKg != null ? `${place.maxWeightLimitKg}kg까지` : size ? `${size} OK` : '크기 OK';
      return { code, label, tone: 'mint' };
    }
    case 'SIZE_UNKNOWN':
      return { code, label: '크기 조건 확인 필요', tone: 'stone' };
    case 'NEAR': {
      const distance = recommendDistance(place.distanceKm);
      return distance ? { code, label: distance, tone: 'stone' } : null;
    }
    case 'RAINY_INDOOR':
      return { code, label: '비 오는 날 실내', tone: 'amber' };
    case 'GOOD_WALK':
      return { code, label: '산책하기 좋은 날', tone: 'mint' };
    case 'FRESH':
      return { code, label: '최근 확인', tone: 'mint' };
    case 'VISITED':
      return { code, label: '다녀온 기록', tone: 'visitor' };
    case 'LIKE_TYPE':
      return { code, label: `자주 찾는 ${place.categoryName || '곳'}`, tone: 'amber' };
    default:
      return null;
  }
}

/** 카드에 보일 이유 태그 (서버가 준 순서대로 최대 max개) */
export function reasonChips(item: RecommendItem, rec: Pick<Recommendation, 'pet'>, max = 3): ReasonChip[] {
  return item.reasons
    .map((code) => reasonChip(code, item, rec))
    .filter((chip): chip is ReasonChip => chip !== null)
    .slice(0, max);
}

/** 섹션 제목: 대표 반려동물이 있으면 "콩이에게 맞는 곳" */
export function recommendTitle(rec: Pick<Recommendation, 'mode' | 'pet'>): string {
  return rec.mode === 'PET' && rec.pet ? `${rec.pet.name}에게 맞는 곳` : '오늘 가기 좋은 곳';
}

/** 조건 요약: "소형견 · 6.2kg · 내 위치 10km 안 · 산책 예보 나쁨, 실내 먼저" */
export function recommendSummary(rec: Recommendation, seoulFallback = false): string {
  const parts: string[] = [];
  if (rec.mode === 'PET' && rec.pet) {
    parts.push(SIZE_WORD[rec.pet.sizeCategory]);
    if (rec.pet.weightKg != null) parts.push(`${rec.pet.weightKg}kg`);
  }
  parts.push(`${seoulFallback ? '서울시청' : '내 위치'} ${rec.radiusKm}km 안`);
  if (rec.weather && BAD_WEATHER.includes(rec.weather.grade)) parts.push(`산책 예보 ${rec.weather.gradeLabel}, 실내 먼저`);
  else if (rec.weather?.grade === 'GOOD') parts.push('산책하기 좋은 날');
  return parts.join(' · ');
}

/** 전체 보기 묶음 (순서 고정, 빈 묶음은 숨김) */
export const GROUPS: readonly { group: RecommendGroup; title: string; description: string; dot: 'amber' | 'mint' | 'stone' }[] = [
  { group: 'RAINY_INDOOR', title: '비 오는 날, 실내에서', description: '산책 예보가 나빠서 실내 동반이 확인된 곳', dot: 'amber' },
  { group: 'GOOD_WALK', title: '산책하기 좋은 날', description: '날씨가 좋아 공원을 골랐어요', dot: 'mint' },
  { group: 'NEAR', title: '가까운 곳', description: '1km 안, 걸어서 15분', dot: 'mint' },
  { group: 'RECENT', title: '최근에 확인된 곳', description: '한 달 안에 방문자가 확인했어요', dot: 'stone' },
  { group: 'SIZE_CHECK', title: '크기 조건 확인이 필요한 곳', description: '공식 정보에 크기가 없어요. 가기 전에 전화로 확인해요', dot: 'stone' },
  { group: 'MORE', title: '그 밖에 맞는 곳', description: '거리·최신성·평점으로 골랐어요', dot: 'stone' },
];

export function groupItems(items: RecommendItem[]) {
  return GROUPS.map((g) => ({ ...g, items: items.filter((item) => item.group === g.group) })).filter((g) => g.items.length > 0);
}

/** 전체 보기로 넘기는 좌표를 읽는다. 없거나 국내 범위 밖이면 null (→ 서울시청) */
export function readCoords(lat: unknown, lng: unknown): { latitude: number; longitude: number } | null {
  const a = Number(lat);
  const b = Number(lng);
  if (lat === undefined || lng === undefined || lat === '' || lng === '') return null;
  return Number.isFinite(a) && Number.isFinite(b) && a >= 33 && a <= 39 && b >= 124 && b <= 132 ? { latitude: a, longitude: b } : null;
}
