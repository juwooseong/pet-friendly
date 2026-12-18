<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { PlaceSearchItem } from '@/types/place';
import type { PlaceReportRequest, ReportType } from '@/types/report';
import type { SizeCategory } from '@/types/user';
import { isServiceCategory } from '@/utils/hospital';
import { REPORT_TYPE_LABEL, emptyFormValues, infoFromForm, policyFromForm, type ReportBaseline, type ReportFormValues } from '@/utils/report';
import ReportValueFields from '@/components/report/ReportValueFields.vue';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import { trackEvent } from '@/utils/analytics';

/**
 * 장소 정보 수정 제보 (TSK-FE-043, ADR-018). 지금 값을 미리 채워 두고 고친 칸만 보낸다.
 * 관리자가 확인한 뒤에만 장소에 반영된다는 것을 화면에서 알린다.
 */
const route = useRoute();
const router = useRouter();
const placeId = route.params.id as string;

const place = ref<PlaceSearchItem | null>(null);
const loading = ref(true);
const loadErrorMessage = ref('');
const notFound = ref(false);

const isServicePlace = computed(() => isServiceCategory(place.value?.category));
/** 동물병원·미용은 동반 조건 제보를 받지 않는다 */
const typeOptions = computed<ReportType[]>(() => (isServicePlace.value ? ['INFO', 'CLOSED'] : ['POLICY', 'INFO', 'CLOSED']));
const type = ref<ReportType>('POLICY');

/** 입력 칸 값. 지금 장소 값으로 채운다 */
const form = ref<ReportFormValues>(emptyFormValues());
const description = ref('');

const validationMessage = ref('');
const submitErrorMessage = ref('');
const submitting = ref(false);
const submitted = ref(false);

/** 지금 장소 값으로 칸을 채운다. 야외·목줄 프리존은 공개된 값이 없어 "모름"에서 시작 */
const fillCurrentValues = (p: PlaceSearchItem) => {
  form.value = {
    ...emptyFormValues(),
    sizes: [...((p.allowedSizes ?? []) as SizeCategory[])],
    maxWeight: p.maxWeightLimitKg != null ? String(p.maxWeightLimitKg) : '',
    indoor: p.isIndoorAllowed ?? null,
    phone: p.phone ?? '',
    operatingHours: p.operatingHours ?? '',
  };
};

/** 고친 칸만 보내기 위한 비교 기준 */
const baseline = (): ReportBaseline => {
  const p = place.value!;
  return {
    allowedSizes: p.allowedSizes,
    maxWeightKg: p.maxWeightLimitKg != null ? Number(p.maxWeightLimitKg) : null,
    indoorAllowed: p.isIndoorAllowed ?? null,
    phone: p.phone,
    operatingHours: p.operatingHours,
  };
};

const fetchPlace = async () => {
  loading.value = true;
  try {
    const response = await apiClient.get<ApiResponse<PlaceSearchItem>>(`/places/${placeId}`);
    if (response.data?.success && response.data.data) {
      place.value = response.data.data;
      fillCurrentValues(response.data.data);
      if (!typeOptions.value.includes(type.value)) type.value = typeOptions.value[0];
    }
  } catch (err: any) {
    if (err?.response?.status === 404) notFound.value = true;
    else loadErrorMessage.value = extractErrorMessage(err, '장소 정보를 불러오지 못했어요.');
  } finally {
    loading.value = false;
  }
};

const buildRequest = (): PlaceReportRequest | string => {
  const desc = description.value.trim() || undefined;
  if (type.value === 'POLICY') {
    const policy = policyFromForm(form.value, baseline());
    if (typeof policy === 'string') return policy;
    if (Object.keys(policy).length === 0) return '지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.';
    return { type: 'POLICY', policy, description: desc };
  }
  if (type.value === 'INFO') {
    const info = infoFromForm(form.value, baseline());
    if (Object.keys(info).length === 0) return '지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.';
    return { type: 'INFO', info, description: desc };
  }
  return { type: 'CLOSED', description: desc };
};

