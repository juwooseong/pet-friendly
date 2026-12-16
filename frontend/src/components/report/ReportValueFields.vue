<script setup lang="ts">
import type { SizeCategory } from '@/types/user';
import type { ReportFormValues, TriState } from '@/utils/report';

/**
 * 동반 조건·전화·운영시간 입력 칸 (TSK-FE-043 제보, TSK-FE-044 관리자 "고쳐서 승인" 공용).
 * 값 객체를 v-model로 받아 칸을 바로 고친다.
 */
defineProps<{ kind: 'POLICY' | 'INFO' }>();
const values = defineModel<ReportFormValues>({ required: true });

const SIZE_OPTIONS: { value: SizeCategory; label: string }[] = [
  { value: 'SMALL', label: '소형견' },
  { value: 'MEDIUM', label: '중형견' },
  { value: 'LARGE', label: '대형견' },
];
const TRI_VALUES: TriState[] = [true, false, null];
const TRI_ROWS: { key: 'indoor' | 'outdoor' | 'leashFree'; label: string; yes: string; no: string }[] = [
  { key: 'indoor', label: '실내 동반', yes: '가능', no: '불가' },
  { key: 'outdoor', label: '야외 동반', yes: '가능', no: '불가' },
  { key: 'leashFree', label: '목줄 프리존', yes: '있음', no: '없음' },
];

const toggleSize = (size: SizeCategory) => {
  const sizes = values.value.sizes;
  values.value.sizes = sizes.includes(size) ? sizes.filter((s) => s !== size) : [...sizes, size];
};
</script>

<template>
  <div v-if="kind === 'POLICY'" class="space-y-4" data-testid="report-policy-form">
    <fieldset class="space-y-2">
      <legend class="text-sm font-bold text-stone-700">함께 갈 수 있는 크기</legend>
      <div class="flex flex-wrap gap-2">
        <label
          v-for="option in SIZE_OPTIONS"
          :key="option.value"
          class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full border text-sm cursor-pointer"
          :class="values.sizes.includes(option.value) ? 'bg-mint-50 border-mint-300 text-mint-700 font-bold' : 'border-stone-200 text-stone-600'"
        >
          <input type="checkbox" class="sr-only" :checked="values.sizes.includes(option.value)" @change="toggleSize(option.value)" />
          {{ option.label }}
        </label>
      </div>
    </fieldset>
    <label class="block space-y-1">
      <span class="text-sm font-bold text-stone-700">최대 체중 (kg)</span>
      <input
        v-model="values.maxWeight"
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
    <div v-for="row in TRI_ROWS" :key="row.key" class="flex flex-wrap items-center gap-2" role="radiogroup" :aria-label="row.label">
      <span class="w-24 text-sm font-bold text-stone-700">{{ row.label }}</span>
      <button
        v-for="option in TRI_VALUES"
        :key="String(option)"
        type="button"
        role="radio"
        :aria-checked="values[row.key] === option"
        class="px-3 py-1 rounded-full text-xs font-bold border transition"
        :class="values[row.key] === option ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
        @click="values[row.key] = option"
      >
        {{ option === null ? '모름' : option ? row.yes : row.no }}
      </button>
    </div>
  </div>

  <div v-else class="space-y-4" data-testid="report-info-form">
    <label class="block space-y-1">
      <span class="text-sm font-bold text-stone-700">전화번호</span>
      <input
        v-model="values.phone"
        type="tel"
        maxlength="30"
        class="w-full rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
        data-testid="report-phone"
      />
    </label>
    <label class="block space-y-1">
      <span class="text-sm font-bold text-stone-700">운영시간</span>
      <textarea
        v-model="values.operatingHours"
        maxlength="500"
        rows="3"
        class="w-full rounded-xl border border-stone-200 p-2 text-sm focus:outline-none focus:ring-2 focus:ring-amber-300"
        data-testid="report-hours"
      ></textarea>
    </label>
  </div>
</template>
