import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import RecommendationsPage from './RecommendationsPage.vue';
import apiClient from '@/api/apiClient';

const query = vi.hoisted(() => ({ value: {} as Record<string, string> }));
vi.mock('vue-router', () => ({ useRoute: () => ({ query: query.value }), useRouter: () => ({ back: vi.fn(), push: vi.fn() }) }));
vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() }, extractErrorMessage: (_e: unknown, f: string) => f }));
const get = vi.mocked(apiClient.get);

const item = (id: string, group: string, reasons: string[] = ['NEAR']) => ({
  place: { id, name: `장소 ${id}`, category: 'CAFE', categoryName: '음식점·카페', distanceKm: 0.8, rating: 0, reviewCount: 0 },
  score: 70, reasons, group,
});
const response = (places: unknown[]) => ({
  data: { success: true, data: { mode: 'PET', pet: { name: '콩이', sizeCategory: 'SMALL', weightKg: null }, weather: { grade: 'BAD', gradeLabel: '나쁨' }, radiusKm: 10, expanded: false, places } },
});
const RouterLinkStub = { props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>' };
const mountPage = () => mount(RecommendationsPage, { global: { stubs: { RouterLink: RouterLinkStub, PlaceImage: true } } });

describe('RecommendationsPage (TSK-FE-048)', () => {
  beforeEach(() => get.mockReset());

  it('홈이 넘긴 좌표로 불러와 묶음을 정해진 순서로 보여준다', async () => {
    query.value = { lat: '35.1', lng: '129' };
    get.mockResolvedValue(response([item('a', 'MORE'), item('b', 'RAINY_INDOOR', ['RAINY_INDOOR', 'SIZE_OK']), item('c', 'SIZE_CHECK', ['SIZE_UNKNOWN'])]));
    const wrapper = mountPage();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/recommendations', { params: { lat: 35.1, lng: 129 } });
    expect(wrapper.find('[data-testid="recommend-heading"]').text()).toBe('콩이에게 맞는 곳 3곳');
    expect(wrapper.find('[data-testid="recommend-summary"]').text()).toContain('소형견 · 내 위치 10km 안 · 산책 예보 나쁨, 실내 먼저');
    const sections = wrapper.findAll('section').map((s) => s.attributes('data-testid'));
    expect(sections).toEqual(['group-RAINY_INDOOR', 'group-SIZE_CHECK', 'group-MORE']);
    const rainy = wrapper.find('[data-testid="group-RAINY_INDOOR"]');
    expect(rainy.text()).toContain('비 오는 날 실내');
    expect(rainy.text()).toContain('소형견 OK');
    expect(JSON.parse(rainy.find('a').attributes('data-to')!)).toBe('/place/b');
  });

  it('좌표가 없거나 범위 밖이면 서울시청으로, 결과가 없으면 검색으로 안내한다', async () => {
    query.value = { lat: '10', lng: '129' };
    get.mockResolvedValue(response([]));
    const wrapper = mountPage();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/recommendations', { params: { lat: 37.5665, lng: 126.978 } });
    expect(wrapper.find('[data-testid="recommend-summary"]').text()).toContain('서울시청');
    expect(wrapper.find('[data-testid="recommend-empty"]').exists()).toBe(true);
  });
});
