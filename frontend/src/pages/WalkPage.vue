<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import apiClient from '@/api/apiClient';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import { SEOUL_CITY_HALL, WALK_GRADE_STYLES, INDOOR_SHORTCUTS, isIndoorRecommended } from '@/utils/walkIndex';
import {
  dayName,
  dayTopic,
  formatShortDate,
  formatHourRange,
  formatTempRange,
  pickBarHours,
  isInBestTime,
  weatherIcon,
  type WalkForecast,
} from '@/utils/walkForecast';
import { canLocate as canLocateFn, getPosition, getGrantedPosition, type Point } from '@/utils/walkLocation';

/**
 * 산책 예보 화면 /walk (TSK-FE-041). 시안: docs/1-product/designs/walk-forecast (Walk·DeskWalk).
 * - 위치는 홈 카드와 같다: 이미 허락했으면 내 위치, 아니면 서울. 내 위치로 받지 못하면 서울로 다시 받는다.
 * - 넓은 화면(lg)은 왼쪽 본문 + 오른쪽 360px 옆칸.
 */
const status = ref<'loading' | 'ready' | 'error'>('loading');
const forecast = ref<WalkForecast | null>(null);
const selected = ref(0);
const usingMyLocation = ref(false);
const locating = ref(false);
const locationNotice = ref('');
const canLocate = canLocateFn();

const GRADE_BAR: Record<string, { strong: string; light: string }> = {
  GOOD: { strong: 'bg-mint-500', light: 'bg-mint-200' },
  NORMAL: { strong: 'bg-amber-500', light: 'bg-amber-200' },
  BAD: { strong: 'bg-orange-600', light: 'bg-orange-200' },
  VERY_BAD: { strong: 'bg-red-600', light: 'bg-red-200' },
};

const fetchForecast = async (point: Point): Promise<WalkForecast | null> => {
  try {
    const response = await apiClient.get('/walk-forecast', { params: { lat: point.latitude, lng: point.longitude } });
    const data = response.data?.success ? (response.data.data as WalkForecast) : null;
    return data && Array.isArray(data.days) && data.days.length ? data : null;
  } catch {
    return null;
  }
};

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
    status.value = 'error';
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

const retry = async () => {
  status.value = 'loading';
  await load(null);
};

onMounted(async () => {
  await load(await getGrantedPosition());
});

const days = computed(() =>
  (forecast.value?.days ?? []).map((day, i) => ({
    ...day,
    name: dayName(i),
    topic: dayTopic(i),
    shortDate: formatShortDate(day.date),
    temp: formatTempRange(day),
    icon: weatherIcon(day),
    style: WALK_GRADE_STYLES[day.grade],
  }))
);
const day = computed(() => days.value[Math.min(selected.value, days.value.length - 1)] ?? null);
const bestLabel = computed(() =>
  day.value?.bestTime ? formatHourRange(day.value.bestTime.startHour, day.value.bestTime.endHour) : ''
);
const bubble = computed(() => {
  if (!day.value) return '';
  const line = `${day.value.topic} ${day.value.message}`;
  return bestLabel.value ? `${line} ${bestLabel.value}에 나가요!` : line;
});
const bars = computed(() =>
  day.value
    ? pickBarHours(day.value.hours).map((h) => ({
        ...h,
        label: `${h.hour}시`,
        best: isInBestTime(h.hour, day.value!.bestTime),
        height: `${Math.max(8, h.score)}%`,
        color: isInBestTime(h.hour, day.value!.bestTime) ? GRADE_BAR[h.grade].strong : GRADE_BAR[h.grade].light,
      }))
    : []
);
const indoor = computed(() => (day.value ? isIndoorRecommended(day.value.grade) : false));
const areaLabel = computed(() => {
  const base = usingMyLocation.value ? '내 위치 기준' : '서울 기준';
  return forecast.value?.airRegion ? `${base} · 미세먼지 ${forecast.value.airRegion} 권역` : base;
});
</script>

