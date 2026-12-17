<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import { useAuthStore } from '@/stores/authStore';
import MainLayout from '@/layouts/MainLayout.vue';
import AuthLayout from '@/layouts/AuthLayout.vue';
import ForcePasswordChangeModal from '@/components/auth/ForcePasswordChangeModal.vue';

const route = useRoute();
const authStore = useAuthStore();

/** 앱 WebView 전용 화면(TSK-FE-046): 헤더·탭·강제 비밀번호 변경 레이어 없이 화면만 */
const isBare = computed(() => route.meta.layout === 'bare');

const layoutComponent = computed(() => {
  if (route.meta.layout === 'auth') {
    return AuthLayout;
  }
  return MainLayout;
});
</script>

<template>
  <router-view v-if="isBare" />
  <component v-else :is="layoutComponent">
    <!-- 같은 화면 안에서 주소만 바뀔 때(장소 상세 → 근처 동물병원 상세)도 화면을 새로 연다 (TSK-FE-039) -->
    <router-view :key="route.path" />
  </component>
  <!-- 강제 비밀번호 변경이 필요한 동안 전 화면을 덮는 레이어. 라우트와 무관하게 항상 최상단에 표시되며 닫을 수 없다. -->
  <ForcePasswordChangeModal v-if="authStore.requiresPasswordChange && !isBare" />
</template>

<style>
@import "@/css/variables.css";
</style>
