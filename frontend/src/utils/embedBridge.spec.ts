import { describe, it, expect, vi, afterEach } from 'vitest';
import { MAX_EMBED_PLACES, parseCommand, postToApp, readInitialView } from './embedBridge';

const msg = (body: Record<string, unknown>) => ({ source: 'petspot-map', v: 1, ...body });
const place = (id: string, extra: Record<string, unknown> = {}) => ({
  id,
  name: `장소 ${id}`,
  category: 'CAFE',
  latitude: 37.5,
  longitude: 127,
  ...extra,
});

describe('embedBridge (TSK-FE-046)', () => {
  afterEach(() => {
    delete window.ReactNativeWebView;
  });

  it('JSON 문자열과 객체 모두 읽고, 출처·버전이 다르거나 깨진 메시지는 버린다', () => {
    const select = msg({ type: 'select', id: 'p1' });
    expect(parseCommand(JSON.stringify(select))).toEqual({ type: 'select', id: 'p1' });
    expect(parseCommand(select)).toEqual({ type: 'select', id: 'p1' });
    expect(parseCommand({ ...select, source: 'other' })).toBeNull();
    expect(parseCommand({ ...select, v: 2 })).toBeNull();
    expect(parseCommand('{not json')).toBeNull();
    expect(parseCommand(msg({ type: 'unknown' }))).toBeNull();
  });

  it('장소 목록: 좌표·id가 틀린 칸은 빼고, 이름은 자르고, 상한까지만', () => {
    const command = parseCommand(
      msg({
        type: 'setPlaces',
        selectedId: 'p1',
        places: [
          place('p1', { name: '<img src=x onerror=alert(1)>' + 'a'.repeat(200) }),
          place('p2', { latitude: 200 }),
          place('', {}),
          { id: 'p3', latitude: '37', longitude: 127 },
          place('p4', { latitude: Number.NaN }),
        ],
      })
    );
    expect(command).toMatchObject({ type: 'setPlaces', selectedId: 'p1' });
    if (command?.type !== 'setPlaces') throw new Error('setPlaces 아님');
    expect(command.places.map((p) => p.id)).toEqual(['p1']);
    expect(command.places[0].name).toHaveLength(100);

    const many = parseCommand(msg({ type: 'setPlaces', places: Array.from({ length: 400 }, (_, i) => place(`p${i}`)) }));
    expect(many?.type === 'setPlaces' && many.places).toHaveLength(MAX_EMBED_PLACES);
  });

  it('이동·내 위치·고르기 풀기', () => {
    expect(parseCommand(msg({ type: 'moveTo', center: { latitude: 35.1, longitude: 129 }, level: 4 }))).toEqual({
      type: 'moveTo',
      center: { latitude: 35.1, longitude: 129 },
      level: 4,
    });
    expect(parseCommand(msg({ type: 'moveTo', center: { latitude: 35.1, longitude: 129 }, level: 99 }))).toMatchObject({
      level: null,
    });
    expect(parseCommand(msg({ type: 'moveTo', center: { latitude: 'x' } }))).toBeNull();
    expect(parseCommand(msg({ type: 'setMyLocation', location: null }))).toEqual({ type: 'setMyLocation', location: null });
    expect(parseCommand(msg({ type: 'select', id: null }))).toEqual({ type: 'select', id: null });
  });

  it('앱에 보낼 때는 출처·버전을 붙인 JSON, 앱 밖이면 보내지 않는다', () => {
    expect(postToApp({ type: 'mapPress' })).toBe(false);
    const postMessage = vi.fn();
    window.ReactNativeWebView = { postMessage };
    expect(postToApp({ type: 'markerPress', id: 'p1' })).toBe(true);
    expect(JSON.parse(postMessage.mock.calls[0][0])).toEqual({ source: 'petspot-map', v: 1, type: 'markerPress', id: 'p1' });
  });

  it('주소의 처음 중심·확대 수준', () => {
    expect(readInitialView('?lat=35.1&lng=129.04&level=3')).toEqual({
      center: { latitude: 35.1, longitude: 129.04 },
      level: 3,
    });
    expect(readInitialView('?lat=&lng=129&level=0')).toEqual({ center: null, level: null });
    expect(readInitialView('')).toEqual({ center: null, level: null });
  });
});
