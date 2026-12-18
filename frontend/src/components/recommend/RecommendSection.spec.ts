import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import { createPinia, setActivePinia } from 'pinia';
import RecommendSection from './RecommendSection.vue';
import apiClient from '@/api/apiClient';
import { getGrantedPosition, getPosition } from '@/utils/walkLocation';

vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() }, extractErrorMessage: (_e: unknown, f: string) => f }));
vi.mock('@/utils/walkLocation', () => ({ getGrantedPosition: vi.fn(), getPosition: vi.fn(), canLocate: () => true }));
const get = vi.mocked(apiClient.get);

const place = (i: number) => ({ id: `p${i}`, name: `장소${i}`, category: 'CAFE', categoryName: '음식점·카페', distanceKm: 0.5, rating: 4.5, reviewCount: 2, stale: i === 0 });
const response = (over: Record<string, unknown> = {}) => ({
  data: { success: true, data: {
    mode: 'GUEST', pet: null, weather: { grade: 'GOOD', gradeLabel: '좋음' }, radiusKm: 10, expanded: false,
    places: Array.from({ length: 10 }, (_, i) => ({ place: place(i), score: 90 - i, reasons: ['NEAR'], group: 'NEAR' })), ...over,
  } },
});
const RouterLinkStub = { props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>' };
const mountSection = () => mount(RecommendSection, { global: { stubs: { RouterLink: RouterLinkStub, PlaceImage: true } } });

describe('RecommendSection (TSK-FE-048)', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    get.mockReset();
    vi.mocked(getGrantedPosition).mockResolvedValue(null);
    vi.mocked(getPosition).mockResolvedValue(null);
  });

  it('위치를 허락하지 않았으면 서울시청 기준으로 5곳만 보이고 전체 보기로 좌표를 넘긴다', async () => {
    get.mockResolvedValue(response());
    const wrapper = mountSection();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/recommendations', { params: { lat: 37.5665, lng: 126.978 } });
    expect(wrapper.findAll('[data-testid="recommend-list"] > *')).toHaveLength(5);
    expect(wrapper.find('[data-testid="recommend-summary"]').text()).toBe('서울시청 10km 안 · 산책하기 좋은 날');
    const all = wrapper.find('[data-testid="recommend-all"]');
    expect(all.text()).toContain('전체 10곳');
    expect(JSON.parse(all.attributes('data-to')!)).toEqual({ name: 'Recommendations', query: { lat: '37.5665', lng: '126.978', seoul: '1' } });
    expect(wrapper.find('[data-testid="recommend-login"]').exists()).toBe(true);
    expect(wrapper.text()).toContain('오래된 정보');
  });

  it('"내 위치로 다시 고르기"를 누르면 내 위치로 다시 불러온다', async () => {
    get.mockResolvedValue(response());
    vi.mocked(getPosition).mockResolvedValue({ latitude: 35.1, longitude: 129.0 });
    const wrapper = mountSection();
    await flushPromises();
    await wrapper.find('[data-testid="recommend-locate"]').trigger('click');
    await flushPromises();
    expect(get).toHaveBeenLastCalledWith('/recommendations', { params: { lat: 35.1, lng: 129.0 } });
    expect(wrapper.find('[data-testid="recommend-summary"]').text()).toContain('내 위치');
    expect(wrapper.find('[data-testid="recommend-locate"]').exists()).toBe(false);
  });

  it('반려동물이 있으면 이름으로 제목을 붙이고, 넓혔으면 알려준다', async () => {
    vi.mocked(getGrantedPosition).mockResolvedValue({ latitude: 35.1, longitude: 129.0 });
    get.mockResolvedValue(response({ mode: 'PET', pet: { name: '콩이', sizeCategory: 'SMALL', weightKg: 6.2 }, expanded: true, radiusKm: 30 }));
    const wrapper = mountSection();
    await flushPromises();
    expect(wrapper.find('h2').text()).toBe('콩이에게 맞는 곳');
    expect(wrapper.find('[data-testid="recommend-expanded"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="recommend-login"]').exists()).toBe(false);
  });

  it('맞는 곳이 없으면 검색으로 안내하고, 실패하면 다시 시도할 수 있다', async () => {
    get.mockResolvedValueOnce(response({ places: [] }));
    const empty = mountSection();
    await flushPromises();
    expect(empty.find('[data-testid="recommend-empty"]').exists()).toBe(true);
    expect(empty.find('[data-testid="recommend-all"]').exists()).toBe(false);

    get.mockRejectedValueOnce(new Error('x')).mockResolvedValueOnce(response());
    const failed = mountSection();
    await flushPromises();
    expect(failed.text()).toContain('추천 장소를 불러오지 못했어요');
    await failed.findAll('button').find((b) => b.text() === '다시 시도')!.trigger('click');
    await flushPromises();
    expect(failed.findAll('[data-testid="recommend-list"] > *')).toHaveLength(5);
  });
});
