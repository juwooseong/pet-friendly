import { describe, it, expect } from 'vitest';
import { formatDistance, groupItems, reasonChips, recommendSummary, recommendTitle, type Recommendation, type RecommendItem } from './recommend';

const item = (over: Partial<RecommendItem> = {}, place: Record<string, unknown> = {}): RecommendItem => ({
  place: { id: 'p1', name: '카페', category: 'CAFE', categoryName: '음식점·카페', distanceKm: 0.43, maxWeightLimitKg: null, ...place } as any,
  score: 80, reasons: [], group: 'MORE', ...over,
});
const rec = (over: Partial<Recommendation> = {}): Recommendation => ({
  mode: 'PET', pet: { name: '콩이', sizeCategory: 'SMALL', weightKg: 6.2 }, weather: { grade: 'BAD', gradeLabel: '나쁨' },
  radiusKm: 10, expanded: false, places: [], ...over,
});

describe('recommend utils (TSK-FE-048)', () => {
  it('거리는 1km 안은 m(10 단위), 10km 안은 소수 한 자리', () => {
    expect(formatDistance(0.432)).toBe('430m');
    expect(formatDistance(0.001)).toBe('10m');
    expect(formatDistance(6.27)).toBe('6.3km');
    expect(formatDistance(12.6)).toBe('13km');
    expect(formatDistance(null)).toBeNull();
  });

  it('이유 코드를 문구·색으로 바꾸고 최대 3개만 보인다', () => {
    const chips = reasonChips(item({ reasons: ['SIZE_OK', 'NEAR', 'RAINY_INDOOR', 'FRESH'] }), rec());
    expect(chips.map((c) => [c.label, c.tone])).toEqual([['소형견 OK', 'mint'], ['430m', 'stone'], ['비 오는 날 실내', 'amber']]);
    expect(reasonChips(item({ reasons: ['SIZE_OK', 'VISITED', 'LIKE_TYPE'] }, { maxWeightLimitKg: 10 }), rec()).map((c) => c.label))
      .toEqual(['10kg까지', '다녀온 기록', '자주 찾는 음식점·카페']);
  });

  it('제목·요약은 모드와 날씨를 따른다', () => {
    expect(recommendTitle(rec())).toBe('콩이에게 맞는 곳');
    expect(recommendTitle(rec({ mode: 'GUEST', pet: null }))).toBe('오늘 가기 좋은 곳');
    expect(recommendSummary(rec())).toBe('소형견 · 6.2kg · 내 위치 10km 안 · 산책 예보 나쁨, 실내 먼저');
    expect(recommendSummary(rec({ mode: 'NO_PET', pet: null, weather: { grade: 'GOOD', gradeLabel: '좋음' }, radiusKm: 30 }), true))
      .toBe('서울시청 30km 안 · 산책하기 좋은 날');
  });

  it('묶음은 정해진 순서이고 빈 묶음은 숨긴다', () => {
    const groups = groupItems([item({ group: 'MORE' }), item({ group: 'RAINY_INDOOR' }), item({ group: 'MORE' })]);
    expect(groups.map((g) => [g.group, g.items.length])).toEqual([['RAINY_INDOOR', 1], ['MORE', 2]]);
  });
});
