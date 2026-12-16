import { describe, it, expect } from 'vitest';
import { proposalLines, sameSizes } from './report';

describe('제보 문구 (TSK-FE-043)', () => {
  it('제보한 값을 크기 순서·한국어로 한 줄씩', () => {
    expect(
      proposalLines({ allowedSizes: ['LARGE', 'SMALL'], maxWeightKg: 15, indoorAllowed: true, leashFreeZone: false })
    ).toEqual(['허용 크기: 소형·대형', '최대 체중: 15kg', '실내: 가능', '목줄 프리존: 없음']);
    expect(proposalLines({ phone: '02-123-4567' })).toEqual(['전화: 02-123-4567']);
    expect(proposalLines({})).toEqual([]);
  });

  it('크기 목록 비교는 순서와 관계없이', () => {
    expect(sameSizes(['MEDIUM', 'SMALL'], ['SMALL', 'MEDIUM'])).toBe(true);
    expect(sameSizes(null, [])).toBe(true);
    expect(sameSizes(['SMALL'], ['SMALL', 'LARGE'])).toBe(false);
  });
});
