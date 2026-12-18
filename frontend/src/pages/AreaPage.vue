<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { AreaPage } from '@/types/area';
import type { PlaceSearchItem } from '@/types/place';
import { formatRating } from '@/utils/rating';
import { lastCheckedLine, STALE_LABEL } from '@/utils/freshness';
import { areaCrumbs, areaFaq, areaHeading, areaPath, areaTitle, setRobots, sizeText, summaryChips, typePhrase } from '@/utils/area';
import PlaceImage from '@/components/common/PlaceImage.vue';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import AreaCrumbs from '@/components/area/AreaCrumbs.vue';

/**
 * 지역×유형 모음 (TSK-FE-051, ADR-022): /area/seoul/gangnam-gu/cafe, 시도 전체는 /area/seoul/cafe.
 * 제목 → 조건 요약 → 장소 목록(30곳씩 더 보기) → 같은 지역 다른 유형·옆 지역 → 자주 묻는 질문. 3곳 미만은 noindex.
 */
const PAGE_SIZE = 30;
const route = useRoute();

const loading = ref(true);
const loadingMore = ref(false);
const notFound = ref(false);
const errorMessage = ref('');
const page = ref<AreaPage | null>(null);
const places = ref<PlaceSearchItem[]>([]);

const param = (name: string): string | null => {
  const value = route.params[name];
  return typeof value === 'string' && value ? value : null;
};
const apiPath = () => `/areas/${[param('sido'), param('sigungu'), param('type')].filter(Boolean).join('/')}`;

const fetchPage = (index: number) =>
  apiClient.get<ApiResponse<AreaPage>>(apiPath(), { params: { page: index, size: PAGE_SIZE } });

