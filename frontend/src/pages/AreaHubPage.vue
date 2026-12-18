<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { AreaList, AreaSidoItem, AreaSigunguItem, AreaTypeCount } from '@/types/area';
import { areaPath, setRobots, sigunguShort, type Crumb } from '@/utils/area';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import AreaCrumbs from '@/components/area/AreaCrumbs.vue';

/**
 * 지역 둘러보기 (TSK-FE-051): /area 전국 → /area/seoul 시도 → /area/seoul/gangnam-gu 시군구.
 * 장소가 3곳 이상인 지역×유형만 링크한다(GET /areas). 모음이 하나도 없는 시군구는 noindex.
 */
const route = useRoute();

const loading = ref(true);
const errorMessage = ref('');
const list = ref<AreaList | null>(null);

const param = (name: string): string | null => {
  const value = route.params[name];
  return typeof value === 'string' && value ? value : null;
};
const sidoSlug = computed(() => param('sido'));
const sigunguSlug = computed(() => param('sigungu'));

const load = async () => {
  if (list.value) return;
  loading.value = true;
  errorMessage.value = '';
  try {
    const response = await apiClient.get<ApiResponse<AreaList>>('/areas');
    list.value = response.data.data;
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '지역 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    loading.value = false;
  }
};

const sido = computed<AreaSidoItem | null>(
  () => list.value?.sidos.find((s) => s.slug === sidoSlug.value) ?? null
);
const sigungu = computed<AreaSigunguItem | null>(
  () => sido.value?.sigungus.find((s) => s.slug === sigunguSlug.value) ?? null
);

/** 시도 slug가 틀렸거나, 시군구 slug가 목록에 없음(장소가 적거나 틀린 주소) */
const missing = computed(() => !!list.value && ((!!sidoSlug.value && !sido.value) || (!!sigunguSlug.value && !sigungu.value)));

const heading = computed(() => {
  if (sigungu.value) return `${sigungu.value.label} 애견동반 장소`;
  if (sido.value) return `${sido.value.label} 애견동반 장소`;
  return '지역별 애견동반 장소';
});

const crumbs = computed<Crumb[]>(() => {
  const items: Crumb[] = [{ label: '홈', to: '/' }];
  if (!sido.value) return [...items, { label: '지역', to: null }];
  items.push({ label: '지역', to: '/area' });
  if (!sigungu.value) return [...items, { label: sido.value.label, to: null }];
  return [...items, { label: sido.value.label, to: areaPath(sido.value.slug, null) }, { label: sigunguShort(sido.value.label, sigungu.value), to: null }];
});

/** 이 화면에서 바로 여는 유형 모음 */
const types = computed<AreaTypeCount[]>(() => sigungu.value?.types ?? sido.value?.types ?? []);

const total = (types: AreaTypeCount[]) => types.reduce((sum, t) => sum + t.count, 0);

watch(
  () => route.fullPath,
  async () => {
    await load();
    document.title = `${heading.value} | PetSpot 펫스팟`;
    setRobots(!missing.value);
  },
  { immediate: true }
);
onBeforeUnmount(() => setRobots(true));
</script>

<template>
  <div class="max-w-2xl mx-auto space-y-5">
    <LoadingSpinner v-if="loading" text="지역 목록을 불러오는 중이에요..." />

    <div v-else-if="errorMessage" class="space-y-2">
      <ErrorMessage :message="errorMessage" illustrated />
      <button type="button" class="text-sm font-bold text-amber-600 hover:underline py-2" @click="load">다시 시도</button>
    </div>

    <EmptyState
      v-else-if="missing"
      character="kongi-lost"
      title="이 지역에는 아직 모은 장소가 적어요."
      :description="`장소가 ${list?.minPlaces ?? 3}곳 이상인 지역만 모아 보여 줘요.`"
      data-testid="area-hub-missing"
    >
      <template #action>
        <router-link
          :to="sido ? areaPath(sido.slug, null) : '/area'"
          class="inline-block text-sm font-bold text-amber-600 hover:underline py-2"
        >
          {{ sido ? `${sido.label} 전체 보기` : '지역별로 보기' }}
        </router-link>
      </template>
    </EmptyState>

    <template v-else-if="list">
      <AreaCrumbs :crumbs="crumbs" />
      <h1 class="text-2xl font-extrabold text-stone-800" data-testid="area-hub-heading">{{ heading }}</h1>

      <!-- 시도·시군구: 이 지역의 유형 모음 -->
      <section v-if="sido" class="space-y-2" data-testid="area-hub-types">
        <h2 class="font-bold text-stone-800">{{ sigungu ? sigungu.label : `${sido.label} 전체` }}</h2>
        <div class="grid grid-cols-2 sm:grid-cols-3 gap-2">
          <router-link
            v-for="t in types"
            :key="t.type"
            :to="areaPath(sido.slug, sigungu?.slug, t.type)"
            class="flex items-center justify-between bg-white border border-stone-100 rounded-2xl px-4 py-3 hover:border-amber-300 transition"
          >
            <span class="font-semibold text-stone-700">{{ t.label }}</span>
            <span class="text-sm text-stone-400">{{ t.count }}곳</span>
          </router-link>
        </div>
      </section>

      <!-- 시도: 시군구 목록 -->
      <section v-if="sido && !sigungu && sido.sigungus.length" class="space-y-2" data-testid="area-hub-sigungus">
        <h2 class="font-bold text-stone-800">시·군·구별로 보기</h2>
        <ul class="bg-white border border-stone-100 rounded-2xl divide-y divide-stone-100">
          <li v-for="s in sido.sigungus" :key="s.slug" class="p-3 space-y-1.5">
            <router-link :to="areaPath(sido.slug, s.slug)" class="font-bold text-stone-800 hover:text-amber-600">
              {{ sigunguShort(sido.label, s) }} <span class="text-xs font-normal text-stone-400">{{ total(s.types) }}곳</span>
            </router-link>
            <div class="flex flex-wrap gap-1.5">
              <router-link
                v-for="t in s.types"
                :key="t.type"
                :to="areaPath(sido.slug, s.slug, t.type)"
                class="text-xs px-2.5 py-1 rounded-full bg-stone-50 border border-stone-200 text-stone-600 hover:border-amber-300"
              >
                {{ t.label }} {{ t.count }}
              </router-link>
            </div>
          </li>
        </ul>
      </section>

      <!-- 전국: 시도 목록 -->
      <ul v-if="!sido" class="grid grid-cols-2 sm:grid-cols-4 gap-2" data-testid="area-hub-sidos">
        <li v-for="s in list.sidos" :key="s.slug">
          <router-link
            :to="areaPath(s.slug, null)"
            class="block bg-white border border-stone-100 rounded-2xl px-4 py-3 hover:border-amber-300 transition"
          >
            <span class="block font-bold text-stone-800">{{ s.label }}</span>
            <span class="block text-xs text-stone-400">시·군·구 {{ s.sigungus.length }}곳</span>
          </router-link>
        </li>
      </ul>
    </template>
  </div>
</template>
