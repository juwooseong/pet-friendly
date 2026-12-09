<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import apiClient from '@/api/apiClient';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import {
  SEOUL_CITY_HALL,
  WALK_GRADE_STYLES,
  INDOOR_SHORTCUTS,
  isIndoorRecommended,
  formatWeatherSummary,
  formatAirSummary,
  type WalkIndex,
} from '@/utils/walkIndex';

/**
 * 홈 "오늘 산책 지수" 카드 (TSK-FE-040).
 * - 위치 권한을 이미 허락했으면 내 위치, 아니면 서울 기준. 처음 화면에서 권한 창을 띄우지 않고 "내 위치로 보기"를 눌렀을 때만 묻는다.
 * - 산책 지수를 받지 못하면(503 등) 카드를 숨긴다. 홈의 다른 내용은 그대로 보인다.
 */
type Point = { latitude: number; longitude: number };

const status = ref<'loading' | 'ready' | 'hidden'>('loading');
const walk = ref<WalkIndex | null>(null);
const usingMyLocation = ref(false);
const locating = ref(false);
const locationNotice = ref('');

const canLocate = typeof navigator !== 'undefined' && 'geolocation' in navigator;

const fetchWalkIndex = async (point: Point): Promise<WalkIndex | null> => {
  try {
    const response = await apiClient.get('/walk-index', { params: { lat: point.latitude, lng: point.longitude } });
    return response.data?.success ? (response.data.data as WalkIndex) : null;
  } catch {
    return null;
  }
};

/** 내 위치로 받지 못하면(국외 좌표 400 등) 서울 기준으로 다시 받는다 */
const load = async (myPoint: Point | null) => {
  if (myPoint) {
    const mine = await fetchWalkIndex(myPoint);
    if (mine) {
      walk.value = mine;
      usingMyLocation.value = true;
      status.value = 'ready';
      return;
    }
    locationNotice.value = '내 위치의 산책 지수를 받지 못해 서울 기준으로 보여 드려요.';
  }
  const seoul = await fetchWalkIndex(SEOUL_CITY_HALL);
  if (seoul) {
    walk.value = seoul;
    usingMyLocation.value = false;
    status.value = 'ready';
  } else if (!walk.value) {
    status.value = 'hidden';
  }
};

const getPosition = (): Promise<Point | null> =>
  new Promise((resolve) => {
    if (!canLocate) {
      resolve(null);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ latitude: position.coords.latitude, longitude: position.coords.longitude }),
      () => resolve(null),
      { timeout: 5000, maximumAge: 10 * 60 * 1000 }
    );
  });

/** 이미 허락한 경우에만 true. Permissions API가 없으면 묻지 않은 것으로 본다 */
const isLocationGranted = async (): Promise<boolean> => {
  try {
    const result = await navigator.permissions?.query({ name: 'geolocation' as PermissionName });
    return result?.state === 'granted';
  } catch {
    return false;
  }
};

const useMyLocation = async () => {
  locating.value = true;
  locationNotice.value = '';
  const point = await getPosition();
  if (point) {
    await load(point);
  } else {
    locationNotice.value = '위치를 확인하지 못해 서울 기준으로 보여 드려요.';
  }
  locating.value = false;
};

onMounted(async () => {
  const point = canLocate && (await isLocationGranted()) ? await getPosition() : null;
  await load(point);
});

const style = computed(() => (walk.value ? WALK_GRADE_STYLES[walk.value.grade] : null));
const weatherSummary = computed(() => formatWeatherSummary(walk.value?.weather ?? null));
const airSummary = computed(() => formatAirSummary(walk.value?.air ?? null));
const reasons = computed(() => (walk.value?.reasons ?? []).slice(0, 2));
const showIndoor = computed(() => (walk.value ? isIndoorRecommended(walk.value.grade) : false));
const partialNotice = computed(() => {
  if (!walk.value?.partial) return '';
  return walk.value.weather ? '미세먼지 정보를 받지 못해 날씨로만 계산했어요.' : '날씨 정보를 받지 못해 미세먼지로만 계산했어요.';
});
</script>

