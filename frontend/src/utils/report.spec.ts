import { describe, it, expect } from 'vitest';
import { appliedChangeLines, compareRows, emptyFormValues, policyFromForm, proposalLines, sameSizes } from './report';
import type { AdminReport } from '@/types/report';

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

const adminReport = (overrides: Partial<AdminReport> = {}): AdminReport => ({
  id: 'r1',
  type: 'POLICY',
  proposed: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: false },
  description: null,
  status: 'PENDING',
  rejectReason: null,
  appliedChanges: null,
  createdAt: '2026-12-16T10:00:00+09:00',
  processedAt: null,
  reporterId: 'u1',
  reporterNickname: '제보자',
  place: {
    id: 'p1', name: '멍멍 카페', category: 'CAFE', categoryName: '카페', address: '서울',
    allowedSizes: ['SMALL'], maxWeightKg: null, indoorAllowed: false, outdoorAllowed: null, leashFreeZone: null,
    petPolicySource: 'TOURAPI', phone: '02-123-4567', operatingHours: null, hidden: false, adminHidden: false,
  },
  ...overrides,
});

describe('관리자 비교 (TSK-FE-044)', () => {
  it('제보한 칸만 지금 값과 나란히, 달라진 칸 표시', () => {
    expect(compareRows(adminReport())).toEqual([
      { field: 'allowedSizes', label: '허용 크기', current: '소형', proposed: '소형·중형', changed: true },
      { field: 'indoorAllowed', label: '실내 동반', current: '불가', proposed: '불가', changed: false },
    ]);
    expect(compareRows(adminReport({ type: 'CLOSED', proposed: {} }))).toEqual([
      { field: 'hiddenAt', label: '검색 노출', current: '노출 중', proposed: '숨김', changed: true },
    ]);
  });

  it('승인 결과를 "이전 → 새 값"으로', () => {
    expect(
      appliedChangeLines({
        petPolicySource: { before: 'TOURAPI', after: 'ADMIN' },
        allowedSizes: { before: null, after: ['SMALL'] },
      })
    ).toEqual(['허용 크기: 정보 없음 → 소형', '동반 조건 출처: 한국관광공사 → 관리자 확인']);
  });

  it('비교 기준 없이(관리자) 넣은 칸을 모두 보낸다', () => {
    expect(policyFromForm({ ...emptyFormValues(), sizes: ['LARGE', 'SMALL'], maxWeight: '20', outdoor: true })).toEqual({
      allowedSizes: ['SMALL', 'LARGE'],
      maxWeightKg: 20,
      outdoorAllowed: true,
    });
  });
});
