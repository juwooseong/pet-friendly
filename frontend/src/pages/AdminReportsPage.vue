<script setup lang="ts">
import { ref, onMounted } from 'vue';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse, PageResponse } from '@/types/api';
import type { AdminReport, ReportStatus } from '@/types/report';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import AdminReportCard from '@/components/report/AdminReportCard.vue';

/**
 * 관리자 제보 처리 (TSK-FE-044, ADR-018). 승인한 것만 장소에 반영된다.
 * 대기 중은 오래된 것부터, 처리된 것은 최근 처리 순 (서버 정렬).
 */
const PAGE_SIZE = 20;
const TABS: { status: ReportStatus; label: string }[] = [
  { status: 'PENDING', label: '대기' },
  { status: 'APPROVED', label: '반영함' },
  { status: 'REJECTED', label: '반영 안 함' },
];

const status = ref<ReportStatus>('PENDING');
const reports = ref<AdminReport[]>([]);
const page = ref(0);
const hasNext = ref(false);
const pendingCount = ref<number | null>(null);
const loading = ref(true);
const loadingMore = ref(false);
const errorMessage = ref('');
const notice = ref('');

const fetchPage = async (nextPage: number) => {
  const response = await apiClient.get<ApiResponse<PageResponse<AdminReport>>>('/admin/reports', {
    params: { status: status.value, page: nextPage, size: PAGE_SIZE },
  });
  const data = response.data.data!;
  reports.value = nextPage === 0 ? data.content : [...reports.value, ...data.content];
  page.value = nextPage;
  hasNext.value = data.hasNext;
  if (status.value === 'PENDING') pendingCount.value = data.totalElements;
};

const load = async () => {
  loading.value = true;
  errorMessage.value = '';
  try {
    await fetchPage(0);
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '제보 목록을 불러오지 못했어요.');
  } finally {
    loading.value = false;
  }
};

const loadMore = async () => {
  loadingMore.value = true;
  try {
    await fetchPage(page.value + 1);
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '제보 목록을 더 불러오지 못했어요.');
  } finally {
    loadingMore.value = false;
  }
};

const selectTab = (next: ReportStatus) => {
  if (status.value === next) return;
  status.value = next;
  notice.value = '';
  load();
};

/** 처리한 제보는 대기 목록에서 빼고 대기 수를 줄인다 */
const onProcessed = (processed: AdminReport) => {
  reports.value = reports.value.filter((r) => r.id !== processed.id);
  if (pendingCount.value != null) pendingCount.value = Math.max(0, pendingCount.value - 1);
  notice.value = processed.status === 'APPROVED'
    ? `"${processed.place.name}" 제보를 반영했어요.`
    : `"${processed.place.name}" 제보를 반영하지 않았어요.`;
};

onMounted(load);
</script>

<template>
  <div class="space-y-6 max-w-3xl mx-auto">
    <div class="space-y-1">
      <h1 class="text-2xl font-bold text-stone-800">제보 처리</h1>
      <p class="text-sm text-stone-500">승인한 값만 장소에 반영되고, 공공데이터 갱신이 덮어쓰지 않아요.</p>
    </div>

    <div class="flex gap-2" role="tablist" aria-label="제보 상태">
      <button
        v-for="tab in TABS"
        :key="tab.status"
        type="button"
        role="tab"
        :aria-selected="status === tab.status"
        class="px-4 py-2 rounded-full text-sm font-bold border transition"
        :class="status === tab.status ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
        @click="selectTab(tab.status)"
      >
        {{ tab.label }}
        <span v-if="tab.status === 'PENDING' && pendingCount != null" class="ml-1" data-testid="pending-count">{{ pendingCount }}</span>
      </button>
    </div>

    <p v-if="notice" class="text-sm font-semibold text-mint-700 p-3 rounded-2xl bg-mint-50 border border-mint-200" role="status">
      {{ notice }}
    </p>

    <LoadingSpinner v-if="loading" text="제보 불러오는 중..." />
    <ErrorMessage v-else-if="errorMessage" :message="errorMessage" illustrated />
    <EmptyState
      v-else-if="reports.length === 0"
      character="nabi-review"
      :title="status === 'PENDING' ? '확인할 제보가 없어요.' : '아직 처리한 제보가 없어요.'"
      description="새 제보가 들어오면 여기에 보여요."
    />
    <div v-else class="space-y-4">
      <AdminReportCard v-for="report in reports" :key="report.id" :report="report" @processed="onProcessed" />
      <button
        v-if="hasNext"
        type="button"
        :disabled="loadingMore"
        class="w-full py-3 rounded-2xl border border-stone-200 text-sm font-bold text-stone-600 hover:bg-stone-50 disabled:opacity-50"
        @click="loadMore"
      >
        {{ loadingMore ? '불러오는 중...' : '더 보기' }}
      </button>
    </div>
  </div>
</template>
