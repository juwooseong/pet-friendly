import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { mount, flushPromises } from '@vue/test-utils';

const loadKakaoMapsMock = vi.fn();
vi.mock('@/utils/kakaoMap', () => ({
  loadKakaoMaps: (...args: any[]) => loadKakaoMapsMock(...args),
}));

import EmbedMapPage from './EmbedMapPage.vue';

/** 카카오 지도 SDK 가짜: 마커·이름표·지도 이벤트를 기록하고 직접 일으킬 수 있다 */
function makeFakeSdk() {
  const handlers = new Map<any, Record<string, () => void>>();
  const markers: any[] = [];
  const overlays: any[] = [];
  const maps: any[] = [];
  const latLng = (lat: number, lng: number) => ({ lat, lng, getLat: () => lat, getLng: () => lng });
  const sdk = {
    LatLng: vi.fn(function (lat: number, lng: number) {
      return latLng(lat, lng);
    }),
    Map: vi.fn(function (this: any, _container: HTMLElement, options: any) {
      this.center = options.center;
      this.level = options.level;
      this.getCenter = () => this.center;
      this.getLevel = () => this.level;
      this.getBounds = () => ({ getNorthEast: () => latLng(this.center.lat + 0.02, this.center.lng + 0.02) });
      this.setCenter = vi.fn((c: any) => (this.center = c));
      this.setLevel = vi.fn((l: number) => (this.level = l));
      maps.push(this);
    }),
    Marker: vi.fn(function (this: any, options: any) {
      this.options = options;
      this.setMap = vi.fn();
      this.setZIndex = vi.fn();
      markers.push(this);
    }),
    CustomOverlay: vi.fn(function (this: any, options: any) {
      this.options = options;
      this.setMap = vi.fn();
      overlays.push(this);
    }),
    event: {
      addListener: vi.fn((target: any, name: string, handler: () => void) => {
        handlers.set(target, { ...(handlers.get(target) ?? {}), [name]: handler });
      }),
    },
  };
  const fire = (target: any, name: string) => handlers.get(target)?.[name]?.();
  return { sdk, markers, overlays, maps, fire };
}

const send = (body: Record<string, unknown>, target: EventTarget = window, bubbles = false) =>
  target.dispatchEvent(
    new MessageEvent('message', { data: JSON.stringify({ source: 'petspot-map', v: 1, ...body }), bubbles })
  );

const place = (id: string, name = `장소 ${id}`) => ({ id, name, category: 'CAFE', latitude: 37.5, longitude: 127 });

describe('EmbedMapPage (TSK-FE-046)', () => {
  let fake: ReturnType<typeof makeFakeSdk>;
  let posted: any[];

  beforeEach(() => {
    vi.useFakeTimers();
    fake = makeFakeSdk();
    loadKakaoMapsMock.mockReset();
    loadKakaoMapsMock.mockResolvedValue(fake.sdk);
    posted = [];
    window.ReactNativeWebView = { postMessage: (m: string) => posted.push(JSON.parse(m)) };
    window.history.replaceState({}, '', '/embed/map?lat=35.1&lng=129.04&level=4');
  });

  afterEach(() => {
    vi.useRealTimers();
    delete window.ReactNativeWebView;
  });

  it('주소의 중심으로 지도를 그리고, 다 그리면 보이는 영역과 함께 ready를 알린다', async () => {
    const wrapper = mount(EmbedMapPage, { attachTo: document.body });
    await flushPromises();

    expect(fake.maps[0].center).toMatchObject({ lat: 35.1, lng: 129.04 });
    expect(fake.maps[0].level).toBe(4);
    expect(posted[0]).toMatchObject({ type: 'ready', center: { latitude: 35.1, longitude: 129.04 }, level: 4 });
    expect(posted[0].radiusKm).toBeGreaterThan(1);
    expect(document.head.querySelector('meta[name="robots"]')?.getAttribute('content')).toBe('noindex');
    wrapper.unmount();
  });

  it('지도를 다 그리기 전에 온 장소도 그린 뒤 마커로, 마커를 누르면 이름표와 markerPress', async () => {
    const wrapper = mount(EmbedMapPage, { attachTo: document.body });
    send({ type: 'setPlaces', places: [place('p1', '<b>멍멍</b> 카페'), place('p2')], selectedId: null });
    await flushPromises();

    expect(fake.markers).toHaveLength(2);
    const marker = fake.markers[0];
    fake.fire(marker, 'click');

    expect(posted.at(-1)).toMatchObject({ type: 'markerPress', id: 'p1' });
    const label = fake.overlays.at(-1).options.content as HTMLElement;
    // 글자로만 넣는다 (HTML로 해석하지 않음)
    expect(label.textContent).toBe('<b>멍멍</b> 카페');
    expect(label.querySelector('b')).toBeNull();
    expect(marker.setZIndex).toHaveBeenLastCalledWith(5);

    // 새 목록으로 바꾸면 이전 마커는 지도에서 내린다
    send({ type: 'setPlaces', places: [place('p3')], selectedId: null });
    expect(fake.markers[1].setMap).toHaveBeenCalledWith(null);
    wrapper.unmount();
  });

  it('안드로이드처럼 document로 온 명령은 window까지 올라와도 한 번만 받고, 이동·내 위치를 그린다', async () => {
    const wrapper = mount(EmbedMapPage, { attachTo: document.body });
    await flushPromises();

    send({ type: 'moveTo', center: { latitude: 37.56, longitude: 126.97 }, level: 6 }, document, true);
    expect(fake.maps[0].setLevel).toHaveBeenCalledTimes(1);
    expect(fake.maps[0].setLevel).toHaveBeenCalledWith(6);
    expect(fake.maps[0].center).toMatchObject({ lat: 37.56, lng: 126.97 });

    send({ type: 'setMyLocation', location: { latitude: 37.56, longitude: 126.97 } });
    expect((fake.overlays.at(-1).options.content as HTMLElement).className).toBe('embed-map-me');
    wrapper.unmount();
  });

  it('지도 이동이 끝나면 잠시 뒤 regionChange, 빈 곳을 누르면 mapPress', async () => {
    const wrapper = mount(EmbedMapPage, { attachTo: document.body });
    await flushPromises();
    const map = fake.maps[0];

    map.center = { lat: 37.6, lng: 127.1, getLat: () => 37.6, getLng: () => 127.1 };
    fake.fire(map, 'idle');
    fake.fire(map, 'idle');
    vi.advanceTimersByTime(300);
    expect(posted.filter((m) => m.type === 'regionChange')).toHaveLength(1);
    expect(posted.at(-1)).toMatchObject({ type: 'regionChange', center: { latitude: 37.6, longitude: 127.1 } });

    fake.fire(map, 'click');
    expect(posted.at(-1)).toEqual({ source: 'petspot-map', v: 1, type: 'mapPress' });
    wrapper.unmount();
  });

  it('지도 SDK를 못 불러오면 안내하고 앱에 error', async () => {
    loadKakaoMapsMock.mockRejectedValue(new Error('키 없음'));
    const wrapper = mount(EmbedMapPage, { attachTo: document.body });
    await flushPromises();

    expect(wrapper.find('[data-testid="embed-map-error"]').text()).toContain('지도를 불러오지 못했어요');
    expect(posted).toEqual([{ source: 'petspot-map', v: 1, type: 'error', message: '키 없음' }]);
    wrapper.unmount();
  });
});
