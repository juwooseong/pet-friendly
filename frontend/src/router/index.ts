import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router';
import { useAuthStore } from '@/stores/authStore';

const routes: Array<RouteRecordRaw> = [
  {
    path: '/',
    name: 'Home',
    component: () => import('@/pages/HomePage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/pages/LoginPage.vue'),
    meta: { layout: 'auth' },
  },
  {
    path: '/signup',
    name: 'Signup',
    component: () => import('@/pages/SignupPage.vue'),
    meta: { layout: 'auth' },
  },
  {
    path: '/find-id',
    name: 'FindId',
    component: () => import('@/pages/FindIdPage.vue'),
    meta: { layout: 'auth' },
  },
  {
    path: '/find-password',
    name: 'FindPassword',
    component: () => import('@/pages/FindPasswordPage.vue'),
    meta: { layout: 'auth' },
  },
  {
    // 비밀번호 찾기 메일의 재설정 링크 (TSK-SEC-003)
    path: '/reset-password',
    name: 'ResetPassword',
    component: () => import('@/pages/ResetPasswordPage.vue'),
    meta: { layout: 'auth' },
  },
  {
    path: '/search',
    name: 'Search',
    component: () => import('@/pages/SearchPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/place/:id',
    name: 'PlaceDetail',
    component: () => import('@/pages/PlaceDetailPage.vue'),
    meta: { layout: 'main' },
  },
  {
    // 맞춤 추천 전체 보기: 홈의 "전체 10곳" (TSK-FE-048)
    path: '/recommendations',
    name: 'Recommendations',
    component: () => import('@/pages/RecommendationsPage.vue'),
    meta: { layout: 'main' },
  },
  {
    // 지역 모음 (TSK-FE-051, ADR-022): 영문 주소. 둘째 칸이 유형 slug면 시도 전체 모음, 아니면 시군구 둘러보기
    path: '/area',
    name: 'AreaIndex',
    component: () => import('@/pages/AreaHubPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/area/:sido',
    name: 'AreaSido',
    component: () => import('@/pages/AreaHubPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/area/:sido/:type(cafe|hotel|park|culture|shopping|hospital|salon)',
    name: 'AreaSidoType',
    component: () => import('@/pages/AreaPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/area/:sido/:sigungu',
    name: 'AreaSigungu',
    component: () => import('@/pages/AreaHubPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/area/:sido/:sigungu/:type',
    name: 'AreaSigunguType',
    component: () => import('@/pages/AreaPage.vue'),
    meta: { layout: 'main' },
  },
  {
    // 산책 예보: 오늘·내일·모레 (TSK-FE-041)
    path: '/walk',
    name: 'Walk',
    component: () => import('@/pages/WalkPage.vue'),
    meta: { layout: 'main' },
  },
  {
    path: '/map',
    name: 'Map',
    component: () => import('@/pages/MapPage.vue'),
    meta: { layout: 'main' },
  },
  {
    // 앱 지도 탭이 WebView로 여는 지도만 있는 화면 (TSK-FE-046). 웹 메뉴에서는 링크하지 않는다
    path: '/embed/map',
    name: 'EmbedMap',
    component: () => import('@/pages/EmbedMapPage.vue'),
    meta: { layout: 'bare' },
  },
  {
    path: '/mypage',
    name: 'MyPage',
    component: () => import('@/pages/MyPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    path: '/pets',
    name: 'Pets',
    component: () => import('@/pages/PetPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    path: '/favorites',
    name: 'Favorites',
    component: () => import('@/pages/FavoritesPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    path: '/mypage/reviews',
    name: 'MyReviews',
    component: () => import('@/pages/MyReviewsPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    // 정보 수정 제보 (TSK-FE-043)
    path: '/place/:id/report',
    name: 'PlaceReport',
    component: () => import('@/pages/PlaceReportPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    path: '/mypage/reports',
    name: 'MyReports',
    component: () => import('@/pages/MyReportsPage.vue'),
    meta: { layout: 'main', requiresAuth: true },
  },
  {
    // 관리자 제보 처리 (TSK-FE-044). 관리자가 아니면 홈으로
    path: '/admin/reports',
    name: 'AdminReports',
    component: () => import('@/pages/AdminReportsPage.vue'),
    meta: { layout: 'main', requiresAuth: true, requiresAdmin: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/pages/NotFoundPage.vue'),
    meta: { layout: 'auth' },
  },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  // 뒤로/앞으로 가기는 이전 스크롤 위치로(장소 탐색은 결과가 스토어에 남아 있어 바로 복원됨), 새 화면은 맨 위에서 시작
  scrollBehavior: (_to, _from, savedPosition) => savedPosition ?? { top: 0 },
});

/** 강제 비밀번호 변경 상태에서도 접근을 허용하는 라우트 이름 목록 (로그인/로그아웃은 라우트 이동 없이도 항상 가능) */
// 재설정 링크는 메일에서 바로 열리므로 이 브라우저의 강제 변경 상태와 관계없이 열 수 있어야 한다 (TSK-SEC-003)
// 앱 지도(EmbedMap)는 로그인과 상관없는 화면이라 막지 않는다 (TSK-FE-046)
const ALLOWED_ROUTE_NAMES_WHILE_PASSWORD_CHANGE_REQUIRED = ['Login', 'ResetPassword', 'EmbedMap'];

router.beforeEach((to, from, next) => {
  const authStore = useAuthStore();

  if (
    authStore.requiresPasswordChange &&
    !ALLOWED_ROUTE_NAMES_WHILE_PASSWORD_CHANGE_REQUIRED.includes(to.name as string)
  ) {
    // 이미 앱 내부에 있었다면(뒤로가기/링크 클릭 등) 이동을 취소해 현재 화면(및 그 위의 강제 변경 레이어)을 유지한다.
    // 새로고침/URL 직접 입력 등 진입점이 없는 경우에만 로그인 화면으로 보낸다.
    if (from.name) {
      next(false);
    } else {
      next({ name: 'Login' });
    }
    return;
  }

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    next({ name: 'Login', query: { redirect: to.fullPath } });
  } else if (to.meta.requiresAdmin && !authStore.isAdmin) {
    next({ name: 'Home' });
  } else {
    next();
  }
});

/** index.html 기본 제목. 장소 상세처럼 제목을 바꾸는 화면에서 나오면 되돌린다 */
export const DEFAULT_TITLE = 'PetSpot 펫스팟 - 애견동반 카페·숙소·공원 찾기';

router.afterEach((to, from) => {
  // 첫 화면은 서버가 넣은 제목(장소 상세는 SSI)을 그대로 둔다
  if (from.name) document.title = DEFAULT_TITLE;
});

export default router;
