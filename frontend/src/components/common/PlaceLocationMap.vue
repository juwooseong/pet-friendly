<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue';
import { loadKakaoMaps } from '@/utils/kakaoMap';
import PlaceImage from '@/components/common/PlaceImage.vue';

/**
 * 사진 없는 장소의 위치 그림 (TSK-FE-035). 상세 화면 사진 칸에 카카오 정적 지도(StaticMap)를 그린다.
 *
 * - 정적 지도는 만들 때의 상자 크기로 그림을 요청하므로, 그리는 동안에도 상자를 숨기지(display: none) 않고 가리기만 한다.
 * - 지도를 그리는 동안이나 실패하면(키 없음·네트워크·지도 이미지 오류) 기존 캐릭터 그림("사진 준비 중")을 보여 준다.
 * - 정적 지도는 그림 한 장이라 움직이는 지도보다 가볍고, 누르면 카카오맵에서 위치가 열린다.
 * - 목록 카드는 지도를 여러 장 부르면 무거워 캐릭터 그림을 그대로 쓴다.
 */
const props = defineProps<{
  latitude: number;
  longitude: number;
  name: string;
  category?: string | null;
}>();

const container = ref<HTMLDivElement | null>(null);
const state = ref<'loading' | 'ready' | 'failed'>('loading');
let disposed = false;

onMounted(async () => {
  try {
    const maps = await loadKakaoMaps();
    if (disposed || !container.value) return;
    const position = new maps.LatLng(props.latitude, props.longitude);
    new maps.StaticMap(container.value, { center: position, level: 4, marker: { position } });
    const img = container.value.querySelector('img');
    if (img) {
      img.alt = `${props.name} 위치 지도`;
      img.addEventListener('error', () => {
        state.value = 'failed';
      });
    }
    state.value = 'ready';
  } catch {
    if (!disposed) state.value = 'failed';
  }
});

onBeforeUnmount(() => {
  disposed = true;
});
</script>

<template>
  <div class="relative w-full h-full" data-testid="place-location-map" :data-state="state">
    <div
      ref="container"
      :class="{ invisible: state !== 'ready' }"
      class="absolute inset-0 [&_a]:block [&_a]:w-full [&_a]:h-full [&_img]:w-full [&_img]:h-full [&_img]:object-cover"
      data-testid="place-location-map-canvas"
    ></div>
    <span
      v-if="state === 'ready'"
      class="pointer-events-none absolute left-3 top-3 inline-flex items-center gap-1 rounded-full bg-white/90 px-2.5 py-1 text-xs font-semibold text-stone-600 shadow-sm"
      data-testid="place-location-map-badge"
    >
      <i class="ri-map-pin-2-line text-mint-600" aria-hidden="true"></i>
      사진 대신 위치를 보여 드려요
    </span>
    <div v-if="state !== 'ready'" class="absolute inset-0">
      <PlaceImage :alt="name" :category="category" />
    </div>
  </div>
</template>
