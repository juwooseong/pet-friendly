<script setup lang="ts">
import { ref, watch } from 'vue';
import apiClient from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { PlaceArea } from '@/types/area';
import { placeCrumbs, type Crumb } from '@/utils/area';
import AreaCrumbs from './AreaCrumbs.vue';

/** 장소 상세의 지역 경로 (TSK-FE-051). 받지 못하거나 주소를 읽을 수 없으면 아무것도 그리지 않는다 */
const props = defineProps<{ placeId: string }>();
/** 지역을 받으면 알린다 — 상세 화면이 탭 제목을 지역 규칙으로 바꾼다 (TSK-FE-052) */
const emit = defineEmits<{ loaded: [area: PlaceArea] }>();

const crumbs = ref<Crumb[]>([]);

const load = async (id: string) => {
  crumbs.value = [];
  try {
    const response = await apiClient.get<ApiResponse<PlaceArea | null>>(`/places/${id}/area`);
    const area = response.data?.data;
    if (area && props.placeId === id) {
      crumbs.value = placeCrumbs(area);
      emit('loaded', area);
    }
  } catch {
    /* 경로는 덤이다 — 실패하면 숨긴다 */
  }
};

watch(() => props.placeId, load, { immediate: true });
</script>

<template>
  <AreaCrumbs v-if="crumbs.length" :crumbs="crumbs" />
</template>