<template>
  <div class="space-y-5">
    <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
      <router-link
        to="/"
        aria-label="홈으로"
        class="w-11 h-11 -ml-3 flex items-center justify-center rounded-full text-stone-700 hover:bg-stone-100"
      >
        <i class="ri-arrow-left-s-line text-2xl" aria-hidden="true"></i>
      </router-link>
      <h1 class="text-xl sm:text-2xl font-extrabold text-stone-800">산책 예보</h1>
      <span class="text-xs sm:text-sm text-stone-500 ml-1" data-testid="walk-area">{{ areaLabel }}</span>
      <button
        v-if="canLocate && !usingMyLocation && status !== 'loading'"
        type="button"
        class="ml-auto text-sm font-medium text-amber-700 hover:underline min-h-[44px] disabled:opacity-50"
        :disabled="locating"
        data-testid="walk-locate"
        @click="useMyLocation"
      >
        <i class="ri-map-pin-line" aria-hidden="true"></i>
        {{ locating ? '위치 확인 중...' : '내 위치로 보기' }}
      </button>
      <p v-if="locationNotice" class="w-full text-xs text-stone-500" role="status">{{ locationNotice }}</p>
    </div>

    <div
      v-if="status === 'loading'"
      class="h-64 bg-white border border-amber-100 rounded-3xl animate-pulse motion-reduce:animate-none"
      aria-busy="true"
      aria-label="산책 예보를 불러오는 중"
      data-testid="walk-loading"
    ></div>

    <div
      v-else-if="status === 'error'"
      class="bg-white border border-amber-100 rounded-3xl p-8 flex flex-col items-center gap-3 text-center"
      data-testid="walk-error"
    >
      <CharacterIllust pose="nabi-memo" size="md" />
      <p class="font-bold text-stone-800">지금은 산책 예보를 불러올 수 없어요.</p>
      <p class="text-sm text-stone-500">기상청 예보를 받지 못했어요. 잠시 뒤 다시 시도해 주세요.</p>
      <button type="button" class="mt-1 px-4 py-2.5 rounded-xl bg-amber-500 text-white font-bold hover:bg-amber-600" @click="retry">
        다시 불러오기
      </button>
    </div>

    <div v-else-if="day" class="grid gap-5 lg:grid-cols-[minmax(0,1fr)_360px] lg:items-start">
      <div class="space-y-5 min-w-0">
        <section
          class="bg-linear-to-b lg:bg-linear-to-r from-sky-50 to-white border border-sky-100 rounded-3xl p-5 lg:px-8 flex flex-col lg:flex-row items-center gap-3 lg:gap-7 text-center lg:text-left"
          aria-labelledby="walk-hero"
        >
          <CharacterIllust :pose="day.style.pose" size="lg" class="shrink-0" />
          <div class="flex flex-col items-center lg:items-start gap-3 min-w-0">
            <span id="walk-hero" class="text-xs sm:text-sm font-bold text-sky-700">
              콩이의 산책 예보 · {{ day.name }} {{ day.shortDate }}
            </span>
            <p
              :class="['text-base lg:text-lg font-bold leading-relaxed text-stone-800 rounded-2xl lg:rounded-bl-sm px-4 py-3 shadow-sm', day.style.bubbleClass]"
              data-testid="walk-bubble"
            >
              {{ bubble }}
            </p>
            <div class="flex flex-wrap items-center justify-center lg:justify-start gap-x-3 gap-y-1">
              <span :class="['text-sm font-extrabold px-3 py-0.5 rounded-full border', day.style.badgeClass]" data-testid="walk-grade">
                {{ day.gradeLabel }} · {{ day.score }}점
              </span>
              <span class="text-sm text-stone-600">
                {{ day.temp }}<template v-if="day.maxPrecipitationProbability != null"> · 강수확률 {{ day.maxPrecipitationProbability }}%</template>
                <template v-if="day.air"> · 미세먼지 {{ day.air.gradeLabel }}</template>
              </span>
            </div>
            <ul v-if="day.reasons.length" class="flex flex-wrap justify-center lg:justify-start gap-1.5">
              <li v-for="reason in day.reasons" :key="reason" class="text-xs text-stone-600 bg-white border border-stone-100 px-2.5 py-1 rounded-full">
                {{ reason }}
              </li>
            </ul>
          </div>
        </section>

        <section class="space-y-2.5" aria-labelledby="walk-days-title">
          <h2 id="walk-days-title" class="font-extrabold text-stone-800">날짜별 예보</h2>
          <div class="grid grid-cols-3 gap-2 lg:gap-3" role="tablist" aria-label="날짜 고르기">
            <button
              v-for="(d, i) in days"
              :key="d.date"
              type="button"
              role="tab"
              :aria-selected="i === selected"
              :class="[
                'rounded-2xl p-3 lg:p-4 flex flex-col lg:flex-row items-center gap-1.5 lg:gap-3.5 text-center lg:text-left transition',
                i === selected ? 'bg-cream-50 border-2 border-amber-600' : 'bg-white border border-stone-200 hover:border-amber-300',
              ]"
              data-testid="walk-day"
              @click="selected = i"
            >
              <CharacterIllust :pose="d.style.pose" size="xs" class="shrink-0 lg:h-[72px]" />
              <span class="flex flex-col items-center lg:items-start gap-1 min-w-0">
                <span class="flex items-baseline gap-1.5">
                  <span :class="['font-extrabold', i === selected ? 'text-amber-700' : 'text-stone-800']">{{ d.name }}</span>
                  <span class="text-[11px] text-stone-500">{{ d.shortDate }}</span>
                </span>
                <span :class="['text-[11px] font-extrabold px-2 py-px rounded-full border', d.style.badgeClass]">{{ d.gradeLabel }} {{ d.score }}</span>
                <span class="text-xs text-stone-600 flex items-center gap-1">
                  <i :class="[d.icon, 'text-base']" aria-hidden="true"></i>{{ d.temp }}
                </span>
              </span>
            </button>
          </div>
        </section>

        <section class="bg-white border border-stone-200 rounded-3xl p-4 lg:p-6 space-y-3" aria-labelledby="walk-hours-title">
          <div class="flex flex-wrap items-baseline justify-between gap-2">
            <h2 id="walk-hours-title" class="font-extrabold text-stone-800">{{ day.name }} 시간별 산책 지수</h2>
            <span v-if="bestLabel" class="text-sm font-bold text-mint-700" data-testid="walk-best">좋은 시간 {{ bestLabel }}</span>
          </div>
          <ol v-if="bars.length" class="grid grid-cols-6 gap-2 lg:gap-5 items-end h-40 lg:h-52" data-testid="walk-bars">
            <li v-for="bar in bars" :key="bar.hour" class="h-full flex flex-col items-center justify-end gap-1">
              <span class="text-xs font-bold text-stone-700">{{ bar.score }}</span>
              <span
                :class="['w-full max-w-14 rounded-t-lg rounded-b-sm', bar.color]"
                :style="{ height: bar.height }"
                :aria-label="`${bar.label} ${bar.score}점${bar.best ? ', 추천' : ''}`"
                role="img"
              ></span>
              <span class="text-xs text-stone-500">{{ bar.label }}</span>
            </li>
          </ol>
          <p v-else class="text-sm text-stone-500">{{ day.topic }} 낮 시간 예보가 남아 있지 않아요.</p>
          <p class="text-xs text-stone-500 leading-relaxed">
            진한 막대가 콩이가 추천하는 시간이에요. 기상청 단기예보로 시간마다 계산해요.
          </p>
        </section>
      </div>

      <aside class="space-y-4">
        <section class="bg-white border border-stone-200 rounded-3xl p-5 space-y-3" aria-labelledby="walk-prep-title">
          <h2 id="walk-prep-title" class="font-extrabold text-stone-800">{{ day.name }} 산책 준비물</h2>
          <ul class="flex flex-wrap gap-1.5" data-testid="walk-prep">
            <li v-for="item in day.prep" :key="item" class="text-sm font-medium text-amber-800 bg-amber-50 px-3 py-1.5 rounded-full">
              {{ item }}
            </li>
          </ul>
        </section>

        <section
          v-if="indoor"
          class="bg-orange-50 border border-orange-200 rounded-3xl p-5 space-y-3"
          aria-labelledby="walk-places-title"
          data-testid="walk-indoor"
        >
          <h2 id="walk-places-title" class="font-extrabold text-orange-800">{{ day.topic }} 실내에서 함께 있어요</h2>
          <div class="flex flex-wrap gap-1.5">
            <router-link
              v-for="item in INDOOR_SHORTCUTS"
              :key="item.category"
              :to="{ path: '/search', query: { category: item.category } }"
              class="text-sm font-medium text-mint-700 bg-white border border-mint-200 px-3.5 py-2 rounded-full hover:bg-mint-50"
            >
              {{ item.label }}
            </router-link>
          </div>
        </section>
        <section v-else class="bg-mint-50 border border-mint-200 rounded-3xl p-5 space-y-3" aria-labelledby="walk-places-title">
          <h2 id="walk-places-title" class="font-extrabold text-mint-700">{{ day.topic }} 밖으로 나가요</h2>
          <div class="flex flex-wrap gap-1.5">
            <router-link
              :to="{ path: '/search', query: { category: 'PARK' } }"
              class="text-sm font-medium text-mint-700 bg-white border border-mint-200 px-3.5 py-2 rounded-full hover:bg-mint-50"
            >
              근처 공원
            </router-link>
            <router-link
              :to="{ path: '/search', query: { category: 'CAFE' } }"
              class="text-sm font-medium text-mint-700 bg-white border border-mint-200 px-3.5 py-2 rounded-full hover:bg-mint-50"
            >
              음식점·카페
            </router-link>
          </div>
        </section>

        <footer class="flex items-center gap-3 border-t border-stone-200 pt-4">
          <CharacterIllust pose="nabi-face" size="xs" class="shrink-0" />
          <p class="text-xs leading-relaxed text-stone-500">
            나비가 확인했어요: 정보 출처 기상청 단기예보 · 에어코리아 미세먼지 예보. 예보는 바뀔 수 있어요.
            <template v-if="forecast?.partial"> 미세먼지 예보가 아직 없는 날은 날씨로만 계산했어요.</template>
          </p>
        </footer>
      </aside>
    </div>
  </div>
</template>
