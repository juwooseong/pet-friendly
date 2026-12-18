import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { mount, flushPromises, enableAutoUnmount } from '@vue/test-utils';
import PlaceAreaCrumbs from './PlaceAreaCrumbs.vue';
import PopularAreas from './PopularAreas.vue';
import apiClient from '@/api/apiClient';

vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() } }));
const get = vi.mocked(apiClient.get);
enableAutoUnmount(afterEach);

const RouterLinkStub = { props: ['to'], template: '<a :data-to="to"><slot /></a>' };
const stubs = { global: { stubs: { RouterLink: RouterLinkStub } } };

describe('지역 경로·인기 지역 (TSK-FE-051)', () => {
  beforeEach(() => { get.mockReset(); });

  it('상세의 지역 경로는 장소의 지역 모음으로 잇고, 주소를 못 읽으면 숨는다', async () => {
    get.mockResolvedValue({
      data: { data: {
        sido: { slug: 'seoul', name: '서울특별시', label: '서울' },
        sigungu: { slug: 'gangnam-gu', name: '강남구', label: '서울 강남구' },
        type: { slug: 'cafe', category: 'CAFE', label: '카페', companion: true }, count: 24, indexable: true,
      } },
    } as never);
    const wrapper = mount(PlaceAreaCrumbs, { props: { placeId: 'p1' }, ...stubs });
    await flushPromises();
    expect(get).toHaveBeenCalledWith('/places/p1/area');
    expect(wrapper.findAll('a').map((a) => a.attributes('data-to'))).toEqual(['/', '/area/seoul', '/area/seoul/gangnam-gu', '/area/seoul/gangnam-gu/cafe']);
    expect(wrapper.emitted('loaded')?.[0]?.[0]).toMatchObject({ count: 24 });

    get.mockResolvedValue({ data: { data: null } } as never);
    const empty = mount(PlaceAreaCrumbs, { props: { placeId: 'p2' }, ...stubs });
    await flushPromises();
    expect(empty.find('nav').exists()).toBe(false);
  });

  it('홈 인기 지역은 모음 링크를 보여 준다', async () => {
    get.mockResolvedValue({
      data: { data: { minPlaces: 3, sidos: [{ slug: 'busan', name: '부산광역시', label: '부산', types: [],
        sigungus: [{ slug: 'haeundae-gu', name: '해운대구', label: '부산 해운대구', types: [{ type: 'hotel', category: 'HOTEL', label: '숙소', count: 40 }] }] }] } },
    } as never);
    const wrapper = mount(PopularAreas, stubs);
    await flushPromises();
    expect(wrapper.find('[data-testid="popular-areas"]').text()).toContain('부산 해운대구 숙소');
    expect(wrapper.find('[data-testid="popular-areas"] li a').attributes('data-to')).toBe('/area/busan/haeundae-gu/hotel');
    wrapper.unmount();
  });

  it('인기 지역을 받지 못하면 숨는다', async () => {
    get.mockImplementation(() => Promise.reject(new Error('down')));
    const hidden = mount(PopularAreas, stubs);
    await flushPromises();
    expect(hidden.find('[data-testid="popular-areas"]').exists()).toBe(false);
  });
});
