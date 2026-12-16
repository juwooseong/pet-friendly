<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { PlaceSearchItem } from '@/types/place';
import type { PlaceReportRequest, PolicyProposal, InfoProposal, ReportType } from '@/types/report';
import type { SizeCategory } from '@/types/user';
import { isServiceCategory } from '@/utils/hospital';
import { REPORT_TYPE_LABEL, sameSizes } from '@/utils/report';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';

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

/** 가능 / 불가 / 모름(null) 세 가지 */
type TriState = boolean | null;
const TRI_OPTIONS: { value: TriState; label: string }[] = [
  { value: true, label: '가능' },
  { value: false, label: '불가' },
  { value: null, label: '모름' },
];
const SIZE_OPTIONS: { value: SizeCategory; label: string }[] = [
  { value: 'SMALL', label: '소형견' },
  { value: 'MEDIUM', label: '중형견' },
  { value: 'LARGE', label: '대형견' },
];

const sizes = ref<SizeCategory[]>([]);
const maxWeight = ref('');
const indoor = ref<TriState>(null);
const outdoor = ref<TriState>(null);
const leashFree = ref<TriState>(null);
/** 가능·불가·모름 줄. 템플릿에서 ref를 바로 바꾸도록 ref 자체를 담는다 */
const triRows = [
  { key: 'indoor', label: '실내 동반', state: indoor, yes: '가능', no: '불가' },
  { key: 'outdoor', label: '야외 동반', state: outdoor, yes: '가능', no: '불가' },
  { key: 'leash', label: '목줄 프리존', state: leashFree, yes: '있음', no: '없음' },
];
const phone = ref('');
const operatingHours = ref('');
const description = ref('');

const validationMessage = ref('');
const submitErrorMessage = ref('');
const submitting = ref(false);
const submitted = ref(false);

/** 지금 장소 값으로 칸을 채운다. 야외·목줄 프리존은 공개된 값이 없어 "모름"에서 시작 */
const fillCurrentValues = (p: PlaceSearchItem) => {
  sizes.value = [...((p.allowedSizes ?? []) as SizeCategory[])];
  maxWeight.value = p.maxWeightLimitKg != null ? String(p.maxWeightLimitKg) : '';
  indoor.value = p.isIndoorAllowed ?? null;
  phone.value = p.phone ?? '';
  operatingHours.value = p.operatingHours ?? '';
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

const toggleSize = (size: SizeCategory) => {
  sizes.value = sizes.value.includes(size) ? sizes.value.filter((s) => s !== size) : [...sizes.value, size];
};

/** 지금 값과 달라진 동반 조건만 */
const changedPolicy = (): PolicyProposal | string => {
  const p = place.value!;
  const policy: PolicyProposal = {};
  if (!sameSizes(p.allowedSizes, sizes.value)) {
    if (sizes.value.length === 0) return '허용 크기를 하나 이상 골라 주세요. 동반을 받지 않게 됐다면 "폐업·동반 중단"으로 알려 주세요.';
    policy.allowedSizes = [...sizes.value];
  }
  const weightText = maxWeight.value.trim();
  const current = p.maxWeightLimitKg != null ? Number(p.maxWeightLimitKg) : null;
  if (weightText !== '') {
    const weight = Number(weightText);
    if (!Number.isFinite(weight) || weight < 0.1 || weight > 100) return '최대 체중은 0.1~100kg 사이로 적어 주세요.';
    if (weight !== current) policy.maxWeightKg = weight;
  }
  if (indoor.value !== null && indoor.value !== (p.isIndoorAllowed ?? null)) policy.indoorAllowed = indoor.value;
  if (outdoor.value !== null) policy.outdoorAllowed = outdoor.value;
  if (leashFree.value !== null) policy.leashFreeZone = leashFree.value;
  return policy;
};

/** 지금 값과 달라진 전화·운영시간만 */
const changedInfo = (): InfoProposal => {
  const p = place.value!;
  const info: InfoProposal = {};
  if (phone.value.trim() && phone.value.trim() !== (p.phone ?? '').trim()) info.phone = phone.value.trim();
  if (operatingHours.value.trim() && operatingHours.value.trim() !== (p.operatingHours ?? '').trim()) {
    info.operatingHours = operatingHours.value.trim();
  }
  return info;
};

const buildRequest = (): PlaceReportRequest | string => {
  const desc = description.value.trim() || undefined;
  if (type.value === 'POLICY') {
    const policy = changedPolicy();
    if (typeof policy === 'string') return policy;
    if (Object.keys(policy).length === 0) return '지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.';
    return { type: 'POLICY', policy, description: desc };
  }
  if (type.value === 'INFO') {
    const info = changedInfo();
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

      <!-- 동반 조건 -->
      <div v-if="type === 'POLICY'" class="space-y-4" data-testid="report-policy-form">
        <fieldset class="space-y-2">
          <legend class="text-sm font-bold text-stone-700">함께 갈 수 있는 크기</legend>
          <div class="flex flex-wrap gap-2">
            <label
              v-for="option in SIZE_OPTIONS"
              :key="option.value"
              class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full border text-sm cursor-pointer"
              :class="sizes.includes(option.value) ? 'bg-mint-50 border-mint-300 text-mint-700 font-bold' : 'border-stone-200 text-stone-600'"
            >
              <input type="checkbox" class="sr-only" :checked="sizes.includes(option.value)" @change="toggleSize(option.value)" />
              {{ option.label }}
            </label>
          </div>
        </fieldset>
        <label class="block space-y-1">
          <span class="text-sm font-bold text-stone-700">최대 체중 (kg)</span>
          <input
            v-model="maxWeight"
            type="number"
            inputmode="decimal"
            min="0.1"
            max="100"
            step="0.1"
            placeholder="모르면 비워 두세요"
            class="w-40 rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
            data-testid="report-max-weight"
          />
        </label>
        <div
          v-for="row in triRows"
          :key="row.key"
          class="flex flex-wrap items-center gap-2"
          role="radiogroup"
          :aria-label="row.label"
        >
          <span class="w-24 text-sm font-bold text-stone-700">{{ row.label }}</span>
          <button
            v-for="option in TRI_OPTIONS"
            :key="String(option.value)"
            type="button"
            role="radio"
            :aria-checked="row.state.value === option.value"
            class="px-3 py-1 rounded-full text-xs font-bold border transition"
            :class="row.state.value === option.value ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
            @click="row.state.value = option.value"
          >
            {{ option.value === null ? option.label : option.value ? row.yes : row.no }}
          </button>
        </div>
      </div>

      <!-- 전화·운영시간 -->
      <div v-else-if="type === 'INFO'" class="space-y-4" data-testid="report-info-form">
        <label class="block space-y-1">
          <span class="text-sm font-bold text-stone-700">전화번호</span>
          <input
            v-model="phone"
            type="tel"
            maxlength="30"
            class="w-full rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
            data-testid="report-phone"
          />
        </label>
        <label class="block space-y-1">
          <span class="text-sm font-bold text-stone-700">운영시간</span>
          <textarea
            v-model="operatingHours"
            maxlength="500"
            rows="3"
            class="w-full rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
            data-testid="report-hours"
          ></textarea>
        </label>
      </div>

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
