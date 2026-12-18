<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import { formatRating } from '@/utils/rating';
import { SEOUL_CITY_HALL } from '@/utils/walkIndex';
import { groupItems, reasonChips, recommendSummary, recommendTitle, type Recommendation } from '@/utils/recommend';
import PlaceImage from '@/components/common/PlaceImage.vue';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import ReasonChips from '@/components/recommend/ReasonChips.vue';

/**
 * 맞춤 추천 전체 보기 (TSK-FE-048): 홈의 "전체 10곳". 묶음(비 오는 날 실내·산책하기 좋은 날·가까운 곳·최근 확인·
 * 크기 확인 필요·그 밖에) 순서 고정, 빈 묶음은 숨김. 좌표는 홈이 넘긴 주소 값(없거나 틀리면 서울시청).
 */
const route = useRoute();
const router = useRouter();

const readCoord = (value: unknown, min: number, max: number): number | null => {
  const n = Number(value);
  return Number.isFinite(n) && n >= min && n <= max ? n : null;
};
const lat = readCoord(route.query.lat, 33, 39);
const lng = readCoord(route.query.lng, 124, 132);
const point = lat != null && lng != null ? { latitude: lat, longitude: lng } : SEOUL_CITY_HALL;
const seoulFallback = lat == null || lng == null || route.query.seoul === '1';

const loading = ref(true);
const errorMessage = ref('');
const result = ref<Recommendation | null>(null);

const load = async () => {
  loading.value = true;
  errorMessage.value = '';
  try {
    const response = await apiClient.get<ApiResponse<Recommendation>>('/recommendations', {
      params: { lat: point.latitude, lng: point.longitude },
    });
    result.value = response.data?.data ?? null;
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '추천 장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    loading.value = false;
  }
};

onMounted(load);

const groups = computed(() => (result.value ? groupItems(result.value.places) : []));
const heading = computed(() =>
  result.value ? `${recommendTitle(result.value)} ${result.value.places.length}곳` : '맞춤 추천'
);
const goBack = () => (window.history.length > 1 ? router.back() : router.push('/'));
</script>

<template>
  <div class="max-w-2xl mx-auto space-y-5">
    <div class="flex items-center gap-1">
      <button
        type="button"
        class="w-11 h-11 -ml-2 flex items-center justify-center rounded-full text-stone-700 hover:bg-stone-100"
        aria-label="뒤로"
        @click="goBack"
      >
        <i class="ri-arrow-left-s-line text-2xl" aria-hidden="true"></i>
      </button>
      <h1 class="text-xl font-extrabold text-stone-800" data-testid="recommend-heading">{{ heading }}</h1>
    </div>

    <LoadingSpinner v-if="loading" text="맞춤 추천을 고르는 중이에요..." />

    <div v-else-if="errorMessage" class="space-y-2">
      <ErrorMessage :message="errorMessage" illustrated />
      <button type="button" class="text-sm font-bold text-amber-600 hover:underline py-2" @click="load">다시 시도</button>
    </div>

    <template v-else-if="result">
      <div class="flex items-center gap-3 p-4 rounded-2xl bg-white border border-stone-100">
        <CharacterIllust :pose="result.mode === 'PET' ? 'kongi-face' : 'nabi-face'" size="xs" class="shrink-0" />
        <div class="text-sm text-stone-600 leading-relaxed" data-testid="recommend-summary">
          {{ recommendSummary(result, seoulFallback) }}
          <span v-if="result.expanded" class="block text-xs text-stone-500">가까운 곳에 맞는 곳이 적어서 {{ result.radiusKm }}km까지 넓혔어요.</span>
        </div>
      </div>

      <section v-for="g in groups" :key="g.group" class="space-y-2" :data-testid="`group-${g.group}`">
        <div class="flex items-center gap-2">
          <span :class="['w-2 h-2 rounded-full', g.dot]" aria-hidden="true"></span>
          <h2 class="font-bold text-stone-800">{{ g.title }}</h2>
          <span class="text-xs text-stone-500">{{ g.items.length }}곳</span>
        </div>
        <p class="text-xs text-stone-500">{{ g.description }}</p>
        <ul class="bg-white border border-stone-100 rounded-2xl divide-y divide-stone-100 px-3">
          <li v-for="item in g.items" :key="item.place.id">
            <router-link :to="`/place/${item.place.id}`" class="flex items-center gap-3 py-3 hover:bg-stone-50 rounded-xl -mx-1 px-1 transition">
              <div class="w-16 h-16 shrink-0 rounded-xl overflow-hidden bg-stone-100">
                <PlaceImage
                  :image-url="item.place.imageUrl"
                  :thumbnail-url="item.place.thumbnailUrl"
                  :review-image-url="item.place.reviewImageUrl"
                  :review-thumbnail-url="item.place.reviewThumbnailUrl"
                  :alt="item.place.name"
                  :category="item.place.category"
                  :copyright-type="item.place.imageCopyrightType"
                />
              </div>
              <div class="min-w-0 flex-1 space-y-1">
                <p class="font-bold text-stone-800 truncate">{{ item.place.name }}</p>
                <p class="text-xs text-stone-500 truncate">
                  {{ item.place.categoryName }} · ★ {{ formatRating(item.place.rating, item.place.reviewCount) }}
                  <span v-if="item.place.stale" class="text-amber-700 font-bold"> · 오래된 정보</span>
                </p>
                <ReasonChips :chips="reasonChips(item, result)" />
              </div>
            </router-link>
          </li>
        </ul>
      </section>

      <div v-if="groups.length === 0" class="text-center py-10 bg-white rounded-2xl border border-stone-100 space-y-2" data-testid="recommend-empty">
        <CharacterIllust pose="kongi-lost" size="sm" class="mx-auto" />
        <p class="text-sm text-stone-600">{{ result.radiusKm }}km 안에 맞는 곳이 아직 없어요.</p>
        <router-link to="/search" class="inline-block text-sm font-bold text-amber-600 hover:underline py-2">검색으로 찾아보기</router-link>
      </div>

      <p class="text-xs text-stone-500 flex items-start gap-1.5">
        <CharacterIllust pose="nabi-face" size="icon" class="shrink-0" />
        <span>동반 조건은 바뀔 수 있어요. 가기 전에 한 번 더 확인해요.</span>
      </p>
    </template>
  </div>
</template>
