import { areaLabel, bubbleLines, formatHourRange, formatRainChance, formatShortDate, pickBarHours, weatherIcon } from '@/walk/forecast';
import { walkDay } from '../test-utils/walk';

describe('산책 예보 문구', () => {
  test('시간·날짜·강수확률', () => {
    expect(formatHourRange(13, 15)).toBe('오후 1~3시');
    expect(formatHourRange(11, 12)).toBe('오전 11시~낮 12시');
    expect(formatShortDate('2026-12-17')).toBe('12/17 (목)');
    expect(formatRainChance({ maxPrecipitationProbability: 0 })).toBe('없음');
    expect(formatRainChance({ maxPrecipitationProbability: null })).toBe('');
  });

  test('말풍선은 등급 안내 + 좋은 시간, 그다음 이유', () => {
    expect(bubbleLines(walkDay(), 1)).toEqual(['내일은 산책하기 좋은 날이에요. 오후 1~3시에 나가요!', '쌀쌀해요. 체온을 잘 지켜 줘요.']);
    expect(bubbleLines(walkDay({ bestTime: null, reasons: [] }), 0)).toEqual(['오늘은 산책하기 좋은 날이에요.']);
  });

  test('막대 시간·날씨 그림·기준 위치', () => {
    expect(pickBarHours(walkDay().hours).map((h) => h.hour)).toEqual([9, 12, 15]);
    expect(weatherIcon(walkDay()).name).toBe('sunny-outline');
    expect(weatherIcon(walkDay({ precipitation: '비/눈' })).name).toBe('snow-outline');
    expect(areaLabel(false, '서울')).toBe('서울 기준 · 미세먼지 서울 권역');
    expect(areaLabel(true, null)).toBe('내 위치 기준');
  });
});
