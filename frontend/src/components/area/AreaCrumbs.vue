<script setup lang="ts">
import type { Crumb } from '@/utils/area';

/** 지역 경로 (TSK-FE-051): 홈 › 서울 › 강남구 › 카페 */
defineProps<{ crumbs: Crumb[] }>();
</script>

<template>
  <nav aria-label="지역 경로" data-testid="area-crumbs">
    <ol class="flex flex-wrap items-center gap-1 text-xs text-stone-500">
      <li v-for="(crumb, i) in crumbs" :key="i" class="flex items-center gap-1">
        <i v-if="i > 0" class="ri-arrow-right-s-line text-stone-300" aria-hidden="true"></i>
        <router-link v-if="crumb.to" :to="crumb.to" class="hover:text-amber-600 hover:underline py-1">{{ crumb.label }}</router-link>
        <span v-else class="font-semibold text-stone-700" aria-current="page">{{ crumb.label }}</span>
      </li>
    </ol>
  </nav>
</template>
