<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue';
import { loadKakaoMaps } from '@/utils/kakaoMap';
import { debounce } from '@/utils/debounce';
import { clamp, distanceKm } from '@/utils/geo';
import {
  parseCommand,
  postToApp,
  readInitialView,
  type EmbedCommand,
  type EmbedPlace,
  type LatLng,
} from '@/utils/embedBridge';

/**
 * 앱 지도 탭용 카카오 지도 (TSK-FE-046, ADR-019). 헤더·탭 없이 지도만 채운다.
 * 장소 검색은 앱이 한다 - 이 페이지는 앱이 보낸 장소를 마커로 그리고, 지도 이동·마커 누름을 앱에 알릴 뿐이다
 * (API를 부르지 않고 로그인도 모른다). 메시지 규칙은 utils/embedBridge.ts.
 * 카카오 지도는 콘솔에 등록된 웹 도메인에서만 동작하므로 앱은 이 페이지를 운영 주소로 연다.
 */

/** 주소에 중심이 없을 때 (웹 지도와 같은 서울 시청) */
const DEFAULT_CENTER: LatLng = { latitude: 37.5665, longitude: 126.978 };
const DEFAULT_LEVEL = 5;
/** 보이는 영역을 덮는 반경의 하한·상한 (웹 지도와 같음) */
const MIN_RADIUS_KM = 1;
const MAX_RADIUS_KM = 50;
/** 지도 이동이 끝나고(idle) 앱에 알리기까지 기다리는 시간 */
const REGION_DEBOUNCE_MS = 300;

const status = ref<'loading' | 'ready' | 'error'>('loading');
const errorMessage = ref('');
const mapContainer = ref<HTMLElement | null>(null);

let sdk: any = null;
let map: any = null;
let markers = new Map<string, { marker: any; place: EmbedPlace }>();
let selectedId: string | null = null;
let labelOverlay: any = null;
let myLocationOverlay: any = null;
/** 지도를 다 그리기 전에 온 명령 (다 그린 뒤 차례대로) */
let pending: EmbedCommand[] = [];
let unmounted = false;

const toLatLng = (point: LatLng) => new sdk.LatLng(point.latitude, point.longitude);

/** 지금 보이는 영역: 중심과, 중심~북동쪽 모서리 거리(화면 전체를 덮는 반경) */
function readRegion() {
  const c = map.getCenter();
  const center = { latitude: c.getLat(), longitude: c.getLng() };
  const ne = map.getBounds?.()?.getNorthEast?.();
  const raw = ne ? distanceKm(center, { latitude: ne.getLat(), longitude: ne.getLng() }) : MIN_RADIUS_KM * 5;
  return {
    center,
    radiusKm: Math.round(clamp(raw, MIN_RADIUS_KM, MAX_RADIUS_KM) * 100) / 100,
    level: map.getLevel(),
  };
}

const reportRegion = debounce(() => {
  if (unmounted || !map) return;
  postToApp({ type: 'regionChange', ...readRegion() });
}, REGION_DEBOUNCE_MS);

/** 고른 장소 이름표 (글자는 textContent로만 넣는다) */
function showLabel(entry: { place: EmbedPlace } | undefined) {
  labelOverlay?.setMap(null);
  labelOverlay = null;
  if (!entry) return;
  const label = document.createElement('div');
  label.className = 'embed-map-label';
  label.textContent = entry.place.name;
  labelOverlay = new sdk.CustomOverlay({
    position: toLatLng(entry.place),
    content: label,
    yAnchor: 2.4,
    zIndex: 10,
  });
  labelOverlay.setMap(map);
}

function select(id: string | null) {
  if (selectedId && markers.has(selectedId)) markers.get(selectedId)!.marker.setZIndex(0);
  selectedId = id && markers.has(id) ? id : null;
  if (selectedId) markers.get(selectedId)!.marker.setZIndex(5);
  showLabel(selectedId ? markers.get(selectedId) : undefined);
}

function setPlaces(places: EmbedPlace[], nextSelectedId: string | null) {
  markers.forEach(({ marker }) => marker.setMap(null));
  markers = new Map();
  for (const place of places) {
    if (markers.has(place.id)) continue;
    const marker = new sdk.Marker({ position: toLatLng(place), map, title: place.name });
    sdk.event.addListener(marker, 'click', () => {
      select(place.id);
      postToApp({ type: 'markerPress', id: place.id });
    });
    markers.set(place.id, { marker, place });
  }
  select(nextSelectedId ?? (selectedId && markers.has(selectedId) ? selectedId : null));
}

