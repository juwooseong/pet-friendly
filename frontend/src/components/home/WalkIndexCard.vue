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
    class="h-36 bg-white border border-amber-100 rounded-3xl md:rounded-[20px] animate-pulse motion-reduce:animate-none"
    aria-busy="true"
    aria-label="산책 예보를 불러오는 중"
    data-testid="walk-index-loading"
  ></section>

  <!-- 시안: docs/1-product/designs/walk-forecast — 768px 미만은 Main(세로 한 줄), 이상은 DeskHome(가로 칸) -->
  <section
    v-else-if="status === 'ready' && day"
    class="bg-white border border-amber-100 rounded-3xl md:rounded-[20px] p-[18px] md:px-5 md:py-4 space-y-3.5 md:space-y-3"
    aria-labelledby="walk-index-title"
    data-testid="walk-index-card"
  >
    <div class="flex flex-wrap items-center gap-x-2.5 gap-y-1">
      <h2 id="walk-index-title" class="text-[17px] md:text-base font-extrabold text-stone-800">콩이의 산책 예보</h2>
      <span
        :class="['hidden md:inline text-xs font-extrabold px-2.5 py-0.5 rounded-full border', day.style.badgeClass]"
        data-testid="walk-index-grade"
      >
        {{ day.gradeLabel }} · {{ day.score }}점
      </span>
      <span class="hidden md:inline text-xs text-stone-600" data-testid="walk-index-date">{{ day.name }} · {{ day.longDate }}</span>
      <div class="ml-auto flex items-center gap-3">
        <button
          v-if="canLocate && !usingMyLocation"
          type="button"
          class="inline-flex items-center gap-1 min-h-[44px] md:min-h-[36px] text-xs font-medium text-amber-700 hover:underline disabled:opacity-50"
          :disabled="locating"
          data-testid="walk-index-locate"
          @click="useMyLocation"
        >
          <i class="ri-map-pin-line" aria-hidden="true"></i>
          <span data-testid="walk-index-area">서울 기준</span>
          · {{ locating ? '위치 확인 중...' : '내 위치로' }}
        </button>
        <span v-else class="inline-flex items-center gap-1 min-h-[44px] md:min-h-[36px] text-xs text-stone-600">
          <i class="ri-map-pin-line" aria-hidden="true"></i>
          <span data-testid="walk-index-area">{{ usingMyLocation ? '내 위치 기준' : '서울 기준' }}</span>
        </span>
        <router-link
          to="/walk"
          class="hidden md:inline-flex items-center min-h-[36px] text-sm font-bold text-stone-800 hover:text-amber-700"
          data-testid="walk-index-forecast-link"
        >
          자세히 →
        </router-link>
      </div>
    </div>

    <div class="grid gap-3.5 md:gap-5 md:grid-cols-2 lg:grid-cols-[340px_minmax(0,1fr)_264px] md:items-center">
      <div class="space-y-3.5">
        <div class="flex items-end gap-3 md:gap-2.5">
          <button
            type="button"
            class="shrink-0 w-24 md:w-[72px] flex items-end justify-center"
            aria-label="콩이에게 말 걸기"
            data-testid="walk-index-character"
            @click="nextLine"
          >
            <CharacterIllust :pose="day.style.pose" size="md" class="md:h-[72px]" />
          </button>
          <p
            :class="['flex-1 min-w-0 rounded-[18px] rounded-bl-sm md:rounded-2xl md:rounded-bl-sm px-3.5 py-3 md:px-3 md:py-2.5 text-sm leading-relaxed font-medium text-stone-800', day.style.bubbleClass]"
            aria-live="polite"
            data-testid="walk-index-message"
          >
            {{ line }}
          </p>
        </div>
        <div class="md:hidden flex flex-wrap items-center gap-2" data-testid="walk-index-grade-mobile">
          <span :class="['text-[13px] font-extrabold px-3 py-1 rounded-full border', day.style.badgeClass]">
            {{ day.gradeLabel }} · {{ day.score }}점
          </span>
          <span class="text-xs text-stone-600">{{ day.name }} · {{ day.longDate }}</span>
        </div>
      </div>

      <div class="space-y-3.5 md:space-y-2 md:border-l lg:border-r md:border-stone-100 md:px-5">
        <dl class="grid grid-cols-3 gap-2 md:flex md:flex-wrap md:gap-x-4 md:gap-y-1" data-testid="walk-index-facts">
          <div class="bg-stone-50 rounded-[14px] p-2.5 flex flex-col gap-0.5 md:bg-transparent md:rounded-none md:p-0 md:flex-row md:items-baseline md:gap-1">
            <dt class="text-[11px] md:text-[13px] text-stone-600">기온</dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.temp || '-' }}</dd>
          </div>
          <div class="bg-stone-50 rounded-[14px] p-2.5 flex flex-col gap-0.5 md:bg-transparent md:rounded-none md:p-0 md:flex-row md:items-baseline md:gap-1">
            <dt class="text-[11px] md:text-[13px] text-stone-600">비<span class="md:hidden"> 소식</span></dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.rain || '-' }}</dd>
          </div>
          <div class="bg-stone-50 rounded-[14px] p-2.5 flex flex-col gap-0.5 md:bg-transparent md:rounded-none md:p-0 md:flex-row md:items-baseline md:gap-1">
            <dt class="text-[11px] md:text-[13px] text-stone-600">미세먼지</dt>
            <dd class="text-[15px] font-bold text-stone-800">{{ day.dust || '정보 없음' }}</dd>
          </div>
        </dl>

        <div class="flex flex-col gap-3.5 md:flex-row md:flex-wrap md:items-center md:gap-1.5">
          <p
            v-if="day.best"
            class="flex items-center gap-2 md:gap-1 text-[13px] md:text-xs font-bold text-mint-700 bg-mint-50 rounded-[14px] md:rounded-full px-3 py-2.5 md:px-2.5 md:py-1"
            data-testid="walk-index-best"
          >
            <i class="ri-time-line text-lg md:text-sm leading-none" aria-hidden="true"></i>좋은 시간 {{ day.best }}
          </p>
          <div v-if="day.prep.length" class="flex flex-col gap-1.5 md:contents">
            <span class="md:hidden text-xs font-medium text-stone-600">산책 준비물</span>
            <ul class="flex flex-wrap gap-1.5" data-testid="walk-index-prep">
              <li v-for="item in day.prep" :key="item" class="text-xs font-medium text-amber-800 bg-amber-50 px-2.5 py-1.5 md:py-1 rounded-full">
                {{ item }}
              </li>
            </ul>
          </div>
        </div>

        <div
          v-if="showIndoor"
          class="flex flex-col gap-2 border-t border-dashed border-stone-200 pt-3 md:flex-row md:flex-wrap md:items-center md:gap-1.5 md:border-0 md:pt-0"
          data-testid="walk-index-indoor"
        >
          <span class="text-[13px] md:text-xs font-bold text-orange-700">
            <span class="md:hidden">{{ day.topic }} 실내에서 함께 있어요</span>
            <span class="hidden md:inline">실내에서 함께:</span>
          </span>
          <div class="flex flex-wrap gap-1.5">
            <router-link
              v-for="item in INDOOR_SHORTCUTS"
              :key="item.category"
              :to="{ path: '/search', query: { category: item.category } }"
              class="text-xs font-medium text-mint-700 bg-mint-50 border border-mint-200 px-3 py-2 md:px-2.5 md:py-1 rounded-full hover:bg-mint-100"
            >
              {{ item.label }}
            </router-link>
          </div>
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
            'min-h-[76px] rounded-2xl md:rounded-[14px] flex flex-col items-center justify-center gap-0.5 px-1 py-2 md:py-1.5 transition',
            i === selected ? 'bg-cream-50 border-2 border-amber-600' : 'bg-white border border-stone-200 hover:border-amber-300',
          ]"
          data-testid="walk-index-day"
          @click="selected = i"
        >
          <span class="text-xs font-bold text-stone-800">{{ d.name }}</span>
          <i :class="[d.icon, d.iconColor, 'text-[22px] md:text-xl leading-none']" aria-hidden="true"></i>
          <span :class="['text-[11px] font-bold px-2 py-px rounded-full border', d.style.badgeClass]">{{ d.gradeLabel }}</span>
        </button>
      </div>
    </div>

    <div class="flex flex-col items-end gap-1 md:block">
      <router-link
        to="/walk"
        class="md:hidden inline-flex items-center min-h-[44px] -mt-2 text-[13px] font-bold text-stone-800 hover:text-amber-700"
        data-testid="walk-index-forecast-link-mobile"
      >
        산책 예보 자세히 →
      </router-link>
      <p class="self-start text-[11px] text-stone-500">
        <span v-if="locationNotice" role="status">{{ locationNotice }} </span>
        정보 출처: 기상청 단기예보 · 에어코리아 미세먼지 예보 (예보는 바뀔 수 있어요)
      </p>
    </div>
  </section>
</template>