const load = async () => {
  loading.value = true;
  notFound.value = false;
  errorMessage.value = '';
  page.value = null;
  places.value = [];
  try {
    const response = await fetchPage(0);
    page.value = response.data.data;
    places.value = page.value.places.content;
    document.title = areaTitle(page.value);
    setRobots(page.value.indexable);
  } catch (err) {
    const status = (err as { response?: { status?: number } }).response?.status;
    if (status === 404) {
      notFound.value = true;
      setRobots(false);
    } else {
      errorMessage.value = extractErrorMessage(err, '지역 모음을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
    }
  } finally {
    loading.value = false;
  }
};

const loadMore = async () => {
  if (!page.value || loadingMore.value) return;
  loadingMore.value = true;
  try {
    const response = await fetchPage(page.value.places.page + 1);
    page.value = { ...page.value, places: response.data.data.places };
    places.value = [...places.value, ...response.data.data.places.content];
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '더 불러오지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    loadingMore.value = false;
  }
};

watch(() => route.fullPath, load, { immediate: true });
// 제목은 라우터가 화면을 나갈 때 되돌린다
onBeforeUnmount(() => setRobots(true));

const chips = computed(() => (page.value ? summaryChips(page.value.summary, page.value.type.companion) : []));
const faq = computed(() => (page.value ? areaFaq(page.value) : []));
const crumbs = computed(() => (page.value ? areaCrumbs(page.value) : []));
const regionSlug = computed(() => page.value?.sigungu?.slug ?? null);
</script>

<template>
  <div class="max-w-2xl mx-auto space-y-5">
    <LoadingSpinner v-if="loading" text="지역 모음을 불러오는 중이에요..." />

    <EmptyState
      v-else-if="notFound"
      character="kongi-lost"
      title="이 지역에는 아직 모은 장소가 없어요."
      description="다른 지역이나 유형을 둘러봐 주세요."
      data-testid="area-not-found"
    >
      <template #action>
        <router-link to="/area" class="inline-block text-sm font-bold text-amber-600 hover:underline py-2">지역별로 보기</router-link>
      </template>
    </EmptyState>

    <div v-else-if="errorMessage && !page" class="space-y-2">
      <ErrorMessage :message="errorMessage" illustrated />
      <button type="button" class="text-sm font-bold text-amber-600 hover:underline py-2" @click="load">다시 시도</button>
    </div>

    <template v-else-if="page">
      <AreaCrumbs :crumbs="crumbs" />

      <header class="space-y-3">
        <h1 class="text-2xl font-extrabold text-stone-800" data-testid="area-heading">{{ areaHeading(page) }}</h1>
        <ul v-if="chips.length" class="flex flex-wrap gap-1.5" data-testid="area-summary">
          <li
            v-for="chip in chips"
            :key="chip.key"
            class="text-xs font-semibold px-2.5 py-1 rounded-full bg-mint-50 text-mint-700 border border-mint-100"
          >
            {{ chip.text }}
          </li>
        </ul>
      </header>

      <ul class="bg-white border border-stone-100 rounded-2xl divide-y divide-stone-100 px-3" data-testid="area-places">
        <li v-for="place in places" :key="place.id">
          <router-link :to="`/place/${place.id}`" class="flex items-center gap-3 py-3 hover:bg-stone-50 rounded-xl -mx-1 px-1 transition">
            <div class="w-16 h-16 shrink-0 rounded-xl overflow-hidden bg-stone-100">
              <PlaceImage
                :image-url="place.imageUrl"
                :thumbnail-url="place.thumbnailUrl"
                :review-image-url="place.reviewImageUrl"
                :review-thumbnail-url="place.reviewThumbnailUrl"
                :alt="place.name"
                :category="place.category"
                :copyright-type="place.imageCopyrightType"
              />
            </div>
            <div class="min-w-0 flex-1 space-y-0.5">
              <p class="font-bold text-stone-800 truncate">{{ place.name }}</p>
              <p class="text-xs text-stone-500 truncate">
                {{ place.categoryName }} · ★ {{ formatRating(place.rating, place.reviewCount) }}
                <template v-if="sizeText(place.allowedSizes, page.type.companion)"> · {{ sizeText(place.allowedSizes, page.type.companion) }}</template>
              </p>
              <p class="text-xs text-stone-500 truncate">{{ place.address }}</p>
              <p class="text-xs text-stone-400 truncate">
                {{ lastCheckedLine(place) }}
                <span v-if="place.stale" class="text-amber-700 font-bold"> · {{ STALE_LABEL }}</span>
              </p>
            </div>
          </router-link>
        </li>
      </ul>

      <div v-if="page.places.hasNext" class="text-center">
        <button
          type="button"
          class="text-sm font-bold text-amber-600 hover:underline py-2 px-4 disabled:opacity-50"
          :disabled="loadingMore"
          data-testid="area-more"
          @click="loadMore"
        >
          {{ loadingMore ? '불러오는 중...' : `더 보기 (${places.length}/${page.places.totalElements})` }}
        </button>
        <p v-if="errorMessage" class="text-xs text-red-600">{{ errorMessage }}</p>
      </div>

      <section v-if="page.otherTypes.length" class="space-y-2" data-testid="area-other-types">
        <h2 class="font-bold text-stone-800">{{ page.label }}의 다른 장소</h2>
        <div class="flex flex-wrap gap-2">
          <router-link
            v-for="t in page.otherTypes"
            :key="t.type"
            :to="areaPath(page.sido.slug, regionSlug, t.type)"
            class="text-sm px-3 py-1.5 rounded-xl bg-white border border-stone-200 text-stone-700 hover:border-amber-300"
          >
            {{ t.label }} <span class="text-stone-400">{{ t.count }}</span>
          </router-link>
        </div>
      </section>

      <section v-if="page.nearby.length" class="space-y-2" data-testid="area-nearby">
        <h2 class="font-bold text-stone-800">{{ page.sigungu ? '근처' : page.sido.label }} {{ typePhrase(page.type) }}</h2>
        <div class="flex flex-wrap gap-2">
          <router-link
            v-for="link in page.nearby"
            :key="link.sigungu"
            :to="areaPath(link.sido, link.sigungu, page.type.slug)"
            class="text-sm px-3 py-1.5 rounded-xl bg-white border border-stone-200 text-stone-700 hover:border-amber-300"
          >
            {{ link.label }} <span class="text-stone-400">{{ link.count }}</span>
          </router-link>
        </div>
      </section>

      <section v-if="faq.length" class="space-y-2" data-testid="area-faq">
        <h2 class="font-bold text-stone-800">자주 묻는 질문</h2>
        <dl class="bg-white border border-stone-100 rounded-2xl divide-y divide-stone-100">
          <div v-for="item in faq" :key="item.question" class="p-4 space-y-1">
            <dt class="text-sm font-bold text-stone-800">{{ item.question }}</dt>
            <dd class="text-sm text-stone-600">{{ item.answer }}</dd>
          </div>
        </dl>
      </section>

      <p class="text-xs text-stone-500 flex items-start gap-1.5">
        <CharacterIllust pose="nabi-face" size="icon" class="shrink-0" />
        <span>동반 조건은 바뀔 수 있어요. 가기 전에 한 번 더 확인해요. 한국관광공사·행정안전부 공공데이터와 방문자 기록으로 모았어요.</span>
      </p>
    </template>
  </div>
</template>