<template>
  <section
    v-if="status === 'loading'"
    class="h-36 bg-white border border-amber-100 rounded-2xl animate-pulse motion-reduce:animate-none"
    aria-busy="true"
    aria-label="오늘 산책 지수를 불러오는 중"
    data-testid="walk-index-loading"
  ></section>

  <!-- 시안: docs/1-product/designs/walk-forecast (홈 첫 화면 그림 밑 작은 카드). 넓은 화면은 캐릭터·말풍선 | 날씨·이유·바로가기 두 칸 -->
  <section
    v-else-if="status === 'ready' && walk && style"
    class="bg-white border border-amber-100 rounded-2xl px-4 py-4 sm:px-5 space-y-3"
    aria-labelledby="walk-index-title"
    data-testid="walk-index-card"
  >
    <div class="flex flex-wrap items-center gap-x-2.5 gap-y-1">
      <h2 id="walk-index-title" class="font-bold text-stone-800">오늘 산책 지수</h2>
      <span :class="['text-xs font-bold px-2.5 py-0.5 rounded-full border', style.badgeClass]" data-testid="walk-index-grade">
        {{ walk.gradeLabel }} · {{ walk.score }}점
      </span>
      <span class="text-xs text-stone-500" data-testid="walk-index-area">
        {{ usingMyLocation ? '내 위치 기준' : '서울 기준' }}
      </span>
      <button
        v-if="canLocate && !usingMyLocation"
        type="button"
        class="ml-auto text-xs font-medium text-amber-700 hover:underline py-2 -my-2 disabled:opacity-50"
        :disabled="locating"
        data-testid="walk-index-locate"
        @click="useMyLocation"
      >
        <i class="ri-map-pin-line" aria-hidden="true"></i>
        {{ locating ? '위치 확인 중...' : '내 위치로 보기' }}
      </button>
    </div>

    <div class="grid gap-3 md:gap-5 md:grid-cols-[340px_minmax(0,1fr)] md:items-center">
      <div class="flex items-end gap-3">
        <CharacterIllust :pose="style.pose" size="sm" class="shrink-0" />
        <p
          :class="['flex-1 min-w-0 rounded-2xl rounded-bl-sm px-3.5 py-2.5 text-sm leading-relaxed font-medium text-stone-800', style.bubbleClass]"
          data-testid="walk-index-message"
        >
          {{ walk.message }}
        </p>
      </div>

      <div class="space-y-2 md:border-l md:border-stone-100 md:pl-5">
        <p v-if="weatherSummary || airSummary" class="text-sm text-stone-600">
          {{ [weatherSummary, airSummary].filter(Boolean).join(' · ') }}
        </p>
        <ul v-if="reasons.length" class="flex flex-wrap gap-1.5" data-testid="walk-index-reasons">
          <li v-for="reason in reasons" :key="reason" class="text-xs font-medium text-amber-800 bg-amber-50 px-2.5 py-1 rounded-full">
            {{ reason }}
          </li>
        </ul>
        <p v-if="partialNotice" class="text-xs text-stone-500" data-testid="walk-index-partial">{{ partialNotice }}</p>

        <div v-if="showIndoor" class="flex flex-wrap items-center gap-1.5" data-testid="walk-index-indoor">
          <span class="text-xs font-bold text-orange-700 mr-1">오늘은 실내에서 함께 있어요</span>
          <router-link
            v-for="item in INDOOR_SHORTCUTS"
            :key="item.category"
            :to="{ path: '/search', query: { category: item.category } }"
            class="text-xs font-medium text-mint-700 bg-mint-50 border border-mint-200 px-2.5 py-1 rounded-full hover:bg-mint-100"
          >
            {{ item.label }}
          </router-link>
        </div>
      </div>
    </div>

    <p class="text-[11px] text-stone-500">
      <span v-if="locationNotice" role="status">{{ locationNotice }} </span>
      정보 출처: 기상청 · 에어코리아 (실시간 관측, 확정되지 않은 자료)
    </p>
  </section>
</template>
