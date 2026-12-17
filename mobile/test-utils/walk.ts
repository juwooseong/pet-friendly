import type { WalkForecast, WalkForecastDay } from '@/walk/forecast';

/** 산책 예보 테스트용 하루 */
export function walkDay(overrides: Partial<WalkForecastDay> = {}): WalkForecastDay {
  return {
    date: '2026-12-17',
    score: 82,
    grade: 'GOOD',
    gradeLabel: '좋음',
    message: '산책하기 좋은 날이에요.',
    reasons: ['쌀쌀해요. 체온을 잘 지켜 줘요.'],
    minTemperature: -2.4,
    maxTemperature: 6.6,
    maxPrecipitationProbability: 20,
    precipitation: null,
    air: { grade: 1, gradeLabel: '좋음' },
    bestTime: { startHour: 13, endHour: 15, grade: 'GOOD' },
    prep: ['얇은 옷'],
    hours: [
      { hour: 9, score: 60, grade: 'NORMAL', temperature: 0, precipitationProbability: 10, precipitation: '없음', rainfallMm: 0, sky: '맑음' },
      { hour: 12, score: 85, grade: 'GOOD', temperature: 5, precipitationProbability: 10, precipitation: '없음', rainfallMm: 0, sky: '맑음' },
      { hour: 15, score: 88, grade: 'GOOD', temperature: 6, precipitationProbability: 20, precipitation: '없음', rainfallMm: 0, sky: '구름많음' },
    ],
    ...overrides,
  };
}

export function walkForecast(days: WalkForecastDay[] = [walkDay()]): WalkForecast {
  return { days, airRegion: '서울', forecastBaseTime: '2026-12-17T05:00:00', partial: false };
}
