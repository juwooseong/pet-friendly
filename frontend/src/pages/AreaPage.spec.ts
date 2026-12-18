import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import AreaPage from './AreaPage.vue';
import apiClient from '@/api/apiClient';

const route = vi.hoisted(() => ({ value: { params: {} as Record<string, string>, fullPath: '' } }));
vi.mock('vue-router', () => ({ useRoute: () => route.value }));
vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() }, extractErrorMessage: (_e: unknown, f: string) => f }));
const get = vi.mocked(apiClient.get);

const place = (id: string, sizes: string[] | null = ['SMALL']) => ({
  id, name: `장소 ${id}`, category: 'CAFE', categoryName: '음식점·카페', address: '서울특별시 강남구 1', rating: 4.5, reviewCount: 2,
  allowedSizes: sizes, lastCheckedAt: null, lastCheckedBy: null,
});
const body = (overrides: Record<string, unknown> = {}, content = [place('a'), place('b', null)], hasNext = false, pageIndex = 0) => ({
  data: {
    success: true,
    data: {
      sido: { slug: 'seoul', name: '서울특별시', label: '서울' },
      sigungu: { slug: 'gangnam-gu', name: '강남구', label: '서울 강남구' },
      type: { slug: 'cafe', category: 'CAFE', label: '카페', companion: true },
      label: '서울 강남구',
      indexable: true,
      summary: { total: 24, smallOnly: 2, largeOk: 21, sizeUnknown: 1, indoorOk: 0, recentlyConfirmed: 0 },
      places: { content, page: pageIndex, size: 30, totalElements: 24, totalPages: 2, hasNext },
      otherTypes: [{ type: 'park', category: 'PARK', label: '공원', count: 5 }],
      nearby: [{ sido: 'seoul', sigungu: 'seocho-gu', label: '서울 서초구', count: 12 }],
      ...overrides,
    },
  },
});
const RouterLinkStub = { props: ['to'], template: '<a :data-to="to"><slot /></a>' };
const mountPage = () => mount(AreaPage, { global: { stubs: { RouterLink: RouterLinkStub, PlaceImage: true } } });
const robots = () => document.head.querySelector('meta[name="robots"]')?.getAttribute('content') ?? null;

describe('AreaPage (TSK-FE-051)', () => {
  beforeEach(() => {
    get.mockReset();
    route.value = { params: { sido: 'seoul', sigungu: 'gangnam-gu', type: 'cafe' }, fullPath: '/area/seoul/gangnam-gu/cafe' };
  });

  it('제목·조건 요약·목록·다른 유형·옆 지역·자주 묻는 질문을 그린다', async () => {
    get.mockResolvedValue(body());
    const wrapper = mountPage();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/areas/seoul/gangnam-gu/cafe', { params: { page: 0, size: 30 } });
    expect(wrapper.find('[data-testid="area-heading"]').text()).toBe('서울 강남구 애견동반 카페 24곳');
    expect(document.title).toBe('서울 강남구 애견동반 카페 24곳 | PetSpot 펫스팟');
    expect(wrapper.find('[data-testid="area-summary"]').text()).toContain('대형견 가능 21곳');
    expect(wrapper.find('[data-testid="area-summary"]').text()).not.toContain('실내 가능');
    const list = wrapper.find('[data-testid="area-places"]').text();
    expect(list).toContain('소형견 가능');
    expect(list).toContain('크기 정보 없음');
    expect(wrapper.find('[data-testid="area-crumbs"]').text()).toContain('강남구');
    expect(wrapper.find('[data-testid="area-other-types"] a').attributes('data-to')).toBe('/area/seoul/gangnam-gu/park');
    expect(wrapper.find('[data-testid="area-nearby"] a').attributes('data-to')).toBe('/area/seoul/seocho-gu/cafe');
    expect(wrapper.find('[data-testid="area-faq"]').text()).toContain('대형견과 갈 수 있는 카페가 있나요?');
    expect(robots()).toBeNull();
    wrapper.unmount();
  });

  it('더 보기는 다음 페이지를 이어 붙인다', async () => {
    get.mockResolvedValueOnce(body({}, [place('a')], true)).mockResolvedValueOnce(body({}, [place('c')], false, 1));
    const wrapper = mountPage();
    await flushPromises();
    await wrapper.find('[data-testid="area-more"]').trigger('click');
    await flushPromises();
    expect(get).toHaveBeenLastCalledWith('/areas/seoul/gangnam-gu/cafe', { params: { page: 1, size: 30 } });
    expect(wrapper.findAll('[data-testid="area-places"] li')).toHaveLength(2);
    expect(wrapper.find('[data-testid="area-more"]').exists()).toBe(false);
    wrapper.unmount();
  });

  it('3곳 미만은 noindex, 시도 전체 모음 주소, 나가면 noindex를 뺀다', async () => {
    route.value = { params: { sido: 'busan', type: 'hospital' }, fullPath: '/area/busan/hospital' };
    get.mockResolvedValue(body({
      sigungu: null, label: '부산', indexable: false,
      type: { slug: 'hospital', category: 'HOSPITAL', label: '동물병원', companion: false },
      summary: { total: 2, smallOnly: 0, largeOk: 0, sizeUnknown: 0, indoorOk: 0, recentlyConfirmed: 0 },
    }));
    const wrapper = mountPage();
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/areas/busan/hospital', expect.anything());
    expect(wrapper.find('[data-testid="area-heading"]').text()).toBe('부산 동물병원 2곳');
    expect(wrapper.find('[data-testid="area-faq"]').exists()).toBe(false);
    expect(robots()).toBe('noindex, follow');
    wrapper.unmount();
    expect(robots()).toBeNull();
  });

  it('없는 모음은 안내와 지역 목록 링크', async () => {
    get.mockRejectedValue({ response: { status: 404 } });
    const wrapper = mountPage();
    await flushPromises();
    expect(wrapper.find('[data-testid="area-not-found"]').exists()).toBe(true);
    expect(robots()).toBe('noindex, follow');
    wrapper.unmount();
  });
});
