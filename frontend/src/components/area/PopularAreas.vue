<script setup lang="ts">
import { onMounted, ref } from 'vue';
import apiClient from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { AreaList } from '@/types/area';
import { popularAreas, type PopularArea } from '@/utils/area';

/** 홈 "인기 지역" (TSK-FE-051): 동반 장소가 많은 지역 모음 링크. 받지 못하면 숨는다 */
const areas = ref<PopularArea[]>([]);

onMounted(async () => {
  try {
    const response = await apiClient.get<ApiResponse<AreaList>>('/areas');
    areas.value = popularAreas(response.data.data);
  } catch {
    areas.value = [];
  }
});
</script>

<template>
  <section v-if="areas.length" class="space-y-3" data-testid="popular-areas">
    <div class="flex items-end justify-between">
      <h2 class="text-lg font-bold text-stone-800">인기 지역 애견동반 장소</h2>
      <router-link to="/area" class="text-sm font-bold text-amber-600 hover:underline py-1" data-testid="popular-areas-all">
        지역별로 보기
      </router-link>
    </div>
    <ul class="grid grid-cols-2 sm:grid-cols-4 gap-2">
      <li v-for="area in areas" :key="area.to">
        <router-link
          :to="area.to"
          class="flex items-center justify-between gap-2 bg-white border border-stone-100 rounded-2xl px-4 py-3 hover:border-amber-300 transition"
        >
          <span class="text-sm font-semibold text-stone-700 truncate">{{ area.label }}</span>
          <span class="text-xs text-stone-400 shrink-0">{{ area.count }}곳</span>
        </router-link>
      </li>
    </ul>
  </section>
</template>
