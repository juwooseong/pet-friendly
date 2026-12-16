import { describe, it, expect } from 'vitest';
import { reviewVisitChips, visitDetailParts, visitSizeText } from './visit';
import type { PlaceVisitSummary } from '@/types/place';

const summary = (overrides: Partial<PlaceVisitSummary> = {}): PlaceVisitSummary => ({
  count: 4,
  sizeCounts: { SMALL: 3, MEDIUM: 1, LARGE: 0 },
  indoorYes: 2,
  indoorNo: 0,
  maxWeightKg: 14,
  ...overrides,
});

describe('visit 문구 (TSK-FE-042)', () => {
  it('기록이 있는 크기만 순서대로, 마지막 숫자에 맞는 조사로', () => {
    expect(visitSizeText(summary())).toBe('소형 3·중형 1이 다녀갔어요');
    expect(visitSizeText(summary({ sizeCounts: { SMALL: 0, MEDIUM: 0, LARGE: 2 } }))).toBe('대형 2가 다녀갔어요');
    expect(visitSizeText(summary({ sizeCounts: { SMALL: 0, MEDIUM: 0, LARGE: 0 } }))).toBe('');
  });

  it('실내·체중은 값이 있는 것만', () => {
    expect(visitDetailParts(summary())).toEqual(['실내 함께 2', '가장 무거운 친구 14kg']);
    expect(visitDetailParts(summary({ indoorYes: 0, indoorNo: 1, maxWeightKg: null }))).toEqual(['실내 못 들어감 1']);
  });

  it('리뷰 칩: 크기, 실내를 모르면 실내 칩은 없음', () => {
    expect(reviewVisitChips({ petSize: 'MEDIUM', petWeightKg: 12, indoor: 'YES' })).toEqual(['중형견과 다녀왔어요', '실내 함께']);
    expect(reviewVisitChips({ petSize: 'SMALL', petWeightKg: 4, indoor: 'UNKNOWN' })).toEqual(['소형견과 다녀왔어요']);
    expect(reviewVisitChips(null)).toEqual([]);
  });
});
