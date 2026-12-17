import { act, fireEvent, render, screen, waitFor } from '@testing-library/react-native';
import MapScreen from '@/app/(tabs)/map';
import { place } from '../test-utils/places';

/** 가짜 WebView: 받은 속성을 남기고, injectJavaScript로 보낸 명령을 기록한다 */
const mockInjected: string[] = [];
let mockWebProps: Record<string, any> = {};
jest.mock('react-native-webview', () => {
  const { forwardRef, useImperativeHandle } = jest.requireActual('react');
  const { View } = jest.requireActual('react-native');
  const WebView = forwardRef((props: Record<string, any>, ref: unknown) => {
    mockWebProps = props;
    useImperativeHandle(ref, () => ({
      injectJavaScript: (script: string) => mockInjected.push(script),
      reload: jest.fn(),
    }));
    return <View testID={props.testID} />;
  });
  return { WebView };
});
jest.mock('expo-router', () => ({ router: { push: jest.fn() } }));
let mockLocation = { coords: { latitude: 35.1, longitude: 129.04 }, fallbackReason: null as string | null };
jest.mock('@/places/location', () => ({
  ...jest.requireActual('@/places/location'),
  getCurrentCoords: jest.fn(async () => mockLocation),
}));

const fromPage = (body: Record<string, unknown>) =>
  act(() => mockWebProps.onMessage({ nativeEvent: { data: JSON.stringify({ source: 'petspot-map', v: 1, ...body }) } }));

/** 보낸 명령들 (스크립트에서 JSON을 꺼낸다) */
const commands = () =>
  mockInjected.map((script) => {
    const receive = jest.fn();
    new Function('window', script)({ petspotMap: { receive } });
    return JSON.parse(receive.mock.calls[0][0]);
  });

const searchResult = (ids: string[], total = ids.length) => ({
  ok: true,
  status: 200,
  json: async () => ({
    success: true,
    data: {
      content: ids.map((id) => place({ id, name: `장소 ${id}`, latitude: 35.1, longitude: 129 })),
      page: 0,
      size: 100,
      totalElements: total,
      hasNext: false,
    },
    error: null,
  }),
});

const region = { center: { latitude: 35.1, longitude: 129.04 }, radiusKm: 2, level: 5 };

describe('<MapScreen /> 지도 탭', () => {
  const fetchMock = jest.fn();

  beforeEach(() => {
    mockInjected.length = 0;
    mockWebProps = {};
    mockLocation = { coords: { latitude: 35.1, longitude: 129.04 }, fallbackReason: null };
    fetchMock.mockReset();
    globalThis.fetch = fetchMock as unknown as typeof fetch;
  });

  test('내 위치로 지도를 열고, 준비되면 그 영역을 찾아 마커로 보낸다', async () => {
    fetchMock.mockResolvedValue(searchResult(['a', 'b'], 140));
    await render(<MapScreen />);

    await waitFor(() => expect(mockWebProps.source).toBeDefined());
    expect(mockWebProps.source.uri).toBe('https://petspot.duckdns.org/embed/map?lat=35.100000&lng=129.040000&level=5');

    await fromPage({ type: 'ready', ...region });
    const lastSetPlaces = () => commands().filter((c) => c.type === 'setPlaces').at(-1);
    await waitFor(() => expect(lastSetPlaces()?.places).toHaveLength(2));

    expect(commands()[0]).toMatchObject({ type: 'setMyLocation', location: { latitude: 35.1 } });
    expect(lastSetPlaces().places.map((p: { id: string }) => p.id)).toEqual(['a', 'b']);
    const query = Object.fromEntries(new URL(String(fetchMock.mock.calls[0][0])).searchParams);
    expect(query).toMatchObject({ latitude: '35.1', longitude: '129.04', radiusKm: '2', size: '100' });
    expect(screen.getByText('이 지역 140곳 · 가까운 2곳 표시')).toBeTruthy();
  });

  test('마커를 누르면 아래에 장소 칸, 빈 곳을 누르면 닫힌다', async () => {
    fetchMock.mockResolvedValue(searchResult(['a']));
    await render(<MapScreen />);
    await waitFor(() => expect(mockWebProps.onMessage).toBeDefined());
    await fromPage({ type: 'ready', ...region });
    await waitFor(() => expect(screen.getByText('이 지역 1곳')).toBeTruthy());

    await fromPage({ type: 'markerPress', id: 'a' });
    expect(screen.getByTestId('place-a')).toBeTruthy();
    await fromPage({ type: 'mapPress' });
    expect(screen.queryByTestId('place-a')).toBeNull();
  });

  test('유형을 고르면 같은 영역을 그 유형으로 다시 찾고, 조금 움직인 것은 무시한다', async () => {
    fetchMock.mockResolvedValue(searchResult(['a']));
    await render(<MapScreen />);
    await waitFor(() => expect(mockWebProps.onMessage).toBeDefined());
    await fromPage({ type: 'ready', ...region });
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(1));

    await fromPage({ type: 'regionChange', ...region, center: { latitude: 35.1005, longitude: 129.04 } });
    expect(fetchMock).toHaveBeenCalledTimes(1);

    await fireEvent.press(screen.getByLabelText('동물병원'));
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(2));
    expect(Object.fromEntries(new URL(String(fetchMock.mock.calls[1][0])).searchParams)).toMatchObject({
      category: 'HOSPITAL',
      latitude: '35.1',
    });
  });

  test('위치 권한이 없으면 서울 시청으로 열고 안내, 내 위치 점은 보내지 않는다', async () => {
    mockLocation = { coords: { latitude: 37.5665, longitude: 126.978 }, fallbackReason: 'denied' };
    fetchMock.mockResolvedValue(searchResult([]));
    await render(<MapScreen />);
    await waitFor(() => expect(mockWebProps.onMessage).toBeDefined());
    await fromPage({ type: 'ready', ...region });

    expect(screen.getByText(/위치 권한이 없어 서울 시청 근처로/)).toBeTruthy();
    expect(commands().some((c) => c.type === 'setMyLocation')).toBe(false);
  });

  test('지도를 못 불러오면 안내와 다시 시도, 지도 밖 링크는 WebView에서 열지 않는다', async () => {
    await render(<MapScreen />);
    await waitFor(() => expect(mockWebProps.onMessage).toBeDefined());
    await fromPage({ type: 'error', message: 'SDK 실패' });

    expect(screen.getByText(/지도를 불러오지 못했어요/)).toBeTruthy();
    expect(mockWebProps.onShouldStartLoadWithRequest({ url: 'https://petspot.duckdns.org/embed/map?lat=1' })).toBe(true);
    expect(mockWebProps.onShouldStartLoadWithRequest({ url: 'https://map.kakao.com/' })).toBe(false);

    await fireEvent.press(screen.getByText('다시 시도'));
    expect(screen.getByText('지도를 불러오는 중이에요…')).toBeTruthy();
  });
});
