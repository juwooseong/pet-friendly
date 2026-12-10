import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import WalkIndexCard from './WalkIndexCard.vue';
import apiClient from '@/api/apiClient';

vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() } }));
const get = vi.mocked(apiClient.get);

const dayOf = (date: string, overrides: Record<string, unknown> = {}) => ({
  date, score: 70, grade: 'NORMAL', gradeLabel: '보통', message: '산책하기 괜찮아요.',
  reasons: ['비가 조금 와요.'], minTemperature: 3, maxTemperature: 7, maxPrecipitationProbability: 60,
  precipitation: '비', air: { grade: 1, gradeLabel: '좋음' }, bestTime: { startHour: 14, endHour: 16, grade: 'GOOD' },
  prep: ['우비', '발 닦을 수건'], hours: [], ...overrides,
});

const forecast = (first: Record<string, unknown> = {}) => ({
  data: {
    success: true,
    data: {
      days: [
        dayOf('2026-12-09', first),
        dayOf('2026-12-10', { grade: 'GOOD', gradeLabel: '좋음', score: 88, precipitation: null, maxPrecipitationProbability: 0, prep: ['얇은 패딩'] }),
        dayOf('2026-12-11', { grade: 'BAD', gradeLabel: '나쁨', score: 50, air: null }),
      ],
      airRegion: '서울', forecastBaseTime: null, partial: false,
    },
  },
});

