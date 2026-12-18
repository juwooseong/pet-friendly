<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import { formatRating } from '@/utils/rating';
import { SEOUL_CITY_HALL } from '@/utils/walkIndex';
import { getGrantedPosition, getPosition, canLocate, type Point } from '@/utils/walkLocation';
import {
  HOME_COUNT,
  reasonChips,
  recommendSummary,
  recommendTitle,
  type Recommendation,
} from '@/utils/recommend';
import { useAuthStore } from '@/stores/authStore';
import PlaceImage from '@/components/common/PlaceImage.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import ReasonChips from './ReasonChips.vue';

/**
 * 홈 맞춤 추천 (TSK-FE-048, ROADMAP v2.1.0 "맞춤 추천 설계"): 휴대폰은 옆으로 넘기는 카드 5곳, 태블릿 3칸, PC 4칸.
 * "전체 10곳"은 묶음 화면(/recommendations)으로. 위치는 이미 허락했으면 내 위치, 아니면 서울시청 기준.
 */
const authStore = useAuthStore();
const loading = ref(true);
const errorMessage = ref('');
const result = ref<Recommendation | null>(null);
const point = ref<Point>(SEOUL_CITY_HALL);
const seoulFallback = ref(true);
const locating = ref(false);

const load = async () => {
  loading.value = true;
  errorMessage.value = '';
  try {
    const response = await apiClient.get<ApiResponse<Recommendation>>('/recommendations', {
      params: { lat: point.value.latitude, lng: point.value.longitude },
    });
    result.value = response.data?.data ?? null;
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '추천 장소를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    loading.value = false;
  }
};

const useMyLocation = async () => {
  locating.value = true;
  const mine = await getPosition();
  locating.value = false;
  if (!mine) return;
  point.value = mine;
  seoulFallback.value = false;
  await load();
};

onMounted(async () => {
  const granted = await getGrantedPosition();
  if (granted) {
    point.value = granted;
    seoulFallback.value = false;
  }
  await load();
});

const homeItems = computed(() => (result.value?.places ?? []).slice(0, HOME_COUNT));
const title = computed(() => (result.value ? recommendTitle(result.value) : '오늘 가기 좋은 곳'));
const summary = computed(() => (result.value ? recommendSummary(result.value, seoulFallback.value) : ''));
const allLink = computed(() => ({
  name: 'Recommendations',
  query: { lat: String(point.value.latitude), lng: String(point.value.longitude), ...(seoulFallback.value ? { seoul: '1' } : {}) },
}));
/** 태블릿은 3칸, PC는 4칸만 보이게 — 휴대폰은 옆으로 넘겨 5곳 모두 */
const cardVisibility = (index: number) => (index >= 4 ? 'sm:hidden' : index === 3 ? 'sm:max-lg:hidden' : '');
</script>

