import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import WalkPage from './WalkPage.vue';
import apiClient from '@/api/apiClient';

vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() } }));
const get = vi.mocked(apiClient.get);

const hours = (scores: Record<number, number>, grade = 'GOOD') =>
  Object.entries(scores).map(([hour, score]) => ({
    hour: Number(hour), score, grade, temperature: 5, precipitationProbability: 10, precipitation: '없음', rainfallMm: 0, sky: '맑음',
  }));

const forecast = {
  data: {
    success: true,
    data: {
      airRegion: '서울',
      forecastBaseTime: '2026-12-09T17:00:00',
      partial: true,
      days: [
        { date: '2026-12-09', score: 70, grade: 'NORMAL', gradeLabel: '보통', message: '산책하기 괜찮아요.',
          reasons: ['비가 조금 와요. 우비를 챙겨요.'], minTemperature: 3, maxTemperature: 7.4, maxPrecipitationProbability: 60,
          precipitation: '비', air: { grade: 1, gradeLabel: '좋음' }, bestTime: { startHour: 14, endHour: 16, grade: 'GOOD' },
          prep: ['우비', '발 닦을 수건'], hours: hours({ 6: 40, 9: 55, 12: 68, 14: 85, 15: 82, 18: 62, 21: 45 }) },
        { date: '2026-12-10', score: 88, grade: 'GOOD', gradeLabel: '좋음', message: '산책하기 좋은 날이에요.',
          reasons: [], minTemperature: -2, maxTemperature: 7, maxPrecipitationProbability: 10, precipitation: null,
          air: { grade: 1, gradeLabel: '좋음' }, bestTime: { startHour: 13, endHour: 15, grade: 'GOOD' },
          prep: ['따뜻한 옷'], hours: hours({ 9: 70, 12: 90, 15: 88 }) },
        { date: '2026-12-11', score: 45, grade: 'BAD', gradeLabel: '나쁨', message: '짧게 다녀오는 게 좋아요.',
          reasons: ['비가 와요.'], minTemperature: 3, maxTemperature: 8, maxPrecipitationProbability: 70, precipitation: '비',
          air: null, bestTime: null, prep: ['우비'], hours: [] },
      ],
    },
  },
};

const RouterLinkStub = { props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>' };
const mountPage = () => mount(WalkPage, { global: { stubs: { RouterLink: RouterLinkStub } } });

describe('WalkPage (TSK-FE-041)', () => {
  beforeEach(() => get.mockReset());
  afterEach(() => {
    delete (navigator as any).geolocation;
    delete (navigator as any).permissions;
  });

  it('서울 기준으로 오늘 예보·좋은 시간·막대·준비물을 보여 주고, 날짜를 누르면 그날로 바뀐다', async () => {
    get.mockResolvedValue(forecast);
    const wrapper = mountPage();
    await flushPromises();

    expect(get).toHaveBeenCalledWith('/walk-forecast', { params: { lat: 37.5665, lng: 126.978 } });
    expect(wrapper.find('[data-testid="walk-area"]').text()).toBe('서울 기준 · 미세먼지 서울 권역');
    expect(wrapper.find('[data-testid="walk-grade"]').text()).toBe('보통 · 70점');
    expect(wrapper.find('[data-testid="walk-bubble"]').text()).toBe('오늘은 산책하기 괜찮아요. 오후 2~4시에 나가요!');
    expect(wrapper.find('[data-testid="walk-best"]').text()).toBe('좋은 시간 오후 2~4시');
    // 06·09·12·15·18·21시 막대, 15시만 좋은 시간
    const bars = wrapper.findAll('[data-testid="walk-bars"] [role="img"]');
    expect(bars.map((b) => b.attributes('aria-label'))).toEqual([
      '6시 40점', '9시 55점', '12시 68점', '15시 82점, 추천', '18시 62점', '21시 45점',
    ]);
    expect(wrapper.findAll('[data-testid="walk-prep"] li').map((li) => li.text())).toEqual(['우비', '발 닦을 수건']);
    expect(wrapper.text()).toContain('미세먼지 예보가 아직 없는 날은 날씨로만 계산했어요.');

    const tabs = wrapper.findAll('[data-testid="walk-day"]');
    expect(tabs).toHaveLength(3);
    for (const part of ['내일', '12/10 (목)', '좋음 88', '-2 / 7℃']) expect(tabs[1].text()).toContain(part);
    await tabs[2].trigger('click');
    expect(wrapper.find('[data-testid="walk-grade"]').text()).toBe('나쁨 · 45점');
    expect(wrapper.find('[data-testid="walk-bubble"]').text()).toBe('모레는 짧게 다녀오는 게 좋아요.');
    expect(wrapper.find('[data-testid="walk-best"]').exists()).toBe(false);
    expect(wrapper.text()).toContain('모레는 낮 시간 예보가 남아 있지 않아요.');
    const indoor = wrapper.findAll('[data-testid="walk-indoor"] a');
    expect(JSON.parse(indoor[0].attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'CAFE' } });
  });

  it('이미 허락했으면 내 위치로 받고, 예보를 못 받으면 다시 불러오기를 보여 준다', async () => {
    Object.defineProperty(navigator, 'geolocation', {
      value: { getCurrentPosition: vi.fn((ok: PositionCallback) => ok({ coords: { latitude: 35.1, longitude: 129.0 } } as GeolocationPosition)) },
      configurable: true,
    });
    Object.defineProperty(navigator, 'permissions', {
      value: { query: vi.fn().mockResolvedValue({ state: 'granted' }) }, configurable: true,
    });
    get.mockResolvedValue(forecast);
    const mine = mountPage();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/walk-forecast', { params: { lat: 35.1, lng: 129.0 } });
    expect(mine.find('[data-testid="walk-area"]').text()).toContain('내 위치 기준');

    get.mockReset();
    get.mockRejectedValue({ response: { status: 503 } });
    const failed = mountPage();
    await flushPromises();
    expect(failed.find('[data-testid="walk-error"]').exists()).toBe(true);

    get.mockResolvedValue(forecast);
    await failed.find('[data-testid="walk-error"] button').trigger('click');
    await flushPromises();
    expect(failed.find('[data-testid="walk-grade"]').exists()).toBe(true);
  });
});
