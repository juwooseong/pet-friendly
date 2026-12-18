import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import AreaHubPage from './AreaHubPage.vue';
import apiClient from '@/api/apiClient';

const route = vi.hoisted(() => ({ value: { params: {} as Record<string, string>, fullPath: '' } }));
vi.mock('vue-router', () => ({ useRoute: () => route.value }));
vi.mock('@/api/apiClient', () => ({ default: { get: vi.fn() }, extractErrorMessage: (_e: unknown, f: string) => f }));
const get = vi.mocked(apiClient.get);

const t = (type: string, label: string, count: number) => ({ type, category: type.toUpperCase(), label, count });
const list = {
  data: {
    success: true,
    data: {
      minPlaces: 3,
      sidos: [{
        slug: 'seoul', name: '서울특별시', label: '서울', types: [t('cafe', '카페', 300)],
        sigungus: [{ slug: 'gangnam-gu', name: '강남구', label: '서울 강남구', types: [t('cafe', '카페', 24), t('park', '공원', 4)] }],
      }],
    },
  },
};
const RouterLinkStub = { props: ['to'], template: '<a :data-to="to"><slot /></a>' };
const open = async (params: Record<string, string>) => {
  route.value = { params, fullPath: `/area/${Object.values(params).join('/')}` };
  const wrapper = mount(AreaHubPage, { global: { stubs: { RouterLink: RouterLinkStub } } });
  await flushPromises();
  return wrapper;
};

describe('AreaHubPage (TSK-FE-051)', () => {
  beforeEach(() => {
    get.mockReset();
    get.mockResolvedValue(list);
  });

  it('전국: 시도 목록', async () => {
    const wrapper = await open({});
    expect(wrapper.find('[data-testid="area-hub-heading"]').text()).toBe('지역별 애견동반 장소');
    expect(wrapper.find('[data-testid="area-hub-sidos"] a').attributes('data-to')).toBe('/area/seoul');
  });

  it('시도: 시도 전체 유형과 시군구 목록', async () => {
    const wrapper = await open({ sido: 'seoul' });
    expect(wrapper.find('[data-testid="area-hub-heading"]').text()).toBe('서울 애견동반 장소');
    expect(wrapper.find('[data-testid="area-hub-types"] a').attributes('data-to')).toBe('/area/seoul/cafe');
    const links = wrapper.findAll('[data-testid="area-hub-sigungus"] a').map((a) => a.attributes('data-to'));
    expect(links).toEqual(['/area/seoul/gangnam-gu', '/area/seoul/gangnam-gu/cafe', '/area/seoul/gangnam-gu/park']);
    expect(document.title).toBe('서울 애견동반 장소 | PetSpot 펫스팟');
  });

  it('시군구: 유형 모음, 목록에 없는 시군구는 안내와 noindex', async () => {
    const wrapper = await open({ sido: 'seoul', sigungu: 'gangnam-gu' });
    expect(wrapper.find('[data-testid="area-hub-heading"]').text()).toBe('서울 강남구 애견동반 장소');
    expect(wrapper.findAll('[data-testid="area-hub-types"] a').map((a) => a.attributes('data-to')))
      .toEqual(['/area/seoul/gangnam-gu/cafe', '/area/seoul/gangnam-gu/park']);
    wrapper.unmount();

    const missing = await open({ sido: 'seoul', sigungu: 'nowhere-gu' });
    expect(missing.find('[data-testid="area-hub-missing"]').text()).toContain('서울 전체 보기');
    expect(document.head.querySelector('meta[name="robots"]')?.getAttribute('content')).toBe('noindex, follow');
    missing.unmount();
  });
});
