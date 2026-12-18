import { describe, it, expect } from 'vitest';
import { lastCheckedLine, relativeCheckedText } from './freshness';

const NOW = new Date('2026-12-18T12:00:00+09:00');

describe('freshness (TSK-FE-047)', () => {
  it('마지막 확인일을 오늘·N일·N개월·N년 전으로 바꾼다', () => {
    expect(relativeCheckedText('2026-12-18T08:00:00+09:00', NOW)).toBe('오늘');
    expect(relativeCheckedText('2026-12-15T12:00:00+09:00', NOW)).toBe('3일 전');
    expect(relativeCheckedText('2026-09-10T12:00:00+09:00', NOW)).toBe('3개월 전');
    expect(relativeCheckedText('2024-11-01T12:00:00+09:00', NOW)).toBe('2년 전');
    expect(relativeCheckedText(null, NOW)).toBeNull();
    expect(relativeCheckedText('잘못된 값', NOW)).toBeNull();
  });

  it('확인 주체를 붙이고, 날짜가 없으면 정보 없음으로 쓴다', () => {
    expect(lastCheckedLine({ lastCheckedAt: '2026-12-15T12:00:00+09:00', lastCheckedBy: 'VISITOR' }, NOW)).toBe(
      '마지막 확인 3일 전 · 방문자 확인'
    );
    expect(lastCheckedLine({ lastCheckedAt: '2025-06-01T12:00:00+09:00', lastCheckedBy: 'OFFICIAL' }, NOW)).toBe(
      '마지막 확인 1년 전 · 공식 정보'
    );
    expect(lastCheckedLine({ lastCheckedAt: null, lastCheckedBy: null }, NOW)).toBe('마지막 확인일 정보 없음');
  });
});