const submit = async () => {
  validationMessage.value = '';
  submitErrorMessage.value = '';
  if (submitting.value || !place.value) return;
  const request = buildRequest();
  if (typeof request === 'string') {
    validationMessage.value = request;
    return;
  }
  submitting.value = true;
  try {
    await apiClient.post(`/places/${placeId}/reports`, request);
    submitted.value = true;
    trackEvent('report-submit', { placeId });
  } catch (err) {
    submitErrorMessage.value = extractErrorMessage(err, '제보를 보내지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    submitting.value = false;
  }
};

const goBackToPlace = () => router.push({ name: 'PlaceDetail', params: { id: placeId } });
const goToMyReports = () => router.push({ name: 'MyReports' });

onMounted(fetchPlace);
</script>

<template>
  <div class="space-y-6 max-w-2xl mx-auto">
    <LoadingSpinner v-if="loading" text="장소 정보 불러오는 중..." />

    <EmptyState
      v-else-if="notFound"
      character="kongi-lost"
      title="장소 정보를 찾을 수 없습니다."
      description="삭제되었거나 잘못된 주소일 수 있습니다."
    />

    <ErrorMessage v-else-if="loadErrorMessage" :message="loadErrorMessage" illustrated />

    <!-- 보낸 뒤 안내 -->
    <div
      v-else-if="submitted && place"
      class="bg-white p-8 rounded-3xl border border-stone-100 shadow-sm space-y-4 text-center"
      role="status"
      data-testid="report-sent"
    >
      <CharacterIllust pose="nabi-review" size="sm" class="mx-auto motion-safe:animate-hop" />
      <p class="text-lg font-extrabold text-stone-800">제보를 받았어요. 고마워요!</p>
      <p class="text-sm text-stone-600">관리자가 확인한 뒤에 장소 정보에 반영돼요. 결과는 마이페이지 "내 제보"에서 볼 수 있어요.</p>
      <div class="flex justify-center gap-2 pt-2">
        <button type="button" class="px-4 py-2 rounded-xl text-sm font-bold border border-stone-200 text-stone-600 hover:bg-stone-50" @click="goBackToPlace">
          장소로 돌아가기
        </button>
        <button type="button" class="px-4 py-2 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600" @click="goToMyReports">
          내 제보 보기
        </button>
      </div>
    </div>

    <div v-else-if="place" class="bg-white p-6 sm:p-8 rounded-3xl border border-stone-100 shadow-sm space-y-6">
      <div class="space-y-1">
        <p class="text-xs font-semibold text-stone-500">정보 수정 제보</p>
        <h1 class="text-xl font-extrabold text-stone-800">{{ place.name }}</h1>
        <p class="flex items-center gap-1.5 text-xs text-stone-500">
          <CharacterIllust pose="nabi-face" size="icon" class="shrink-0" />
          <span>달라진 칸만 고쳐 주세요. 관리자가 확인한 뒤에 반영돼요.</span>
        </p>
      </div>

      <!-- 제보 종류 -->
      <div class="flex flex-wrap gap-2" role="radiogroup" aria-label="제보 종류">
        <button
          v-for="option in typeOptions"
          :key="option"
          type="button"
          role="radio"
          :aria-checked="type === option"
          class="px-4 py-2 rounded-full text-sm font-bold border transition"
          :class="type === option ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
          @click="type = option; validationMessage = ''"
        >
          {{ REPORT_TYPE_LABEL[option] }}
        </button>
      </div>

      <ReportValueFields v-if="type === 'POLICY' || type === 'INFO'" v-model="form" :kind="type" />

      <!-- 폐업·동반 중단 -->
      <p v-else class="text-sm text-stone-600 p-3 rounded-2xl bg-stone-50 border border-stone-100" data-testid="report-closed-note">
        문을 닫았거나 더 이상 반려동물과 함께 갈 수 없는 곳이라면 알려 주세요. 확인되면 검색·지도에서 숨겨요.
      </p>

      <label class="block space-y-1">
        <span class="text-sm font-bold text-stone-700">설명 (선택)</span>
        <textarea
          v-model="description"
          maxlength="500"
          rows="3"
          placeholder="언제, 어떻게 확인하셨는지 적어 주시면 빨리 반영할 수 있어요."
          class="w-full rounded-xl border border-stone-200 p-3 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
          data-testid="report-description"
        ></textarea>
        <span class="block text-right text-[11px] text-stone-400">{{ description.length }}/500</span>
      </label>

      <ErrorMessage v-if="validationMessage" :message="validationMessage" />
      <ErrorMessage v-if="submitErrorMessage" :message="submitErrorMessage" />

      <div class="flex justify-end gap-2">
        <button type="button" class="px-4 py-2 rounded-xl text-sm font-bold border border-stone-200 text-stone-600 hover:bg-stone-50" @click="goBackToPlace">
          취소
        </button>
        <button
          type="button"
          :disabled="submitting"
          class="px-4 py-2 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600 transition disabled:opacity-50 disabled:cursor-not-allowed"
          @click="submit"
        >
          {{ submitting ? '보내는 중...' : '제보 보내기' }}
        </button>
      </div>
    </div>
  </div>
</template>
