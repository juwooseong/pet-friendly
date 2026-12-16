<script setup lang="ts">
import { computed, ref } from 'vue';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { AdminReport } from '@/types/report';
import {
  REPORT_STATUS_LABEL,
  REPORT_TYPE_LABEL,
  appliedChangeLines,
  compareRows,
  formFromProposal,
  formatFieldValue,
  infoFromForm,
  policyFromForm,
} from '@/utils/report';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import ReportValueFields from './ReportValueFields.vue';

/**
 * 관리자 제보 한 건 (TSK-FE-044): 지금 값과 제보 값을 나란히, 그대로 승인 / 고쳐서 승인 / 사유 적어 거절.
 * 처리하면 서버 응답(처리된 제보)을 processed로 알린다.
 */
const props = defineProps<{ report: AdminReport }>();
const emit = defineEmits<{ processed: [report: AdminReport] }>();

const rows = computed(() => compareRows(props.report));
const isPending = computed(() => props.report.status === 'PENDING');
const canEdit = computed(() => props.report.type !== 'CLOSED');

type Mode = 'view' | 'edit' | 'reject';
const mode = ref<Mode>('view');
const form = ref(formFromProposal(props.report.proposed));
const reason = ref('');
const working = ref(false);
const errorMessage = ref('');

const formatDate = (value: string | null) => (value ? new Date(value).toLocaleDateString('ko-KR') : '');

const openEdit = () => {
  form.value = formFromProposal(props.report.proposed);
  errorMessage.value = '';
  mode.value = 'edit';
};
const openReject = () => {
  errorMessage.value = '';
  mode.value = 'reject';
};

const send = async (path: 'approve' | 'reject', body?: unknown) => {
  working.value = true;
  errorMessage.value = '';
  try {
    const response = await apiClient.post<{ data: AdminReport }>(`/admin/reports/${props.report.id}/${path}`, body);
    emit('processed', response.data.data);
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
  } finally {
    working.value = false;
  }
};

const approveAsIs = () => send('approve');

/** 넣은 칸만 반영할 값으로 보낸다 (관리자는 비교 기준 없이) */
const approveEdited = () => {
  const values = props.report.type === 'POLICY' ? policyFromForm(form.value) : infoFromForm(form.value);
  if (typeof values === 'string') {
    errorMessage.value = values;
    return;
  }
  if (Object.keys(values).length === 0) {
    errorMessage.value = '반영할 값을 하나 이상 넣어 주세요.';
    return;
  }
  send('approve', props.report.type === 'POLICY' ? { policy: values } : { info: values });
};

const reject = () => {
  if (!reason.value.trim()) {
    errorMessage.value = '반영하지 않는 이유를 적어 주세요. 제보한 분에게 보여요.';
    return;
  }
  return send('reject', { reason: reason.value.trim() });
};
</script>

