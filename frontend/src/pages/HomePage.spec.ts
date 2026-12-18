import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import HomePage from './HomePage.vue';

vi.mock('@/api/apiClient', () => ({
  default: { get: vi.fn().mockResolvedValue({ data: { success: true, data: { content: [] } } }) },
  extractErrorMessage: (_err: any, fallback: string) => fallback,
}));

function mountPage() {
  return mount(HomePage, {
    global: { stubs: { WalkIndexCard: true, RecommendSection: true, PopularAreas: true, RouterLink: { props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot /></a>' } } },
  });
}

describe('HomePage (TSK-FE-028)', () => {
  beforeEach(() => localStorage.clear());

  it('짧은 스토리는 닫으면 다음 방문에도 보이지 않는다', async () => {
    const first = mountPage();
    await flushPromises();
    expect(first.find('[data-testid="home-story"]').exists()).toBe(true);

    await first.find('button[aria-label="스토리 닫기"]').trigger('click');
    expect(first.find('[data-testid="home-story"]').exists()).toBe(false);
    first.unmount();

    const second = mountPage();
    await flushPromises();
    expect(second.find('[data-testid="home-story"]').exists()).toBe(false);
  });

  it('장소 유형 바로가기는 검색 화면을 해당 유형으로 연다', async () => {
    const wrapper = mountPage();
    await flushPromises();
    const cafe = wrapper.findAll('nav[aria-label="장소 유형 바로가기"] a').find((a) => a.text() === '음식점·카페');
    expect(JSON.parse(cafe!.attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'CAFE' } });
  });

  it('바로가기에는 장소가 있는 유형(동물병원 TSK-FE-039·미용 TSK-DATA-019 포함)과 "전체"만 있다 (TSK-FE-038)', async () => {
    const wrapper = mountPage();
    await flushPromises();
    const links = wrapper.findAll('nav[aria-label="장소 유형 바로가기"] a');
    expect(links.map((a) => a.text())).toEqual(['음식점·카페', '숙소', '공원', '문화시설', '쇼핑', '동물병원', '미용', '전체']);
    expect(JSON.parse(links[5].attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'HOSPITAL' } });
    expect(JSON.parse(links[6].attributes('data-to')!)).toEqual({ path: '/search', query: { category: 'SALON' } });
    expect(JSON.parse(links[7].attributes('data-to')!)).toEqual({ path: '/search' });
  });

  it('예전 인기순 목록 대신 맞춤 추천 섹션을 보여준다 (TSK-FE-048)', async () => {
    const wrapper = mountPage();
    await flushPromises();
    expect(wrapper.findComponent({ name: 'RecommendSection' }).exists()).toBe(true);
    expect(wrapper.findComponent({ name: 'PopularAreas' }).exists()).toBe(true);
    expect(wrapper.find('[data-testid="home-heading"]').text()).toContain('애견동반 카페·숙소·공원 찾기');
    expect(wrapper.text()).not.toContain('추천 동반 장소');
  });
});
