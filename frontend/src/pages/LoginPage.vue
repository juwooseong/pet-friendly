<script setup lang="ts">
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { useAuthStore } from '@/stores/authStore';
import BaseInput from '@/components/common/BaseInput.vue';
import BaseButton from '@/components/common/BaseButton.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import apiClient, { extractErrorMessage } from '@/api/apiClient';

const router = useRouter();
const route = useRoute();

/** 로그인 뒤 돌아갈 곳: 로그인이 필요해 보낸 화면(?redirect=). 같은 사이트 경로만 따르고 나머지는 홈 */
const redirectTarget = () => {
  const redirect = route.query.redirect;
  return typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//') && !redirect.startsWith('/login')
    ? redirect
    : '/';
};
const authStore = useAuthStore();

const email = ref('');
const password = ref('');
const loading = ref(false);
const errorMessage = ref('');

const handleLogin = async () => {
  if (!email.value || !password.value) {
    errorMessage.value = '이메일과 비밀번호를 입력해주세요.';
    return;
  }

  loading.value = true;
  errorMessage.value = '';

  try {
    const response = await apiClient.post('/auth/login', {
      email: email.value,
      password: password.value,
    });

    if (response.data && response.data.success) {
      const { accessToken, user, requiresPasswordChange } = response.data.data;
      authStore.setAuth(accessToken, user, requiresPasswordChange);

      if (!requiresPasswordChange) {
        router.push(redirectTarget());
      }
      // requiresPasswordChange가 true이면 이동하지 않는다.
      // App.vue에 전역으로 마운트된 ForcePasswordChangeModal이 authStore 상태를 보고 자동으로 표시된다.
    } else {
      errorMessage.value = response.data.error || '로그인에 실패했습니다.';
    }
  } catch (err: any) {
    errorMessage.value = extractErrorMessage(err, '로그인 처리 중 오류가 발생했습니다.');
  } finally {
    loading.value = false;
  }
};
</script>

<template>
  <div class="space-y-6">
    <div class="text-center">
      <h2 class="text-2xl font-bold text-stone-800">반가워요!</h2>
      <p class="text-xs text-stone-500 mt-1">PetSpot 계정으로 로그인해주세요.</p>
    </div>

    <ErrorMessage v-if="errorMessage" :message="errorMessage" />

    <form @submit.prevent="handleLogin" class="space-y-4">
      <BaseInput
        v-model="email"
        label="이메일 주소"
        placeholder="example@petspot.com"
        type="email"
      />

      <BaseInput
        v-model="password"
        label="비밀번호"
        placeholder="••••••••"
        type="password"
      />

      <BaseButton type="submit" variant="primary" size="lg" :loading="loading" class="w-full mt-2">
        로그인
      </BaseButton>
    </form>

    <div class="flex justify-center gap-4 text-xs text-stone-500">
      <router-link to="/find-id" class="inline-block py-2 hover:underline hover:text-amber-600">아이디 찾기</router-link>
      <span class="text-stone-300">|</span>
      <router-link to="/find-password" class="inline-block py-2 hover:underline hover:text-amber-600">비밀번호 찾기</router-link>
    </div>

    <div class="text-center text-xs text-stone-500 pt-2 border-t border-stone-100">
      계정이 없으신가요?
      <router-link to="/signup" class="inline-block py-2 text-amber-600 font-bold hover:underline">회원가입하기</router-link>
    </div>
  </div>
</template>
