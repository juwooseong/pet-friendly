import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import WalkIndexCard from './WalkIndexCard.vue';
import apiClient from '@/api/apiClient';

vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() } }));
const get = vi.mocked(apiClient.get);

const walk = (overrides: Record<string, unknown> = {}) => ({
  data: {
    success: true,
    data: {
      score: 70, grade: 'NORMAL', gradeLabel: '보통', message: '짧게 다녀오면 괜찮아요.',
      reasons: ['비가 조금 와요. 우비를 챙겨요.'], partial: false,
      weather: { temperature: 6, rainfallMm: 0.1, precipitation: '비', windSpeed: 2, humidity: 80, observedAt: null },
      air: { stationName: '중구', distanceKm: 1, pm10: 20, pm25: 10, grade: 1, gradeLabel: '좋음', measuredAt: null },
      ...overrides,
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

describe('WalkIndexCard (TSK-FE-040)', () => {
  beforeEach(() => {
    get.mockReset();
  });
  afterEach(() => {
    delete (navigator as any).geolocation;
    delete (navigator as any).permissions;
  });

  it('위치 권한을 묻지 않은 상태면 창을 띄우지 않고 서울 기준으로 보여 준다', async () => {
    const getCurrentPosition = mockGeolocation('prompt', { latitude: 35.1, longitude: 129.0 });
    get.mockResolvedValue(walk());
    const wrapper = mountCard();
    await flushPromises();

    expect(getCurrentPosition).not.toHaveBeenCalled();
    expect(get).toHaveBeenCalledWith('/walk-index', { params: { lat: 37.5665, lng: 126.978 } });
    expect(wrapper.find('[data-testid="walk-index-grade"]').text()).toBe('보통 · 70점');
    expect(wrapper.find('[data-testid="walk-index-area"]').text()).toBe('서울 기준');
    expect(wrapper.text()).toContain('6℃ · 비 0.1mm · 바람 2m/s · 미세먼지 좋음 (중구 측정소)');
    expect(wrapper.find('[data-testid="walk-index-indoor"]').exists()).toBe(false);
  });

  it('"내 위치로 보기"를 누르면 내 위치 기준으로 바뀌고, 위치를 못 받으면 서울 그대로 안내한다', async () => {
    const getCurrentPosition = mockGeolocation('prompt', { latitude: 35.1, longitude: 129.0 });
    get.mockResolvedValue(walk());
    const wrapper = mountCard();
    await flushPromises();

    await wrapper.find('[data-testid="walk-index-locate"]').trigger('click');
    await flushPromises();
    expect(getCurrentPosition).toHaveBeenCalledTimes(1);
    expect(get).toHaveBeenLastCalledWith('/walk-index', { params: { lat: 35.1, lng: 129.0 } });
    expect(wrapper.find('[data-testid="walk-index-area"]').text()).toBe('내 위치 기준');
    expect(wrapper.find('[data-testid="walk-index-locate"]').exists()).toBe(false);

    mockGeolocation('prompt', null);
    const denied = mountCard();
    await flushPromises();
    await denied.find('[data-testid="walk-index-locate"]').trigger('click');
    await flushPromises();
    expect(denied.find('[data-testid="walk-index-area"]').text()).toBe('서울 기준');
    expect(denied.text()).toContain('위치를 확인하지 못해 서울 기준으로 보여 드려요.');
  });

  it('이미 허락했으면 바로 내 위치로 받고, 내 위치가 실패(국외 400 등)하면 서울로 다시 받는다', async () => {
    mockGeolocation('granted', { latitude: 48.8, longitude: 2.3 });
    get.mockRejectedValueOnce({ response: { status: 400 } }).mockResolvedValueOnce(walk());
    const wrapper = mountCard();
    await flushPromises();

    expect(get).toHaveBeenNthCalledWith(1, '/walk-index', { params: { lat: 48.8, lng: 2.3 } });
    expect(get).toHaveBeenNthCalledWith(2, '/walk-index', { params: { lat: 37.5665, lng: 126.978 } });
    expect(wrapper.find('[data-testid="walk-index-area"]').text()).toBe('서울 기준');
  });

  it('나쁨 이하면 실내 동반 장소 바로가기를, 한쪽만 받았으면 그 사실을 보여 준다', async () => {
    get.mockResolvedValue(walk({ grade: 'BAD', gradeLabel: '나쁨', score: 45, partial: true, air: null }));
    const wrapper = mountCard();
    await flushPromises();

    const links = wrapper.findAll('[data-testid="walk-index-indoor"] a');
    expect(links.map((a) => a.text())).toEqual(['음식점·카페', '문화시설', '쇼핑']);
    expect(JSON.parse(links[0].attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'CAFE' } });
    expect(wrapper.find('[data-testid="walk-index-partial"]').text()).toBe('미세먼지 정보를 받지 못해 날씨로만 계산했어요.');
  });

  it('산책 지수를 받지 못하면(503) 카드를 숨긴다', async () => {
    get.mockRejectedValue({ response: { status: 503 } });
    const wrapper = mountCard();
    expect(wrapper.find('[data-testid="walk-index-loading"]').exists()).toBe(true);
    await flushPromises();
    expect(wrapper.find('[data-testid="walk-index-card"]').exists()).toBe(false);
    expect(wrapper.find('[data-testid="walk-index-loading"]').exists()).toBe(false);
  });
});
