<script setup lang="ts">
import type { ReasonChip } from '@/utils/recommend';

/** 맞춤 추천 이유 태그 (TSK-FE-048). 방문자 기록은 상세의 방문자 기록과 같은 점선 앰버 */
defineProps<{ chips: ReasonChip[] }>();

const TONE_CLASS = {
  mint: 'bg-mint-50 text-mint-700 border-mint-200',
  amber: 'bg-amber-50 text-amber-700 border-amber-200',
  stone: 'bg-stone-100 text-stone-600 border-stone-200',
  visitor: 'bg-amber-50 text-amber-700 border-amber-300 border-dashed',
} as const;
</script>

<template>
  <div class="flex flex-wrap gap-1" data-testid="reason-chips">
    <span
      v-for="chip in chips"
      :key="chip.code"
      :class="['text-[11px] font-bold px-2 py-0.5 rounded-full border', TONE_CLASS[chip.tone]]"
    >
      {{ chip.label }}
    </span>
  </div>
</template>
