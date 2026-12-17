import Ionicons from '@expo/vector-icons/Ionicons';
import { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Linking, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import type { WebViewMessageEvent } from 'react-native-webview';
import { PlaceCard } from '@/components/PlaceCard';
import { MAP_PAGE_URL } from '@/config';
import { commandScript, mapPageUrl, parseEvent, type EmbedCommand } from '@/map/embedBridge';
import { MapWebView, type MapWebViewHandle } from '@/map/MapWebView';
import { useMapPlaces } from '@/map/useMapPlaces';
import { CATEGORIES } from '@/places/format';
import { fallbackMessage, getCurrentCoords, type LocationResult } from '@/places/location';
import { colors } from '@/theme/colors';

/** 처음 확대 수준 (카카오 1~14, 5 ≈ 동네 몇 km) */
const INITIAL_LEVEL = 5;
const MAP_ORIGIN = new URL(MAP_PAGE_URL).origin;

type WebState = { status: 'loading' } | { status: 'ready' } | { status: 'error'; message: string };

/**
 * 지도 탭 (TSK-APP-005, ADR-019): 웹 `/embed/map`(카카오 지도)을 WebView로 띄운다.
 * 장소 검색은 앱이 한다 — 지도가 영역을 알려 주면 찾아서 마커로 보내고, 마커를 누르면 아래에 장소 칸.
 * 처음 중심은 내 위치(권한 거절·실패면 서울 시청, 이유를 안내).
 */
export default function MapScreen() {
  const webRef = useRef<MapWebViewHandle>(null);
  const [location, setLocation] = useState<LocationResult | null>(null);
  const [web, setWeb] = useState<WebState>({ status: 'loading' });
  const [reloadKey, setReloadKey] = useState(0);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [locating, setLocating] = useState(false);
  const map = useMapPlaces();

  useEffect(() => {
    let cancelled = false;
    getCurrentCoords().then((result) => {
      if (!cancelled) setLocation(result);
    });
    return () => {
      cancelled = true;
    };
  }, []);

  const send = (command: EmbedCommand) => webRef.current?.injectJavaScript(commandScript(command));

  // 찾은 장소를 마커로 (고른 장소가 새 목록에 없으면 풀린다)
  const ready = web.status === 'ready';
  const selected = map.places.find((p) => p.id === selectedId) ?? null;
  useEffect(() => {
    if (!ready) return;
    webRef.current?.injectJavaScript(
      commandScript({
        type: 'setPlaces',
        places: map.places
          .filter((p) => p.latitude != null && p.longitude != null)
          .map((p) => ({ id: p.id, name: p.name, category: p.category, latitude: p.latitude!, longitude: p.longitude! })),
        selectedId: null,
      })
    );
  }, [ready, map.places]);

  const onMessage = (event: WebViewMessageEvent) => {
    const message = parseEvent(event.nativeEvent.data);
    if (!message) return;
    switch (message.type) {
      case 'ready':
        setWeb({ status: 'ready' });
        if (location && !location.fallbackReason) send({ type: 'setMyLocation', location: location.coords });
        map.onRegion(message, true);
        break;
      case 'regionChange':
        map.onRegion(message);
        break;
      case 'markerPress':
        setSelectedId(message.id);
        break;
      case 'mapPress':
        setSelectedId(null);
        break;
      case 'error':
        setWeb({ status: 'error', message: '지도를 불러오지 못했어요. 인터넷 연결을 확인해 주세요.' });
        break;
    }
  };

  const goToMyLocation = async () => {
    if (locating) return;
    setLocating(true);
    const result = await getCurrentCoords();
    setLocation(result);
    setLocating(false);
    send({ type: 'moveTo', center: result.coords, level: INITIAL_LEVEL });
    send({ type: 'setMyLocation', location: result.fallbackReason ? null : result.coords });
  };

  const reload = () => {
    setWeb({ status: 'loading' });
    setSelectedId(null);
    setReloadKey((n) => n + 1);
  };

  const notice = fallbackMessage(location?.fallbackReason ?? null);

  return (
    <View style={styles.container}>
      {location ? (
        <MapWebView
          key={reloadKey}
          ref={webRef}
          source={{ uri: mapPageUrl(MAP_PAGE_URL, location.coords, INITIAL_LEVEL) }}
          onMessage={onMessage}
          onError={() => setWeb({ status: 'error', message: '지도를 불러오지 못했어요. 인터넷 연결을 확인해 주세요.' })}
          onHttpError={() => setWeb({ status: 'error', message: '지도 화면을 열지 못했어요. 잠시 후 다시 시도해 주세요.' })}
          onShouldStartLoadWithRequest={(request: { url: string }) => {
            // 지도 페이지 밖으로 가는 링크(카카오 로고 등)는 기기 브라우저로
            if (request.url.startsWith(MAP_ORIGIN) || request.url === 'about:blank') return true;
            Promise.resolve(Linking.openURL(request.url)).catch(() => {});
            return false;
          }}
          setSupportMultipleWindows={false}
          style={styles.web}
          testID="map-webview"
        />
      ) : null}

      <View style={styles.top} pointerEvents="box-none">
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
          <Chip label="전체" selected={map.category === null} onPress={() => map.setCategory(null)} />
          {CATEGORIES.map((c) => (
            <Chip
              key={c.value}
              label={c.shortLabel}
              selected={map.category === c.value}
              onPress={() => map.setCategory(map.category === c.value ? null : c.value)}
            />
          ))}
        </ScrollView>
        {ready ? (
          <View style={styles.status} accessibilityLiveRegion="polite">
            {map.loading ? <ActivityIndicator size="small" color={colors.amber500} /> : null}
            <Text style={styles.statusText}>
              {map.error
                ? map.error
                : map.total > map.places.length
                  ? `이 지역 ${map.total.toLocaleString('ko-KR')}곳 · 가까운 ${map.places.length}곳 표시`
                  : `이 지역 ${map.total.toLocaleString('ko-KR')}곳`}
            </Text>
            {map.error ? (
              <Pressable onPress={map.retry} accessibilityRole="button" hitSlop={8}>
                <Text style={styles.statusRetry}>다시 시도</Text>
              </Pressable>
            ) : null}
          </View>
        ) : null}
        {notice ? <Text style={styles.notice}>{notice}</Text> : null}
      </View>

      {web.status !== 'ready' ? (
        <View style={styles.overlay}>
          {web.status === 'error' ? (
            <>
              <Text style={styles.errorText}>{web.message}</Text>
              <Pressable onPress={reload} accessibilityRole="button" style={styles.retry}>
                <Text style={styles.retryText}>다시 시도</Text>
              </Pressable>
            </>
          ) : (
            <>
              <ActivityIndicator color={colors.amber500} />
              <Text style={styles.overlayText}>{location ? '지도를 불러오는 중이에요…' : '내 위치를 찾는 중이에요…'}</Text>
            </>
          )}
        </View>
      ) : null}

      {ready ? (
        <View style={styles.bottom} pointerEvents="box-none">
          <Pressable
            onPress={goToMyLocation}
            accessibilityRole="button"
            accessibilityLabel="내 위치로"
            style={styles.locate}
          >
            {locating ? (
              <ActivityIndicator size="small" color={colors.amber500} />
            ) : (
              <Ionicons name="locate" size={22} color={colors.stone700} />
            )}
          </Pressable>
          {selected ? (
            <View style={styles.card}>
              <PlaceCard place={selected} />
            </View>
          ) : null}
        </View>
      ) : null}
    </View>
  );
}

function Chip({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityState={{ selected }}
      accessibilityLabel={label}
      style={[styles.chip, selected && styles.chipSelected]}
    >
      <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{label}</Text>
    </Pressable>
  );
}

const shadow = {
  shadowColor: '#292524',
  shadowOpacity: 0.15,
  shadowRadius: 6,
  shadowOffset: { width: 0, height: 2 },
  elevation: 3,
} as const;

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.cream50 },
  web: { flex: 1 },
  top: { position: 'absolute', top: 0, left: 0, right: 0, paddingTop: 10, gap: 8 },
  chips: { paddingHorizontal: 12, gap: 6 },
  chip: {
    minHeight: 34,
    justifyContent: 'center',
    paddingHorizontal: 12,
    borderRadius: 999,
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.stone200,
    ...shadow,
  },
  chipSelected: { backgroundColor: colors.amber500, borderColor: colors.amber500 },
  chipText: { fontSize: 13, fontWeight: '600', color: colors.stone600 },
  chipTextSelected: { color: colors.white },
  status: {
    alignSelf: 'center',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: 'rgba(255,255,255,0.95)',
    borderRadius: 999,
    paddingHorizontal: 12,
    paddingVertical: 6,
    ...shadow,
  },
  statusText: { fontSize: 12, fontWeight: '600', color: colors.stone700 },
  statusRetry: { fontSize: 12, fontWeight: '800', color: colors.amber600 },
  notice: {
    marginHorizontal: 12,
    fontSize: 12,
    lineHeight: 17,
    color: colors.amber700,
    backgroundColor: colors.amber50,
    borderRadius: 12,
    padding: 8,
    overflow: 'hidden',
  },
  overlay: {
    ...StyleSheet.absoluteFill,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 10,
    padding: 24,
    backgroundColor: colors.cream50,
  },
  overlayText: { fontSize: 13, color: colors.stone500 },
  errorText: { fontSize: 14, color: colors.rose500, textAlign: 'center' },
  retry: { paddingHorizontal: 18, paddingVertical: 10, borderRadius: 12, backgroundColor: colors.amber500 },
  retryText: { color: colors.white, fontWeight: '700' },
  bottom: { position: 'absolute', left: 0, right: 0, bottom: 0, padding: 12, gap: 10 },
  locate: {
    alignSelf: 'flex-end',
    width: 48,
    height: 48,
    borderRadius: 24,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.white,
    ...shadow,
  },
  card: { borderRadius: 20, ...shadow },
});
