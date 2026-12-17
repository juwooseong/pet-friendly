import { commandScript, mapPageUrl, parseEvent } from '@/map/embedBridge';
import { shouldResearch } from '@/map/useMapPlaces';

const event = (body: Record<string, unknown>) => JSON.stringify({ source: 'petspot-map', v: 1, ...body });
const region = { center: { latitude: 37.5665, longitude: 126.978 }, radiusKm: 2, level: 5 };

describe('지도 메시지 (웹 embedBridge와 같은 규칙)', () => {
  test('페이지 알림 읽기: 출처·버전·모양이 틀리면 버린다', () => {
    expect(parseEvent(event({ type: 'ready', ...region }))).toEqual({ type: 'ready', ...region });
    expect(parseEvent(event({ type: 'markerPress', id: 'p1' }))).toEqual({ type: 'markerPress', id: 'p1' });
    expect(parseEvent(event({ type: 'mapPress' }))).toEqual({ type: 'mapPress' });
    expect(parseEvent(event({ type: 'regionChange', ...region, radiusKm: 0 }))).toBeNull();
    expect(parseEvent(event({ type: 'regionChange', ...region, center: { latitude: 91, longitude: 0 } }))).toBeNull();
    expect(parseEvent(event({ type: 'markerPress', id: '' }))).toBeNull();
    expect(parseEvent(JSON.stringify({ source: 'other', v: 1, type: 'mapPress' }))).toBeNull();
    expect(parseEvent('not json')).toBeNull();
  });

  test('명령 스크립트는 페이지의 receive에 JSON 문자열을 그대로 넘긴다 (따옴표·줄바꿈이 있는 이름도)', () => {
    const script = commandScript({
      type: 'setPlaces',
      places: [{ id: 'p1', name: '멍멍 "카페"\n2호점 ', category: 'CAFE', latitude: 37.5, longitude: 127 }],
      selectedId: null,
    });
    const receive = jest.fn();
    // 페이지 안에서 실행되는 것처럼
    new Function('window', script)({ petspotMap: { receive } });
    expect(JSON.parse(receive.mock.calls[0][0])).toEqual({
      source: 'petspot-map',
      v: 1,
      type: 'setPlaces',
      places: [{ id: 'p1', name: '멍멍 "카페"\n2호점 ', category: 'CAFE', latitude: 37.5, longitude: 127 }],
      selectedId: null,
    });
    // 페이지가 아직 준비 전이면 아무 일도 하지 않는다
    expect(() => new Function('window', script)({})).not.toThrow();
  });

  test('처음 주소', () => {
    expect(mapPageUrl('https://petspot.example/embed/map', { latitude: 37.5665, longitude: 126.978 }, 5)).toBe(
      'https://petspot.example/embed/map?lat=37.566500&lng=126.978000&level=5'
    );
  });

  test('다시 찾기: 반경의 1/4 이상 움직이거나 반경이 20% 이상 바뀔 때만', () => {
    expect(shouldResearch(null, region)).toBe(true);
    // 2km 반경에서 약 0.3km 이동 → 그대로
    expect(shouldResearch(region, { ...region, center: { latitude: 37.5692, longitude: 126.978 } })).toBe(false);
    // 약 0.6km 이동 → 다시
    expect(shouldResearch(region, { ...region, center: { latitude: 37.572, longitude: 126.978 } })).toBe(true);
    expect(shouldResearch(region, { ...region, radiusKm: 2.3 })).toBe(false);
    expect(shouldResearch(region, { ...region, radiusKm: 4 })).toBe(true);
  });
});