<template>
  <article class="bg-white p-5 rounded-3xl border border-stone-100 shadow-sm space-y-4" data-testid="admin-report">
    <header class="flex flex-wrap items-start justify-between gap-2">
      <div class="min-w-0">
        <router-link
          :to="{ name: 'PlaceDetail', params: { id: report.place.id } }"
          class="font-extrabold text-stone-800 hover:underline"
        >
          {{ report.place.name }}
        </router-link>
        <p class="text-xs text-stone-500 truncate">{{ report.place.categoryName }} · {{ report.place.address }}</p>
      </div>
      <span class="shrink-0 text-xs font-bold px-2.5 py-0.5 rounded-full bg-amber-50 text-amber-700 border border-amber-200">
        {{ REPORT_TYPE_LABEL[report.type] }}
      </span>
    </header>

    <p class="text-xs text-stone-500">
      {{ report.reporterNickname }}님 · {{ formatDate(report.createdAt) }} 제보
      <template v-if="!isPending"> · {{ REPORT_STATUS_LABEL[report.status] }} {{ formatDate(report.processedAt) }}</template>
    </p>

    <!-- 지금 값 ↔ 제보 값 -->
    <table class="w-full text-sm" data-testid="admin-report-compare">
      <thead>
        <tr class="text-xs text-stone-500 text-left">
          <th class="py-1 pr-2 font-semibold w-28">항목</th>
          <th class="py-1 pr-2 font-semibold">지금</th>
          <th class="py-1 font-semibold">제보</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.field" class="border-t border-stone-100 align-top">
          <td class="py-1.5 pr-2 text-stone-500">{{ row.label }}</td>
          <td class="py-1.5 pr-2 text-stone-600 whitespace-pre-line">{{ row.current }}</td>
          <td class="py-1.5 whitespace-pre-line" :class="row.changed ? 'font-bold text-amber-700' : 'text-stone-500'">{{ row.proposed }}</td>
        </tr>
      </tbody>
    </table>
    <p v-if="report.type === 'POLICY'" class="text-[11px] text-stone-400">
      지금 동반 조건 출처: {{ formatFieldValue('petPolicySource', report.place.petPolicySource) }}
    </p>

    <p v-if="report.description" class="text-sm text-stone-600 p-3 rounded-2xl bg-stone-50 whitespace-pre-wrap">“{{ report.description }}”</p>

    <!-- 처리된 제보: 결과 -->
    <ul v-if="report.status === 'APPROVED'" class="text-xs text-mint-700 space-y-0.5" data-testid="admin-report-applied">
      <li v-for="line in appliedChangeLines(report.appliedChanges)" :key="line">{{ line }}</li>
    </ul>
    <p v-if="report.status === 'REJECTED'" class="text-xs text-rose-600">반영하지 않은 이유: {{ report.rejectReason }}</p>

    <!-- 대기 중: 처리 -->
    <template v-if="isPending">
      <div v-if="mode === 'edit'" class="p-4 rounded-2xl border border-dashed border-amber-300 space-y-3" data-testid="admin-report-edit">
        <p class="text-xs font-bold text-amber-700">반영할 값으로 고쳐 주세요 (넣은 칸만 바뀌어요)</p>
        <ReportValueFields v-model="form" :kind="report.type === 'POLICY' ? 'POLICY' : 'INFO'" />
      </div>
      <label v-if="mode === 'reject'" class="block space-y-1" data-testid="admin-report-reject">
        <span class="text-xs font-bold text-stone-600">반영하지 않는 이유 (제보한 분에게 보여요)</span>
        <textarea
          v-model="reason"
          maxlength="500"
          rows="2"
          class="w-full rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
        ></textarea>
      </label>

      <ErrorMessage v-if="errorMessage" :message="errorMessage" />

      <div class="flex flex-wrap justify-end gap-2">
        <template v-if="mode === 'view'">
          <button type="button" class="px-3 py-2 rounded-xl text-sm font-bold border border-stone-200 text-stone-600 hover:bg-stone-50" @click="openReject">
            거절
          </button>
          <button
            v-if="canEdit"
            type="button"
            class="px-3 py-2 rounded-xl text-sm font-bold border border-amber-300 text-amber-700 hover:bg-amber-50"
            @click="openEdit"
          >
            고쳐서 승인
          </button>
          <button
            type="button"
            :disabled="working"
            class="px-3 py-2 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600 disabled:opacity-50"
            @click="approveAsIs"
          >
            {{ report.type === 'CLOSED' ? '승인 (숨기기)' : '그대로 승인' }}
          </button>
        </template>
        <template v-else>
          <button type="button" class="px-3 py-2 rounded-xl text-sm font-bold border border-stone-200 text-stone-600 hover:bg-stone-50" @click="mode = 'view'; errorMessage = ''">
            취소
          </button>
          <button
            v-if="mode === 'edit'"
            type="button"
            :disabled="working"
            class="px-3 py-2 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600 disabled:opacity-50"
            @click="approveEdited"
          >
            이 값으로 승인
          </button>
          <button
            v-else
            type="button"
            :disabled="working"
            class="px-3 py-2 rounded-xl text-sm font-bold bg-rose-500 text-white hover:bg-rose-600 disabled:opacity-50"
            @click="reject"
          >
            거절하기
          </button>
        </template>
      </div>
    </template>
  </article>
</template>
