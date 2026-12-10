<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue';
import apiClient from '@/api/apiClient';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import { SEOUL_CITY_HALL, WALK_GRADE_STYLES, INDOOR_SHORTCUTS, isIndoorRecommended } from '@/utils/walkIndex';
import {
  dayName,
  dayTopic,
  formatLongDate,
  formatHourRange,
  formatTempRange,
  formatRainChance,
  weatherIcon,
  WEATHER_ICON_COLORS,
  type WalkForecast,
} from '@/utils/walkForecast';
import { canLocate as canLocateFn, getPosition, getGrantedPosition, type Point } from '@/utils/walkLocation';

/**
 * 홈 "콩이의 산책 예보" 카드 (TSK-FE-040, 예보는 TSK-BE-043).
 * 시안: docs/1-product/designs/walk-forecast (DeskHome) — 첫 화면 그림 밑 작은 카드.
 * 넓은 화면은 캐릭터·말풍선 | 그날 정보 | 오늘·내일·모레 고르기 세 칸.
 * - 위치 권한을 이미 허락했으면 내 위치, 아니면 서울 기준. 처음 화면에서 권한 창을 띄우지 않는다.
 * - 예보를 받지 못하면(503 등) 카드를 숨긴다. 홈의 다른 내용은 그대로 보인다.
 * - 캐릭터를 누르면 그날의 다른 말(이유)을 한다.
 */

const status = ref<'loading' | 'ready' | 'hidden'>('loading');
const forecast = ref<WalkForecast | null>(null);
const selected = ref(0);
const lineIndex = ref(0);
const usingMyLocation = ref(false);
const locating = ref(false);
const locationNotice = ref('');

const canLocate = canLocateFn();

const fetchForecast = async (point: Point): Promise<WalkForecast | null> => {
  try {
    const response = await apiClient.get('/walk-forecast', { params: { lat: point.latitude, lng: point.longitude } });
    const data = response.data?.success ? (response.data.data as WalkForecast) : null;
    return data && Array.isArray(data.days) && data.days.length ? data : null;
  } catch {
    return null;
  }
};

/** 내 위치로 받지 못하면(국외 좌표 400 등) 서울 기준으로 다시 받는다 */
const load = async (myPoint: Point | null) => {
  if (myPoint) {
    const mine = await fetchForecast(myPoint);
    if (mine) {
      forecast.value = mine;
      usingMyLocation.value = true;
      status.value = 'ready';
      return;
    }
    locationNotice.value = '내 위치의 예보를 받지 못해 서울 기준으로 보여 드려요.';
  }
  const seoul = await fetchForecast(SEOUL_CITY_HALL);
  if (seoul) {
    forecast.value = seoul;
    usingMyLocation.value = false;
    status.value = 'ready';
  } else if (!forecast.value) {
    status.value = 'hidden';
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
  await load(await getGrantedPosition());
});

const days = computed(() =>
  (forecast.value?.days ?? []).map((d, i) => {
    const icon = weatherIcon(d);
    return {
      ...d,
      name: dayName(i),
      topic: dayTopic(i),
      longDate: formatLongDate(d.date),
      temp: formatTempRange(d),
      rain: formatRainChance(d),
      dust: d.air?.gradeLabel ?? '',
      best: d.bestTime ? formatHourRange(d.bestTime.startHour, d.bestTime.endHour) : '',
      icon,
      iconColor: WEATHER_ICON_COLORS[icon] ?? 'text-stone-500',
      style: WALK_GRADE_STYLES[d.grade],
    };
  })
);
const day = computed(() => days.value[Math.min(selected.value, days.value.length - 1)] ?? null);

/** 말풍선: 첫 말은 등급 안내 + 좋은 시간, 캐릭터를 누르면 이유를 차례로 */
const lines = computed(() => {
  if (!day.value) return [];
  const first = `${day.value.topic} ${day.value.message}`;
  return [day.value.best ? `${first} ${day.value.best}에 나가요!` : first, ...day.value.reasons];
});
const line = computed(() => lines.value[lineIndex.value % Math.max(lines.value.length, 1)] ?? '');
const nextLine = () => {
  lineIndex.value += 1;
};
watch(selected, () => {
  lineIndex.value = 0;
});

const showIndoor = computed(() => (day.value ? isIndoorRecommended(day.value.grade) : false));
</script>

