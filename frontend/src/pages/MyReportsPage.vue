<script setup lang="ts">
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import type { ApiResponse } from '@/types/api';
import type { PlaceReport, ReportStatus } from '@/types/report';
import { REPORT_STATUS_LABEL, REPORT_TYPE_LABEL, proposalLines } from '@/utils/report';
import BaseCard from '@/components/common/BaseCard.vue';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';

/** 내 제보 (TSK-FE-043): 확인 중 · 반영됨 · 반영 안 됨(사유) */
const router = useRouter();

const reports = ref<PlaceReport[]>([]);
const loading = ref(true);
const errorMessage = ref('');

const STATUS_CLASS: Record<ReportStatus, string> = {
  PENDING: 'bg-stone-100 text-stone-600 border-stone-200',
  APPROVED: 'bg-mint-50 text-mint-700 border-mint-200',
  REJECTED: 'bg-rose-50 text-rose-600 border-rose-200',
};

const formatDate = (value: string | null): string => {
  if (!value) return '';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleDateString('ko-KR');
};

const fetchReports = async () => {
  loading.value = true;
  errorMessage.value = '';
  try {
    const response = await apiClient.get<ApiResponse<PlaceReport[]>>('/users/me/reports');
    if (response.data?.success) {
      reports.value = Array.isArray(response.data.data) ? response.data.data : [];
    }
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, '내 제보를 불러오지 못했어요.');
  } finally {
    loading.value = false;
  }
};

const goToPlace = (placeId: string) => router.push({ name: 'PlaceDetail', params: { id: placeId } });

onMounted(fetchReports);
</script>

<template>
  <div class="space-y-6">
    <h1 class="text-2xl font-bold text-stone-800">📮 내 제보</h1>

    <LoadingSpinner v-if="loading" text="내 제보 불러오는 중..." />

    <ErrorMessage v-else-if="errorMessage" :message="errorMessage" illustrated />

    <EmptyState
      v-else-if="reports.length === 0"
      character="nabi-review"
      title="아직 보낸 제보가 없어요."
      description="장소 정보가 실제와 다르면 장소 화면 아래 '제보하기'로 알려 주세요."
    />

    <div v-else class="space-y-4">
      <BaseCard v-for="report in reports" :key="report.id" hoverable data-testid="my-report" @click="goToPlace(report.placeId)">
        <div class="space-y-2">
          <div class="flex items-center justify-between gap-2">
            <span class="font-bold text-stone-800 truncate">{{ report.placeName }}</span>
            <span
              class="shrink-0 text-xs font-bold px-2.5 py-0.5 rounded-full border"
              :class="STATUS_CLASS[report.status]"
              data-testid="my-report-status"
            >
              {{ REPORT_STATUS_LABEL[report.status] }}
            </span>
          </div>
          <p class="text-xs font-semibold text-amber-700">{{ REPORT_TYPE_LABEL[report.type] }}</p>
          <ul v-if="proposalLines(report.proposed).length > 0" class="text-sm text-stone-600 space-y-0.5">
            <li v-for="line in proposalLines(report.proposed)" :key="line">{{ line }}</li>
          </ul>
          <p v-if="report.description" class="text-sm text-stone-500 whitespace-pre-wrap">{{ report.description }}</p>
          <p
            v-if="report.status === 'REJECTED' && report.rejectReason"
            class="text-sm text-rose-600 p-2 rounded-xl bg-rose-50"
            data-testid="my-report-reason"
          >
            반영하지 않은 이유: {{ report.rejectReason }}
          </p>
          <p class="text-xs text-stone-400">
            {{ formatDate(report.createdAt) }} 보냄<template v-if="report.processedAt"> · {{ formatDate(report.processedAt) }} 처리</template>
          </p>
        </div>
      </BaseCard>
    </div>
  </div>
</template>
