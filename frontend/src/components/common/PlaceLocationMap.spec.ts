import { describe, it, expect, vi, beforeEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';
import PlaceLocationMap from './PlaceLocationMap.vue';

vi.mock('@/utils/kakaoMap', () => ({ loadKakaoMaps: vi.fn() }));
import { loadKakaoMaps } from '@/utils/kakaoMap';

/** 카카오 StaticMap 흉내: 실제 SDK처럼 컨테이너 안에 링크와 지도 이미지를 넣는다 */
function fakeMaps() {
  const StaticMap = vi.fn(function (container: HTMLElement, _options: unknown) {
    container.innerHTML = '<a href="https://map.kakao.com"><img src="https://map.example/static.png"></a>';
  });
  const LatLng = vi.fn(function (lat: number, lng: number) {
    return { lat, lng };
  });
  return { StaticMap, LatLng };
}

function mountMap() {
  return mount(PlaceLocationMap, {
    props: { latitude: 37.5567, longitude: 126.9236, name: '홍대 애견카페', category: 'HOTEL' },
  });
}

describe('PlaceLocationMap (TSK-FE-035)', () => {
  beforeEach(() => {
    vi.mocked(loadKakaoMaps).mockReset();
  });

  it('장소 좌표로 정적 지도를 그리고 안내 문구를 보여 준다', async () => {
    const maps = fakeMaps();
    vi.mocked(loadKakaoMaps).mockResolvedValue(maps);

    const wrapper = mountMap();
    await flushPromises();

    expect(maps.LatLng).toHaveBeenCalledWith(37.5567, 126.9236);
    const options = maps.StaticMap.mock.calls[0][1] as any;
    expect(options.center).toEqual({ lat: 37.5567, lng: 126.9236 });
    expect(options.marker.position).toEqual({ lat: 37.5567, lng: 126.9236 });
    expect(wrapper.find('[data-testid="place-location-map"]').attributes('data-state')).toBe('ready');
    expect(wrapper.find('[data-testid="place-location-map-badge"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="place-image-placeholder"]').exists()).toBe(false);
    expect(wrapper.find('img[src="https://map.example/static.png"]').attributes('alt')).toBe('홍대 애견카페 위치 지도');
  });

  it('지도를 그리는 동안에는 캐릭터 그림을 보여 준다', async () => {
    vi.mocked(loadKakaoMaps).mockReturnValue(new Promise(() => {}));

    const wrapper = mountMap();
    await flushPromises();

    expect(wrapper.find('[data-testid="place-image-placeholder"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="place-location-map-badge"]').exists()).toBe(false);
  });

  it('지도 SDK를 불러오지 못하면 캐릭터 그림으로 대체한다', async () => {
    vi.mocked(loadKakaoMaps).mockRejectedValue(new Error('no key'));

    const wrapper = mountMap();
    await flushPromises();

    expect(wrapper.find('[data-testid="place-location-map"]').attributes('data-state')).toBe('failed');
    expect(wrapper.find('[data-testid="place-image-placeholder"]').exists()).toBe(true);
  });

  it('지도 이미지가 깨지면 캐릭터 그림으로 대체한다', async () => {
    vi.mocked(loadKakaoMaps).mockResolvedValue(fakeMaps());

    const wrapper = mountMap();
    await flushPromises();
    await wrapper.find('img[src="https://map.example/static.png"]').trigger('error');

    expect(wrapper.find('[data-testid="place-location-map"]').attributes('data-state')).toBe('failed');
    expect(wrapper.find('[data-testid="place-image-placeholder"]').exists()).toBe(true);
  });
});