<template>
  <section
    v-if="status === 'loading'"
    class="h-36 bg-white border border-amber-100 rounded-2xl animate-pulse motion-reduce:animate-none"
    aria-busy="true"
    aria-label="산책 예보를 불러오는 중"
    data-testid="walk-index-loading"
  ></section>

  <section
    v-else-if="status === 'ready' && day"
    class="bg-white border border-amber-100 rounded-2xl px-4 py-4 sm:px-5 space-y-3"
    aria-labelledby="walk-index-title"
    data-testid="walk-index-card"
  >
    <div class="flex flex-wrap items-center gap-x-2.5 gap-y-1">
      <h2 id="walk-index-title" class="font-extrabold text-stone-800">콩이의 산책 예보</h2>
      <span :class="['text-xs font-extrabold px-2.5 py-0.5 rounded-full border', day.style.badgeClass]" data-testid="walk-index-grade">
        {{ day.gradeLabel }} · {{ day.score }}점
      </span>
      <span class="text-xs text-stone-600" data-testid="walk-index-date">{{ day.name }} · {{ day.longDate }}</span>
      <div class="ml-auto flex items-center gap-3">
        <button
          v-if="canLocate && !usingMyLocation"
          type="button"
          class="inline-flex items-center gap-1 min-h-[36px] text-xs font-medium text-amber-700 hover:underline disabled:opacity-50"
          :disabled="locating"
          data-testid="walk-index-locate"
          @click="useMyLocation"
        >
          <i class="ri-map-pin-line" aria-hidden="true"></i>
          <span data-testid="walk-index-area">서울 기준</span>
          · {{ locating ? '위치 확인 중...' : '내 위치로' }}
        </button>
        <span v-else class="inline-flex items-center gap-1 text-xs text-stone-600">
          <i class="ri-map-pin-line" aria-hidden="true"></i>
          <span data-testid="walk-index-area">{{ usingMyLocation ? '내 위치 기준' : '서울 기준' }}</span>
        </span>
        <router-link
          to="/walk"
          class="inline-flex items-center min-h-[36px] text-xs sm:text-sm font-bold text-stone-800 hover:text-amber-700"
          data-testid="walk-index-forecast-link"
        >
          자세히 →
        </router-link>
      </div>
    </div>

    <div class="grid gap-3 md:gap-5 md:grid-cols-2 lg:grid-cols-[340px_minmax(0,1fr)_264px] md:items-center">
      <div class="flex items-end gap-2.5">
        <button
          type="button"
          class="shrink-0 w-[72px] flex items-end justify-center"
          aria-label="콩이에게 말 걸기"
          data-testid="walk-index-character"
          @click="nextLine"
        >
          <CharacterIllust :pose="day.style.pose" size="sm" />
        </button>
        <p
          :class="['flex-1 min-w-0 rounded-2xl rounded-bl-sm px-3 py-2.5 text-sm leading-relaxed font-medium text-stone-800', day.style.bubbleClass]"
          aria-live="polite"
          data-testid="walk-index-message"
        >
          {{ line }}
        </p>
      </div>

      <div class="space-y-2 md:border-l lg:border-r md:border-stone-100 md:px-5">
        <dl class="flex flex-wrap gap-x-4 gap-y-1 text-[13px] text-stone-600" data-testid="walk-index-facts">
          <div v-if="day.temp" class="flex items-baseline gap-1">
            <dt>기온</dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.temp }}</dd>
          </div>
          <div v-if="day.rain" class="flex items-baseline gap-1">
            <dt>비</dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.rain }}</dd>
          </div>
          <div class="flex items-baseline gap-1">
            <dt>미세먼지</dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.dust || '정보 없음' }}</dd>
          </div>
        </dl>
        <ul class="flex flex-wrap items-center gap-1.5" data-testid="walk-index-prep">
          <li v-if="day.best" class="inline-flex items-center gap-1 text-xs font-bold text-mint-700 bg-mint-50 px-2.5 py-1 rounded-full">
            <i class="ri-time-line" aria-hidden="true"></i>좋은 시간 {{ day.best }}
          </li>
          <li v-for="item in day.prep" :key="item" class="text-xs font-medium text-amber-800 bg-amber-50 px-2.5 py-1 rounded-full">
            {{ item }}
          </li>
        </ul>
        <div v-if="showIndoor" class="flex flex-wrap items-center gap-1.5" data-testid="walk-index-indoor">
          <span class="text-xs font-bold text-orange-700">실내에서 함께:</span>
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

      <div class="grid grid-cols-3 gap-2 md:col-span-2 lg:col-span-1" role="tablist" aria-label="날짜 고르기">
        <button
          v-for="(d, i) in days"
          :key="d.date"
          type="button"
          role="tab"
          :aria-selected="i === selected"
          :class="[
            'min-h-[76px] rounded-2xl flex flex-col items-center justify-center gap-0.5 px-1 py-1.5 transition',
            i === selected ? 'bg-cream-50 border-2 border-amber-600' : 'bg-white border border-stone-200 hover:border-amber-300',
          ]"
          data-testid="walk-index-day"
          @click="selected = i"
        >
          <span class="text-xs font-bold text-stone-800">{{ d.name }}</span>
          <i :class="[d.icon, d.iconColor, 'text-xl leading-none']" aria-hidden="true"></i>
          <span :class="['text-[11px] font-bold px-2 py-px rounded-full border', d.style.badgeClass]">{{ d.gradeLabel }}</span>
        </button>
      </div>
    </div>

    <p class="text-[11px] text-stone-500">
      <span v-if="locationNotice" role="status">{{ locationNotice }} </span>
      정보 출처: 기상청 단기예보 · 에어코리아 미세먼지 예보 (예보는 바뀔 수 있어요)
    </p>
  </section>
</template>