function setMyLocation(location: LatLng | null) {
  myLocationOverlay?.setMap(null);
  myLocationOverlay = null;
  if (!location) return;
  const dot = document.createElement('div');
  dot.className = 'embed-map-me';
  dot.setAttribute('aria-label', '내 위치');
  myLocationOverlay = new sdk.CustomOverlay({ position: toLatLng(location), content: dot, zIndex: 3 });
  myLocationOverlay.setMap(map);
}

function apply(command: EmbedCommand) {
  switch (command.type) {
    case 'setPlaces':
      setPlaces(command.places, command.selectedId);
      break;
    case 'moveTo':
      if (command.level !== null) map.setLevel(command.level);
      map.setCenter(toLatLng(command.center));
      break;
    case 'setMyLocation':
      setMyLocation(command.location);
      break;
    case 'select':
      select(command.id);
      break;
  }
}

function receive(raw: unknown) {
  const command = parseCommand(raw);
  if (!command) return;
  if (status.value !== 'ready' || !map) {
    pending.push(command);
    return;
  }
  apply(command);
}

/**
 * WebView.postMessage는 안드로이드에서 document, iOS에서 window로 온다.
 * 안드로이드의 document 이벤트는 window까지 올라오므로(bubbles), window에서는 document가 보낸 것을 건너뛴다
 */
const onDocumentMessage = (event: Event) => receive((event as MessageEvent).data);
const onWindowMessage = (event: Event) => {
  if (event.target === document) return;
  receive((event as MessageEvent).data);
};

onMounted(async () => {
  // 검색 결과에 나오지 않게
  const robots = document.createElement('meta');
  robots.name = 'robots';
  robots.content = 'noindex';
  document.head.appendChild(robots);

  window.addEventListener('message', onWindowMessage);
  document.addEventListener('message', onDocumentMessage);
  (window as any).petspotMap = { receive };

  try {
    sdk = await loadKakaoMaps();
  } catch (err: any) {
    if (unmounted) return;
    errorMessage.value = '지도를 불러오지 못했어요. 인터넷 연결을 확인해 주세요.';
    status.value = 'error';
    postToApp({ type: 'error', message: err?.message || 'Kakao Maps SDK를 불러오지 못했습니다.' });
    return;
  }
  if (unmounted || !mapContainer.value) return;

  const initial = readInitialView(window.location.search);
  map = new sdk.Map(mapContainer.value, {
    center: toLatLng(initial.center ?? DEFAULT_CENTER),
    level: initial.level ?? DEFAULT_LEVEL,
  });
  sdk.event.addListener(map, 'idle', reportRegion);
  sdk.event.addListener(map, 'click', () => {
    select(null);
    postToApp({ type: 'mapPress' });
  });

  status.value = 'ready';
  const queued = pending;
  pending = [];
  queued.forEach(apply);
  postToApp({ type: 'ready', ...readRegion() });
});

onUnmounted(() => {
  unmounted = true;
  reportRegion.cancel();
  window.removeEventListener('message', onWindowMessage);
  document.removeEventListener('message', onDocumentMessage);
  delete (window as any).petspotMap;
  markers.forEach(({ marker }) => marker.setMap(null));
  markers = new Map();
  labelOverlay?.setMap(null);
  myLocationOverlay?.setMap(null);
  map = null;
  sdk = null;
});
</script>

<template>
  <div class="relative w-full h-dvh bg-cream-50">
    <div ref="mapContainer" class="absolute inset-0" data-testid="embed-map" aria-label="반려동물 동반 장소 지도"></div>
    <div
      v-if="status === 'loading'"
      class="absolute inset-0 flex items-center justify-center text-sm text-stone-500"
      data-testid="embed-map-loading"
    >
      지도를 불러오는 중이에요…
    </div>
    <div
      v-else-if="status === 'error'"
      class="absolute inset-0 flex items-center justify-center p-6 text-center text-sm text-rose-600"
      role="alert"
      data-testid="embed-map-error"
    >
      {{ errorMessage }}
    </div>
  </div>
</template>

<style>
/* 카카오 CustomOverlay 안에 넣는 요소라 scoped가 아닌 전역 클래스 */
.embed-map-label {
  max-width: 180px;
  padding: 6px 10px;
  border-radius: 9999px;
  background: #ffffff;
  border: 2px solid #f59e0b;
  color: #292524;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  box-shadow: 0 2px 6px rgba(41, 37, 36, 0.2);
}
.embed-map-me {
  width: 16px;
  height: 16px;
  border-radius: 9999px;
  background: #3b82f6;
  border: 3px solid #ffffff;
  box-shadow: 0 0 0 6px rgba(59, 130, 246, 0.25);
}
</style>