const RouterLinkStub = { props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>' };
const mountCard = () => mount(WalkIndexCard, { global: { stubs: { RouterLink: RouterLinkStub } } });

function mockGeolocation(permission: 'granted' | 'prompt', position: { latitude: number; longitude: number } | null) {
  const getCurrentPosition = vi.fn((ok: PositionCallback, fail: PositionErrorCallback) =>
    position ? ok({ coords: position } as GeolocationPosition) : fail({} as GeolocationPositionError));
  Object.defineProperty(navigator, 'geolocation', { value: { getCurrentPosition }, configurable: true });
  Object.defineProperty(navigator, 'permissions', {
    value: { query: vi.fn().mockResolvedValue({ state: permission }) }, configurable: true,
  });
  return getCurrentPosition;
}

const text = (wrapper: ReturnType<typeof mountCard>, id: string) => wrapper.find(`[data-testid="${id}"]`).text().replace(/\s+/g, ' ');

describe('WalkIndexCard 홈 산책 예보', () => {
  beforeEach(() => {
    get.mockReset();
  });
  afterEach(() => {
    delete (navigator as any).geolocation;
    delete (navigator as any).permissions;
  });

  it('위치 권한을 묻지 않은 상태면 창을 띄우지 않고 서울 기준 오늘 예보를 보여 준다', async () => {
    const getCurrentPosition = mockGeolocation('prompt', { latitude: 35.1, longitude: 129.0 });
    get.mockResolvedValue(forecast());
    const wrapper = mountCard();
    await flushPromises();

    expect(getCurrentPosition).not.toHaveBeenCalled();
    expect(get).toHaveBeenCalledWith('/walk-forecast', { params: { lat: 37.5665, lng: 126.978 } });
    expect(text(wrapper, 'walk-index-grade')).toBe('보통 · 70점');
    expect(text(wrapper, 'walk-index-date')).toBe('오늘 · 12월 9일 (수)');
    expect(text(wrapper, 'walk-index-area')).toBe('서울 기준');
    expect(text(wrapper, 'walk-index-message')).toBe('오늘은 산책하기 괜찮아요. 오후 2~4시에 나가요!');
    expect(text(wrapper, 'walk-index-facts')).toBe('기온3 / 7℃비 소식60%미세먼지좋음');
    expect(text(wrapper, 'walk-index-best')).toBe('좋은 시간 오후 2~4시');
    expect(wrapper.findAll('[data-testid="walk-index-prep"] li').map((li) => li.text())).toEqual(['우비', '발 닦을 수건']);
    expect(wrapper.find('[data-testid="walk-index-indoor"]').exists()).toBe(false);
    expect(JSON.parse(wrapper.find('[data-testid="walk-index-forecast-link"]').attributes('data-to')!)).toBe('/walk');
    expect(JSON.parse(wrapper.find('[data-testid="walk-index-forecast-link-mobile"]').attributes('data-to')!)).toBe('/walk');
  });

  it('날짜 칸을 누르면 그날 예보로 바뀌고, 나쁨 이하면 실내 바로가기를 보여 준다', async () => {
    get.mockResolvedValue(forecast());
    const wrapper = mountCard();
    await flushPromises();

    const tabs = wrapper.findAll('[data-testid="walk-index-day"]');
    expect(tabs.map((t) => t.text().replace(/\s+/g, ''))).toEqual(['오늘보통', '내일좋음', '모레나쁨']);

    await tabs[1].trigger('click');
    expect(tabs[1].attributes('aria-selected')).toBe('true');
    expect(text(wrapper, 'walk-index-grade')).toBe('좋음 · 88점');
    expect(text(wrapper, 'walk-index-facts')).toContain('소식없음');
    expect(text(wrapper, 'walk-index-message')).toBe('내일은 산책하기 괜찮아요. 오후 2~4시에 나가요!');

    await tabs[2].trigger('click');
    expect(text(wrapper, 'walk-index-facts')).toContain('미세먼지정보 없음');
    const links = wrapper.findAll('[data-testid="walk-index-indoor"] a');
    expect(links.map((a) => a.text())).toEqual(['음식점·카페', '문화시설', '쇼핑']);
    expect(JSON.parse(links[0].attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'CAFE' } });
  });

  it('캐릭터를 누르면 그날의 이유를 말한다', async () => {
    get.mockResolvedValue(forecast());
    const wrapper = mountCard();
    await flushPromises();

    await wrapper.find('[data-testid="walk-index-character"]').trigger('click');
    expect(text(wrapper, 'walk-index-message')).toBe('비가 조금 와요.');
    await wrapper.find('[data-testid="walk-index-character"]').trigger('click');
    expect(text(wrapper, 'walk-index-message')).toContain('오늘은 산책하기 괜찮아요.');
  });

  it('"내 위치로"를 누르면 내 위치 기준으로 바뀌고, 위치를 못 받으면 서울 그대로 안내한다', async () => {
    const getCurrentPosition = mockGeolocation('prompt', { latitude: 35.1, longitude: 129.0 });
    get.mockResolvedValue(forecast());
    const wrapper = mountCard();
    await flushPromises();

    await wrapper.find('[data-testid="walk-index-locate"]').trigger('click');
    await flushPromises();
    expect(getCurrentPosition).toHaveBeenCalledTimes(1);
    expect(get).toHaveBeenLastCalledWith('/walk-forecast', { params: { lat: 35.1, lng: 129.0 } });
    expect(text(wrapper, 'walk-index-area')).toBe('내 위치 기준');
    expect(wrapper.find('[data-testid="walk-index-locate"]').exists()).toBe(false);

    mockGeolocation('prompt', null);
    const denied = mountCard();
    await flushPromises();
    await denied.find('[data-testid="walk-index-locate"]').trigger('click');
    await flushPromises();
    expect(text(denied, 'walk-index-area')).toBe('서울 기준');
    expect(denied.text()).toContain('위치를 확인하지 못해 서울 기준으로 보여 드려요.');
  });

  it('이미 허락했으면 바로 내 위치로 받고, 실패(국외 400 등)하면 서울로 다시 받는다', async () => {
    mockGeolocation('granted', { latitude: 48.8, longitude: 2.3 });
    get.mockRejectedValueOnce({ response: { status: 400 } }).mockResolvedValueOnce(forecast());
    const wrapper = mountCard();
    await flushPromises();

    expect(get).toHaveBeenNthCalledWith(1, '/walk-forecast', { params: { lat: 48.8, lng: 2.3 } });
    expect(get).toHaveBeenNthCalledWith(2, '/walk-forecast', { params: { lat: 37.5665, lng: 126.978 } });
    expect(text(wrapper, 'walk-index-area')).toBe('서울 기준');
  });

  it('예보를 받지 못하면(503) 카드를 숨긴다', async () => {
    get.mockRejectedValue({ response: { status: 503 } });
    const wrapper = mountCard();
    expect(wrapper.find('[data-testid="walk-index-loading"]').exists()).toBe(true);
    await flushPromises();
    expect(wrapper.find('[data-testid="walk-index-card"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="walk-index-loading"]').exists()).toBe(false);
  });
});