<template>
  <section class="space-y-3" data-testid="recommend-section" aria-labelledby="recommend-title">
    <div class="flex items-center gap-3">
      <CharacterIllust :pose="result?.mode === 'PET' ? 'kongi-face' : 'nabi-face'" size="xs" class="shrink-0" />
      <div class="flex-1 min-w-0">
        <h2 id="recommend-title" class="text-xl font-bold text-stone-800">{{ title }}</h2>
        <p v-if="summary" class="text-xs text-stone-500 truncate" data-testid="recommend-summary">{{ summary }}</p>
      </div>
      <router-link
        v-if="result && result.places.length > 0"
        :to="allLink"
        class="shrink-0 whitespace-nowrap px-2 py-3 -my-2 text-sm font-bold text-amber-600 hover:underline"
        data-testid="recommend-all"
      >
        전체 {{ result.places.length }}곳
      </router-link>
    </div>

    <button
      v-if="seoulFallback && canLocate() && !loading"
      type="button"
      class="text-xs font-semibold text-mint-700 hover:underline py-2 -my-2 disabled:opacity-50"
      :disabled="locating"
      data-testid="recommend-locate"
      @click="useMyLocation"
    >
      <i class="ri-map-pin-line" aria-hidden="true"></i> 내 위치로 다시 고르기
    </button>

    <div v-if="loading" class="flex gap-3 overflow-hidden" aria-busy="true" aria-label="추천 장소를 불러오는 중">
      <div v-for="n in 4" :key="n" class="w-64 sm:w-auto sm:flex-1 shrink-0 h-64 rounded-2xl bg-stone-100 animate-pulse"></div>
    </div>

    <div v-else-if="errorMessage" class="space-y-2">
      <ErrorMessage :message="errorMessage" />
      <button type="button" class="text-sm font-bold text-amber-600 hover:underline py-2" @click="load">다시 시도</button>
    </div>

    <template v-else-if="result">
      <p
        v-if="result.expanded && result.places.length > 0"
        class="text-xs text-stone-600 bg-white border border-dashed border-stone-200 rounded-xl px-3 py-2"
        data-testid="recommend-expanded"
      >
        가까운 곳에 맞는 곳이 적어서 <b>{{ result.radiusKm }}km까지 넓혀</b> 골랐어요.
      </p>

      <ul
        v-if="homeItems.length > 0"
        class="flex gap-3 overflow-x-auto snap-x snap-mandatory -mx-4 px-4 pb-1 sm:mx-0 sm:px-0 sm:grid sm:grid-cols-3 lg:grid-cols-4 sm:overflow-visible"
        data-testid="recommend-list"
      >
        <li
          v-for="(item, index) in homeItems"
          :key="item.place.id"
          :class="['w-64 shrink-0 snap-start sm:w-auto', cardVisibility(index)]"
        >
          <router-link
            :to="`/place/${item.place.id}`"
            class="h-full flex flex-col bg-white border border-stone-100 rounded-2xl overflow-hidden hover:border-amber-200 hover:shadow-sm transition"
          >
            <div class="h-36 bg-stone-100 relative">
              <PlaceImage
                :image-url="item.place.imageUrl"
                :thumbnail-url="item.place.thumbnailUrl"
                :review-image-url="item.place.reviewImageUrl"
                :review-thumbnail-url="item.place.reviewThumbnailUrl"
                :alt="item.place.name"
                :category="item.place.category"
                :copyright-type="item.place.imageCopyrightType"
              />
              <span class="absolute top-2 left-2 bg-white/90 text-stone-700 text-xs font-bold px-2.5 py-1 rounded-lg">
                {{ item.place.categoryName || item.place.category }}
              </span>
            </div>
            <div class="p-3 flex flex-col gap-1.5 flex-1">
              <h3 class="font-bold text-stone-800 truncate">{{ item.place.name }}</h3>
              <ReasonChips :chips="reasonChips(item, result)" />
              <div class="mt-auto pt-1 flex items-center justify-between text-xs text-stone-500">
                <span class="text-amber-600 font-bold">★ {{ formatRating(item.place.rating, item.place.reviewCount) }}</span>
                <span v-if="item.place.stale" class="text-amber-700 font-bold">오래된 정보</span>
              </div>
            </div>
          </router-link>
        </li>
      </ul>

      <div v-else class="text-center py-8 bg-white rounded-2xl border border-stone-100 space-y-2" data-testid="recommend-empty">
        <CharacterIllust pose="kongi-lost" size="sm" class="mx-auto" />
        <p class="text-sm text-stone-600">{{ result.radiusKm }}km 안에 맞는 곳이 아직 없어요.</p>
        <router-link to="/search" class="inline-block text-sm font-bold text-amber-600 hover:underline py-2">검색으로 찾아보기</router-link>
      </div>

      <router-link
        v-if="result.mode === 'GUEST'"
        :to="{ name: 'Login', query: { redirect: '/' } }"
        class="flex items-center justify-between gap-2 px-4 py-3 rounded-2xl bg-amber-50 border border-amber-100 text-sm font-semibold text-amber-800 hover:bg-amber-100 transition"
        data-testid="recommend-login"
      >
        <span>로그인하면 우리 아이 크기에 맞춰 골라 드려요</span>
        <i class="ri-arrow-right-line" aria-hidden="true"></i>
      </router-link>
      <router-link
        v-else-if="result.mode === 'NO_PET' && authStore.isAuthenticated"
        to="/pets"
        class="flex items-center justify-between gap-2 px-4 py-3 rounded-2xl bg-mint-50 border border-mint-200 text-sm font-semibold text-mint-700 hover:bg-mint-100 transition"
        data-testid="recommend-pet"
      >
        <span>반려동물을 등록하면 크기에 맞는 곳만 골라 드려요</span>
        <i class="ri-arrow-right-line" aria-hidden="true"></i>
      </router-link>
    </template>
  </section>
</template>
