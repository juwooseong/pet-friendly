import { describe, it, expect } from 'vitest';
import { formatWeatherSummary, formatAirSummary, isIndoorRecommended } from './walkIndex';

describe('walkIndex (TSK-FE-040)', () => {
  it('날씨 한 줄은 받은 값만 이어 붙이고 강수가 없으면 뺀다', () => {
    const base = { rainfallMm: 0, humidity: 50, observedAt: null };
    expect(formatWeatherSummary({ ...base, temperature: 6.04, precipitation: '비', rainfallMm: 0.1, windSpeed: 2 }))
      .toBe('6℃ · 비 0.1mm · 바람 2m/s');
    expect(formatWeatherSummary({ ...base, temperature: -3.5, precipitation: '없음', windSpeed: null })).toBe('-3.5℃');
    expect(formatWeatherSummary({ ...base, temperature: null, precipitation: '빗방울', windSpeed: null })).toBe('빗방울');
    expect(formatWeatherSummary(null)).toBe('');
  });

  it('미세먼지 한 줄은 등급이 있을 때만 측정소와 함께 보인다', () => {
    const air = { stationName: '중구', distanceKm: 1, pm10: 20, pm25: 10, grade: 1, gradeLabel: '좋음', measuredAt: null };
    expect(formatAirSummary(air)).toBe('미세먼지 좋음 (중구 측정소)');
    expect(formatAirSummary({ ...air, gradeLabel: null })).toBe('');
    expect(formatAirSummary(null)).toBe('');
  });

  it('나쁨 이하만 실내 장소를 권한다', () => {
    expect(isIndoorRecommended('GOOD')).toBe(false);
    expect(isIndoorRecommended('NORMAL')).toBe(false);
    expect(isIndoorRecommended('BAD')).toBe(true);
    expect(isIndoorRecommended('VERY_BAD')).toBe(true);
  });
});
