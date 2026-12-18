import { render, screen } from '@testing-library/react-native';
import { PlaceCard } from '@/components/PlaceCard';
import { lastCheckedLine, relativeCheckedText } from '@/places/freshness';
import { place } from '../test-utils/places';

jest.mock('expo-router', () => ({ router: { push: jest.fn() } }));

const NOW = new Date('2026-12-18T12:00:00+09:00');

describe('정보 최신성 문구 (TSK-APP-009)', () => {
  test('마지막 확인일을 오늘·N일·N개월·N년 전으로 바꾼다', () => {
    expect(relativeCheckedText('2026-12-18T08:00:00+09:00', NOW)).toBe('오늘');
    expect(relativeCheckedText('2026-12-15T12:00:00+09:00', NOW)).toBe('3일 전');
    expect(relativeCheckedText('2026-09-10T12:00:00+09:00', NOW)).toBe('3개월 전');
    expect(relativeCheckedText('2024-11-01T12:00:00+09:00', NOW)).toBe('2년 전');
    expect(relativeCheckedText(null, NOW)).toBeNull();
  });

  test('확인 주체를 붙이고, 날짜가 없으면 정보 없음', () => {
    expect(lastCheckedLine({ lastCheckedAt: '2026-12-15T12:00:00+09:00', lastCheckedBy: 'VISITOR' }, NOW)).toBe(
      '마지막 확인 3일 전 · 방문자 확인'
    );
    expect(lastCheckedLine({ lastCheckedAt: null, lastCheckedBy: null }, NOW)).toBe('마지막 확인일 정보 없음');
  });

  test('목록 카드는 오래된 정보에만 배지를 붙인다', async () => {
    await render(
      <>
        <PlaceCard place={place({ id: 'old', name: '오래된 곳', stale: true })} />
        <PlaceCard place={place({ id: 'fresh', name: '새 곳', stale: false })} />
      </>
    );
    expect(screen.getAllByText('오래된 정보')).toHaveLength(1);
  });
});
