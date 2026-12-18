<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount } from 'vue';
import { formatRating } from '@/utils/rating';
import { KCISA_SOURCE, MOIS_SOURCE, formatSourceDate, imageFitClass, placeSourceName, isHttpUrl, isNoDerivativeLicense, kakaoDirectionsUrl, koglLicenseLabel } from '@/utils/publicData';
import { useRoute, useRouter } from 'vue-router';
import apiClient, { extractErrorMessage } from '@/api/apiClient';
import { useAuthStore } from '@/stores/authStore';
import type { ApiResponse, PageResponse } from '@/types/api';
import type { PlaceConfirmation, PlaceGalleryImage, PlaceSearchItem } from '@/types/place';
import { useFavoriteStore } from '@/stores/favoriteStore';
import type { Review, ReviewImageUpload, VisitIndoor } from '@/types/review';
import { usePetStore } from '@/stores/petStore';
import { reviewVisitChips, visitDetailParts, visitSizeText } from '@/utils/visit';
import { sharePlace } from '@/utils/kakaoShare';
import { trackEvent } from '@/utils/analytics';
import { STALE_HINT, STALE_LABEL, lastCheckedLine } from '@/utils/freshness';
import { reviewImageProblem, shrinkReviewImage } from '@/utils/reviewImage';
import LoadingSpinner from '@/components/common/LoadingSpinner.vue';
import ErrorMessage from '@/components/common/ErrorMessage.vue';
import EmptyState from '@/components/common/EmptyState.vue';
import CharacterIllust from '@/components/common/CharacterIllust.vue';
import PlaceLocationMap from '@/components/common/PlaceLocationMap.vue';
import PhotoViewer from '@/components/common/PhotoViewer.vue';
import PlaceAreaCrumbs from '@/components/area/PlaceAreaCrumbs.vue';
import { placeDocTitle } from '@/utils/area';
import type { PlaceArea } from '@/types/area';
import { isOpen24Hours, isServiceCategory, parseHospitalHours, telHref } from '@/utils/hospital';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const placeId = route.params.id as string;

const place = ref<PlaceSearchItem | null>(null);
const loading = ref(true);
const notFound = ref(false);
const errorMessage = ref('');
const imageLoadError = ref(false);

/**
 * 반려동물 동반 수칙: allowedSizes, maxWeightLimitKg, isIndoorAllowed(TSK-BE-031), petPolicyDetail.
 * 실외 동반·목줄 자유구역은 근거 데이터가 없어 API에 없다.
 */
const policyDetail = computed(() => place.value?.petPolicyDetail ?? {});

/** 반려동물 동반 조건 배지 (근거가 있는 항목만, null=정보 없음은 표시하지 않음) */
const petRequirementBadges = computed(() => {
  const d = policyDetail.value;
  const badges: string[] = [];
  if (d.accompanyScope === 'ALL_AREAS') badges.push('전 구역 동반 가능');
  if (d.accompanyScope === 'PARTIAL_AREAS') badges.push('일부 구역만 동반 가능');
  if (place.value?.isIndoorAllowed === true) badges.push('실내 동반 가능');
  if (place.value?.isIndoorAllowed === false) badges.push('실내 출입 불가');
  if (d.leashRequired) badges.push('목줄 필수');
  if (d.carrierRequired) badges.push('이동장·유모차 필요');
  if (d.vaccinationRequired) badges.push('예방접종 필수');
  if (d.muzzleRequiredForDangerousDogs) badges.push('맹견 입마개 필수');
  if (d.maxPetCount) badges.push(`최대 ${d.maxPetCount}마리`);
  return badges;
});

/** 반려견 편의시설·품목 (원문) */
const petAmenities = computed(() => {
  const d = policyDetail.value;
  return [
    { label: '구비 시설', value: d.facilities },
    { label: '비치 품목', value: d.furnishedItems },
    { label: '구매 가능', value: d.purchasableItems },
    { label: '대여 가능', value: d.rentalItems },
  ].filter((item): item is { label: string; value: string } => !!item.value);
});

/** 동반 조건 아래 나비 한 줄 안내 (TSK-FE-029, FE-033: 말풍선 → 얼굴 아이콘 + 짧은 글) - 정보가 있어도 없어도 "확인부터 해요" */
const policySpeech = computed(() => {
  if (hasPetPolicyInfo.value) return '공식 정보도 바뀔 수 있어요. 가기 전에 한 번 더, 확인부터 해요.';
  if (place.value?.phone) return '동반 조건이 아직 등록되지 않았어요. 가기 전에 전화로 확인부터 해요.';
  return '동반 조건이 아직 등록되지 않았어요. 다녀오시면 리뷰로 알려 주세요.';
});

const hasPetPolicyInfo = computed(
  () =>
    !!place.value &&
    ((place.value.allowedSizes?.length ?? 0) > 0 ||
      place.value.maxWeightLimitKg != null ||
      petRequirementBadges.value.length > 0 ||
      !!policyDetail.value.allowedPetsText ||
      !!policyDetail.value.etcText)
);

/**
 * 동물병원·미용 (TSK-FE-039): 동반 조건이 아니라 영업 정보를 보여 준다.
 * 진료 시간은 문화정보원 자료에서 붙인 평문이라 바뀌었을 수 있다.
 */
const isServicePlace = computed(() => isServiceCategory(place.value?.category));
/** 미용 (TSK-DATA-019): 같은 영업 정보 영역을 쓰되 "진료" 대신 "영업"으로 부른다. 영업 시간 자료는 아직 없다 */
const isSalon = computed(() => place.value?.category === 'SALON');
const serviceHoursWord = computed(() => (isSalon.value ? '영업 시간' : '진료 시간'));
const hospitalHours = computed(() => parseHospitalHours(place.value?.operatingHours));
const open24Hours = computed(() => isOpen24Hours(place.value?.operatingHours));
const phoneHref = computed(() => telHref(place.value?.phone));

/** 근처 동물병원 가까운 3곳 (TSK-FE-039). 반경 안에 없거나 불러오지 못하면 영역을 숨긴다 */
const NEARBY_HOSPITAL_RADIUS_KM = 5;
const NEARBY_HOSPITAL_COUNT = 3;
const nearbyHospitals = ref<PlaceSearchItem[]>([]);
const fetchNearbyHospitals = async () => {
  if (!place.value) return;
  try {
    const response = await apiClient.get<ApiResponse<PageResponse<PlaceSearchItem>>>('/places/search', {
      params: {
        category: 'HOSPITAL',
        latitude: place.value.latitude,
        longitude: place.value.longitude,
        radiusKm: NEARBY_HOSPITAL_RADIUS_KM,
        page: 0,
        // 이 장소가 병원이면 자기 자신이 첫째로 오므로 한 곳 더 받는다
        size: NEARBY_HOSPITAL_COUNT + 1,
      },
    });
    const content = response.data?.data?.content ?? [];
    nearbyHospitals.value = content.filter((item) => item.id !== placeId).slice(0, NEARBY_HOSPITAL_COUNT);
  } catch (err) {
    console.error('Failed to fetch nearby hospitals:', err);
    nearbyHospitals.value = [];
  }
};

/** 사진: 상세 사진(detailImage2)이 있으면 그 목록, 없으면 대표 이미지 1장, 그것도 없으면 방문자 사진 1장 (TSK-FE-036) */
const selectedImageIndex = ref(0);
const galleryImages = computed<PlaceGalleryImage[]>(() => {
  if (!place.value) return [];
  const gallery = place.value.galleryImages;
  if (gallery && gallery.length > 0) return gallery;
  if (!place.value.imageUrl) {
    const visitorUrl = place.value.reviewImageUrl;
    if (!visitorUrl) return [];
    return [{ url: visitorUrl, thumbnailUrl: place.value.reviewThumbnailUrl ?? visitorUrl, visitor: true }];
  }
  return [
    {
      url: place.value.imageUrl,
      thumbnailUrl: place.value.imageUrl,
      copyrightType: place.value.imageCopyrightType ?? undefined,
    },
  ];
});
/** 큰 화면에 보여줄 사진. 출처 문구의 공공누리 유형도 이 사진 기준으로 표시한다(사진마다 유형이 다를 수 있음) */
const currentImage = computed(() => galleryImages.value[selectedImageIndex.value] ?? null);
/** 썸네일 클릭 - 이전 사진의 로드 실패 상태를 지워야 새 사진이 다시 표시된다 */
const selectImage = (index: number) => {
  selectedImageIndex.value = index;
  imageLoadError.value = false;
};
/** 사진 크게 보기 팝업 (TSK-FE-032) */
const viewerOpen = ref(false);
/** 공공데이터 출처 기관 (TSK-FE-037). 직접 등록한 장소는 null이라 출처를 표시하지 않는다 */
const sourceName = computed(() => (place.value ? placeSourceName(place.value) : null));
const isPublicDataPlace = computed(() => sourceName.value !== null);

/**
 * 공공데이터 출처 문구 (상세 화면·크게 보기 팝업 공용). 직접 등록한 장소는 빈 문자열.
 * - 관광공사: 공공누리 유형을 함께 (ADR-012)
 * - 문화정보원: 이용 조건 제한이 없어 유형 대신 정보 기준일(최종작성일)을 함께 (ADR-016, 오래된 정보일 수 있음을 알림)
 */
const imageSourceText = computed(() => {
  if (!place.value || !sourceName.value) return '';
  // 사진 대신 위치 지도(TSK-FE-035)나 방문자 사진(TSK-FE-036)을 보여 줄 때는 출처 기관의 사진이 아니므로 "정보 출처"만
  const showsOfficialPhoto = currentImage.value && !currentImage.value.visitor && !imageLoadError.value;
  const label = showsOfficialPhoto ? '사진·정보 출처' : '정보 출처';
  if (sourceName.value === MOIS_SOURCE) {
    // 병원 이름·주소·전화는 행정안전부, 진료 시간은 문화정보원 자료 (ADR-017)
    return `${label}: ${MOIS_SOURCE}${place.value.operatingHours ? ` · 진료 시간 ${KCISA_SOURCE}` : ''}`;
  }
  if (sourceName.value === KCISA_SOURCE) {
    const date = formatSourceDate(place.value.sourceUpdatedAt);
    return `${label}: ${KCISA_SOURCE}${date ? ` · 정보 기준일 ${date}` : ''}`;
  }
  const type = currentImage.value?.copyrightType ?? place.value.imageCopyrightType;
  return `${label}: ${sourceName.value} · ${koglLicenseLabel(type)}`;
});
/** 크게 보기 팝업 아래 문구: 방문자 사진이면 그 사실을 먼저 알린다 */
const viewerCaption = computed(() =>
  currentImage.value?.visitor ? ['방문자 사진', imageSourceText.value].filter(Boolean).join(' · ') : imageSourceText.value
);
/** 서버에서 http(s)만 저장하지만, 화면에서도 한 번 더 확인해 javascript: 같은 값이 링크로 걸리지 않게 한다 */
const homepageUrl = computed(() => {
  const homepage = place.value?.detailInfo?.homepage;
  return isHttpUrl(homepage) ? homepage : null;
});
/** 부가 정보 중 값이 있는 항목만 표시 (상세 화면 첫 조회 때 TourAPI에서 채워짐) */
const extraInfoItems = computed(() => {
  const info = place.value?.detailInfo;
  if (!info) return [];
  return [
    { icon: 'ri-parking-box-line', label: '주차', value: info.parking },
    { icon: 'ri-customer-service-2-line', label: '문의', value: info.infoCenter },
    { icon: 'ri-walk-line', label: '유모차', value: info.babyCarriage },
    { icon: 'ri-ticket-2-line', label: '이용 요금', value: info.useFee },
  ].filter((item): item is { icon: string; label: string; value: string } => !!item.value);
});
/** 카카오맵 길찾기 (기존 좌표 숫자 표시를 대체, 별도 API 호출 없음) */
const directionsUrl = computed(() =>
  place.value ? kakaoDirectionsUrl(place.value.name, place.value.latitude, place.value.longitude) : ''
);

const favoriteStore = useFavoriteStore();
const isFavorited = computed(() => authStore.isAuthenticated && favoriteStore.isFavorited(placeId));
const favoriteActionLoading = ref(false);
const favoriteErrorMessage = ref('');

/** 카카오톡 공유 (TSK-FE-045). 카카오 공유를 못 쓰면 기기 공유 창이나 링크 복사로 대신하고 결과를 짧게 알린다 */
const shareNotice = ref('');
const sharing = ref(false);
let shareNoticeTimer: ReturnType<typeof setTimeout> | undefined;
const shareThisPlace = async () => {
  if (!place.value || sharing.value) return;
  sharing.value = true;
  try {
    const result = await sharePlace(place.value);
    if (result !== 'failed' && result !== 'cancelled') trackEvent('share', { placeId, method: result });
    const message =
      result === 'copied' ? '링크를 복사했어요. 원하는 곳에 붙여 넣어 주세요.'
      : result === 'failed' ? '공유하지 못했어요. 주소창의 링크를 복사해 주세요.'
      : '';
    shareNotice.value = message;
    clearTimeout(shareNoticeTimer);
    if (message) shareNoticeTimer = setTimeout(() => (shareNotice.value = ''), 4000);
  } finally {
    sharing.value = false;
  }
};

/**
 * 정보 최신성 (TSK-FE-047): 마지막 확인일과 "아직 그대로인가요?".
 * 그대로예요 → POST /places/{id}/confirmations(로그인, 장소당 하루 1번), 달라졌어요 → 제보 화면.
 */
const lastCheckedText = computed(() => (place.value ? lastCheckedLine(place.value) : ''));
const confirmLoading = ref(false);
/** 'done' 확인 반영 / 'already' 오늘 이미 확인함 */
const confirmResult = ref<'done' | 'already' | null>(null);
const confirmErrorMessage = ref('');

const confirmStillSame = async () => {
  if (!authStore.isAuthenticated) {
    router.push({ name: 'Login', query: { redirect: route.fullPath } });
    return;
  }
  if (confirmLoading.value || !place.value) return;
  confirmLoading.value = true;
  confirmErrorMessage.value = '';
  try {
    const response = await apiClient.post<ApiResponse<PlaceConfirmation>>(`/places/${placeId}/confirmations`);
    const result = response.data?.data;
    if (result && place.value) {
      place.value = { ...place.value, lastCheckedAt: result.lastCheckedAt, lastCheckedBy: result.lastCheckedBy, stale: result.stale };
      confirmResult.value = result.alreadyConfirmedToday ? 'already' : 'done';
      if (!result.alreadyConfirmedToday) trackEvent('place-confirm', { placeId });
    }
  } catch (err) {
    confirmErrorMessage.value = extractErrorMessage(err, '확인을 보내지 못했어요. 잠시 후 다시 눌러 주세요.');
  } finally {
    confirmLoading.value = false;
  }
};

const onAreaLoaded = (area: PlaceArea) => {
  if (place.value) document.title = placeDocTitle(place.value, area);
};

const goToReport = () => router.push({ name: 'PlaceReport', params: { id: placeId } });

const sizeLabel = (size: string): string => {
  if (size === 'SMALL') return '소형견';
  if (size === 'MEDIUM') return '중형견';
  if (size === 'LARGE') return '대형견';
  return size;
};

const fetchPlaceDetail = async () => {
  loading.value = true;
  notFound.value = false;
  errorMessage.value = '';
  imageLoadError.value = false;
  selectedImageIndex.value = 0;
  try {
    const response = await apiClient.get<ApiResponse<PlaceSearchItem>>(`/places/${placeId}`);
    if (response.data && response.data.success) {
      place.value = response.data.data;
      // 브라우저 탭·자바스크립트를 실행하는 검색 로봇용. 첫 HTML의 제목은 서버가 넣는다 (SeoService.placeHead)
      // 지역을 받으면(PlaceAreaCrumbs) "… - 서울 강남구 애견동반 카페 | …"로 바꾼다 (TSK-FE-052)
      document.title = placeDocTitle(place.value, null);
    }
  } catch (err: any) {
    if (err?.response?.status === 404) {
      notFound.value = true;
    } else {
      errorMessage.value = extractErrorMessage(err, '장소 정보를 불러오는 중 오류가 발생했습니다.');
    }
  } finally {
    loading.value = false;
  }
};

/**
 * 현재 장소의 즐겨찾기 여부 (TSK-BE-030: 전체 목록을 받지 않음).
 * 즐겨찾기 화면에서 이미 목록을 받았으면 요청하지 않는다 (TSK-FE-015).
 */
const fetchFavoriteStatus = async () => {
  if (!authStore.isAuthenticated) return;
  try {
    await favoriteStore.ensureStatus(placeId);
  } catch (err) {
    console.error('Failed to fetch favorite status:', err);
  }
};

/**
 * 즐겨찾기에 담을 때마다 늘려 하트 아이콘을 새로 그려 튀는 움직임을 다시 재생한다 (TSK-FE-030).
 * 0이면 처음 화면이라 움직이지 않는다. 해제할 때는 움직이지 않는다.
 */
const heartPopKey = ref(0);

const toggleFavorite = async () => {
  if (!authStore.isAuthenticated) {
    router.push({ name: 'Login', query: { redirect: route.fullPath } });
    return;
  }
  if (favoriteActionLoading.value) return;

  favoriteActionLoading.value = true;
  favoriteErrorMessage.value = '';
  const wasFavorited = isFavorited.value;
  try {
    if (wasFavorited) {
      await favoriteStore.removeFavorite(placeId);
    } else {
      await favoriteStore.addFavorite(placeId);
      heartPopKey.value += 1;
      trackEvent('favorite-add', { placeId });
    }
  } catch (err) {
    // 요청 실패 시 화면 상태는 요청 이전 값을 그대로 유지한다 (낙관적 갱신을 하지 않으므로 별도 롤백 불필요).
    favoriteErrorMessage.value = extractErrorMessage(
      err,
      wasFavorited ? '즐겨찾기 해제 중 오류가 발생했습니다.' : '즐겨찾기 추가 중 오류가 발생했습니다.'
    );
  } finally {
    favoriteActionLoading.value = false;
  }
};

const reviews = ref<Review[]>([]);
const reviewsLoading = ref(true);
const reviewsErrorMessage = ref('');

const newRating = ref(0);
const newContent = ref('');
const reviewSubmitLoading = ref(false);
/** 이번 방문에서 리뷰를 등록했는지 - 작성 폼 대신 나비의 칭찬을 보여 준다 (TSK-FE-029) */
const reviewSubmitted = ref(false);
const reviewSubmitErrorMessage = ref('');
const reviewFormValidationMessage = ref('');

/** 리뷰 사진 1장 (선택). 고르면 미리보기만 보여 주고, 실제 업로드는 리뷰 등록 때 한다(등록 안 하면 서버에 남지 않음) */
const newImageFile = ref<File | null>(null);
const newImagePreview = ref('');
const reviewImageInput = ref<HTMLInputElement | null>(null);
const clearNewImage = () => {
  if (newImagePreview.value) URL.revokeObjectURL(newImagePreview.value);
  newImageFile.value = null;
  newImagePreview.value = '';
  if (reviewImageInput.value) reviewImageInput.value.value = '';
};
const onReviewImageChange = (event: Event) => {
  const file = (event.target as HTMLInputElement).files?.[0];
  if (!file) return;
  const problem = reviewImageProblem(file);
  if (problem) {
    clearNewImage();
    reviewFormValidationMessage.value = problem;
    return;
  }
  reviewFormValidationMessage.value = '';
  if (newImagePreview.value) URL.revokeObjectURL(newImagePreview.value);
  newImageFile.value = file;
  newImagePreview.value = URL.createObjectURL(file);
};
onBeforeUnmount(() => {
  clearNewImage();
  clearTimeout(shareNoticeTimer);
});

/**
 * 같이 다녀왔어요 (TSK-FE-042): 반려동물을 등록한 회원만 보인다. 켜면 대표 반려동물이 먼저 골라져 있고,
 * 실내는 "모름"이 기본이다. 크기·체중은 서버가 반려동물의 지금 값으로 저장한다.
 */
const petStore = usePetStore();
const visitEnabled = ref(false);
const visitPetId = ref('');
const visitIndoor = ref<VisitIndoor>('UNKNOWN');
const VISIT_INDOOR_OPTIONS: { value: VisitIndoor; label: string }[] = [
  { value: 'YES', label: '함께 들어갔어요' },
  { value: 'NO', label: '못 들어갔어요' },
  { value: 'UNKNOWN', label: '모름' },
];
const resetVisit = () => {
  visitEnabled.value = false;
  visitPetId.value = petStore.representativePet?.id ?? '';
  visitIndoor.value = 'UNKNOWN';
};
const fetchMyPets = async () => {
  if (!authStore.isAuthenticated) return;
  try {
    await petStore.ensurePets();
    resetVisit();
  } catch (err) {
    console.error('Failed to fetch pets:', err);
  }
};

/** 상세 동반 수칙 아래 "방문자 기록" (공식 정보와 따로, 기록이 있을 때만) */
const visitSummary = computed(() => (place.value?.visitSummary?.count ? place.value.visitSummary : null));

/** 리뷰 목록 사진 크게 보기 - 목록에는 썸네일만, 누르면 원본 */
const reviewPhoto = ref<Review | null>(null);

const formatReviewDate = (createdAt: string): string => {
  const date = new Date(createdAt);
  if (Number.isNaN(date.getTime())) return createdAt;
  return date.toLocaleDateString('ko-KR');
};

const fetchReviews = async () => {
  reviewsLoading.value = true;
  reviewsErrorMessage.value = '';
  try {
    const response = await apiClient.get<ApiResponse<Review[]>>(`/places/${placeId}/reviews`);
    if (response.data && response.data.success) {
      reviews.value = Array.isArray(response.data.data) ? response.data.data : [];
    }
  } catch (err) {
    reviewsErrorMessage.value = extractErrorMessage(err, '리뷰 목록을 불러오는 중 오류가 발생했습니다.');
  } finally {
    reviewsLoading.value = false;
  }
};

const goToLogin = () => {
  router.push({ name: 'Login', query: { redirect: route.fullPath } });
};

const submitReview = async () => {
  reviewFormValidationMessage.value = '';
  reviewSubmitErrorMessage.value = '';

  if (newRating.value < 1 || !newContent.value.trim()) {
    reviewFormValidationMessage.value = '평점과 리뷰 내용을 모두 입력해주세요.';
    return;
  }
  if (reviewSubmitLoading.value) return;

  reviewSubmitLoading.value = true;
  try {
    let imageUrl: string | undefined;
    if (newImageFile.value) {
      const form = new FormData();
      form.append('file', await shrinkReviewImage(newImageFile.value), 'review.jpg');
      const uploaded = await apiClient.post<ApiResponse<ReviewImageUpload>>('/review-images', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      imageUrl = uploaded.data.data?.imageUrl;
    }
    await apiClient.post('/reviews', {
      placeId,
      rating: newRating.value,
      content: newContent.value.trim(),
      imageUrl,
      visit: visitEnabled.value && visitPetId.value ? { petId: visitPetId.value, indoor: visitIndoor.value } : undefined,
    });
    resetVisit();
    newRating.value = 0;
    newContent.value = '';
    clearNewImage();
    reviewSubmitted.value = true;
    trackEvent('review-submit', { placeId });
    await Promise.all([fetchReviews(), fetchPlaceDetail()]);
  } catch (err) {
    reviewSubmitErrorMessage.value = extractErrorMessage(err, '리뷰 등록 중 오류가 발생했습니다.');
  } finally {
    reviewSubmitLoading.value = false;
  }
};

onMounted(async () => {
  await fetchPlaceDetail();
  if (place.value) trackEvent('place-view', { placeId, category: place.value.category });
  await Promise.all([fetchFavoriteStatus(), fetchReviews(), fetchNearbyHospitals(), fetchMyPets()]);
});
</script>

<template>
  <div class="space-y-6">
    <!-- 지역 경로 홈 › 서울 › 강남구 › 카페 → 지역 모음 (TSK-FE-051) -->
    <PlaceAreaCrumbs v-if="place && !loading" :place-id="placeId" @loaded="onAreaLoaded" />
    <LoadingSpinner v-if="loading" text="장소 상세 정보 로딩 중..." />

    <EmptyState
      v-else-if="notFound"
      character="kongi-lost"
      title="장소 정보를 찾을 수 없습니다."
      description="삭제되었거나 잘못된 주소일 수 있습니다."
    />

    <ErrorMessage v-else-if="errorMessage" :message="errorMessage" illustrated />

    <div v-else-if="place" class="bg-white p-8 rounded-3xl border border-stone-100 shadow-sm space-y-4">
      <div class="space-y-2" data-testid="place-gallery">
        <!--
          높이 고정(h-56) 대신 비율 고정 (TSK-FE-032): 휴대폰 4:3, 넓은 화면 16:9, 너무 커지지 않게 최대 높이.
          누르면 사진 크게 보기 팝업.
        -->
        <div class="relative w-full aspect-4/3 sm:aspect-video max-h-[28rem] bg-cream-50 rounded-2xl overflow-hidden">
          <button
            v-if="currentImage && !imageLoadError"
            type="button"
            aria-label="사진 크게 보기"
            class="group block w-full h-full cursor-zoom-in"
            @click="viewerOpen = true"
          >
            <!-- 사진은 자르지 않는다. 남는 칸은 변경 가능한 사진이면 같은 사진을 흐리게 깔고, 변경금지면 크림색 그대로 둔다 -->
            <img
              v-if="!isNoDerivativeLicense(currentImage.copyrightType)"
              :src="currentImage.url"
              alt=""
              aria-hidden="true"
              class="absolute inset-0 w-full h-full object-cover scale-110 blur-2xl opacity-60"
              data-testid="gallery-backdrop"
            />
            <img
              :src="currentImage.url"
              :alt="place.name"
              class="relative w-full h-full object-contain"
              data-testid="gallery-main-image"
              @error="imageLoadError = true"
            />
            <span
              class="absolute right-3 bottom-3 inline-flex items-center gap-1 rounded-full bg-black/55 px-2.5 py-1 text-xs font-semibold text-white transition group-hover:bg-black/70"
              aria-hidden="true"
            >
              <i class="ri-zoom-in-line"></i>
              {{ galleryImages.length > 1 ? `${selectedImageIndex + 1} / ${galleryImages.length}` : '크게 보기' }}
            </span>
            <span
              v-if="currentImage.visitor"
              class="absolute left-3 bottom-3 inline-flex items-center gap-1 rounded-full bg-black/55 px-2.5 py-1 text-xs font-semibold text-white"
              data-testid="visitor-photo-badge"
            >
              <i class="ri-camera-line" aria-hidden="true"></i>방문자 사진
            </span>
          </button>
          <!-- 사진이 없거나 깨지면 위치 지도 (TSK-FE-035). 지도도 안 되면 캐릭터와 "사진 준비 중" (TSK-FE-025) -->
          <PlaceLocationMap
            v-else
            :latitude="place.latitude"
            :longitude="place.longitude"
            :name="place.name"
            :category="place.category"
          />
        </div>
        <PhotoViewer
          v-if="viewerOpen && galleryImages.length > 0"
          :images="galleryImages"
          :index="selectedImageIndex"
          :alt="place.name"
          :caption="viewerCaption"
          @update:index="selectImage"
          @close="viewerOpen = false"
        />
        <div v-if="galleryImages.length > 1" class="flex gap-2 overflow-x-auto pb-1">
          <button
            v-for="(image, index) in galleryImages"
            :key="image.url"
            type="button"
            :aria-label="`사진 ${index + 1}`"
            class="w-16 h-12 flex-shrink-0 rounded-lg overflow-hidden border-2 transition"
            :class="index === selectedImageIndex ? 'border-amber-500' : 'border-transparent opacity-70 hover:opacity-100'"
            @click="selectImage(index)"
          >
            <img :src="image.thumbnailUrl" :alt="`${place.name} 사진 ${index + 1}`" loading="lazy" :class="['w-full h-full', imageFitClass(image.copyrightType)]" />
          </button>
        </div>
        <p v-if="isPublicDataPlace" class="text-[11px] text-stone-400" data-testid="image-source">
          {{ imageSourceText }}
        </p>
      </div>

      <!-- 휴대폰에서는 이름 아래에 즐겨찾기·평점을 한 줄로, 넓은 화면에서는 오른쪽 열로 (TSK-FE-023) -->
      <div class="flex flex-col gap-3 sm:flex-row sm:justify-between sm:items-start">
        <div class="min-w-0">
          <span class="bg-amber-100 text-amber-700 text-xs font-bold px-2.5 py-1 rounded-lg">
            {{ place.categoryName || place.category }}
          </span>
          <h1 class="text-2xl sm:text-3xl font-extrabold text-stone-800 mt-2">{{ place.name }}</h1>
          <p class="text-stone-500 text-sm mt-1">{{ place.address }}</p>
        </div>
        <!-- 휴대폰: 평점 왼쪽·버튼 오른쪽, 한 줄에 안 들어가면 버튼이 다음 줄 오른쪽으로 (평점 없음 + 공유가 넘친 문제) -->
        <div class="flex flex-wrap items-center justify-between gap-2 shrink-0 sm:flex-col sm:flex-nowrap sm:items-end sm:justify-start">
          <div class="flex items-center gap-2 order-2 ml-auto sm:order-1 sm:ml-0">
          <button
            type="button"
            data-testid="share-button"
            aria-label="카카오톡으로 공유"
            @click="shareThisPlace"
            :disabled="sharing"
            class="flex items-center gap-1.5 px-3 py-2 sm:py-1.5 rounded-xl text-sm font-bold border whitespace-nowrap transition bg-yellow-50 border-yellow-200 text-stone-700 hover:bg-yellow-100 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            <i class="ri-kakao-talk-fill text-stone-800" aria-hidden="true"></i>
            <span>공유</span>
          </button>
          <button
            type="button"
            data-testid="favorite-button"
            @click="toggleFavorite"
            :disabled="favoriteActionLoading"
            class="flex items-center gap-1.5 px-3 py-2 sm:py-1.5 rounded-xl text-sm font-bold border whitespace-nowrap transition disabled:opacity-50 disabled:cursor-not-allowed"
            :class="
              isFavorited
                ? 'bg-rose-50 border-rose-200 text-rose-500 hover:bg-rose-100'
                : 'bg-stone-50 border-stone-200 text-stone-500 hover:bg-stone-100'
            "
          >
            <i
              :key="heartPopKey"
              :class="[
                isFavorited ? 'ri-heart-fill' : 'ri-heart-line',
                isFavorited && heartPopKey > 0 ? 'inline-block motion-safe:animate-heart-pop' : '',
              ]"
              data-testid="favorite-heart"
            ></i>
            <span>{{ isFavorited ? '즐겨찾기됨' : '즐겨찾기' }}</span>
          </button>
          </div>
          <div class="order-1 sm:order-2 text-amber-500 font-extrabold text-xl sm:text-2xl sm:text-right flex items-baseline gap-2 sm:block">
            <div class="whitespace-nowrap">★ {{ formatRating(place.rating, place.reviewCount) }}</div>
            <div class="text-stone-400 text-xs font-normal sm:mt-0.5 whitespace-nowrap">리뷰 {{ place.reviewCount }}개</div>
          </div>
        </div>
      </div>

      <ErrorMessage v-if="favoriteErrorMessage" :message="favoriteErrorMessage" />
      <p v-if="shareNotice" class="text-sm font-semibold text-stone-600 p-3 rounded-2xl bg-stone-50 border border-stone-100" role="status" data-testid="share-notice">
        {{ shareNotice }}
      </p>
      <!-- 오래된 정보 (TSK-FE-047): 동반 조건을 보기 전에 알린다 -->
      <p
        v-if="place.stale"
        class="flex items-start gap-2 p-3 rounded-2xl bg-amber-50 border border-amber-200 text-sm text-amber-800"
        role="note"
        data-testid="stale-notice"
      >
        <i class="ri-error-warning-line mt-0.5" aria-hidden="true"></i>
        <span><b>{{ STALE_LABEL }}</b> · {{ STALE_HINT }}</span>
      </p>

      <!-- 동물병원·미용: 동반 조건 대신 진료(영업) 시간·쉬는 날·전화 (TSK-FE-039, TSK-DATA-019) -->
      <div v-if="isServicePlace" class="pt-4 border-t border-stone-100 space-y-2" data-testid="hospital-info">
        <h3 class="text-sm font-bold text-stone-700 flex items-center gap-1.5">
          <i :class="isSalon ? 'ri-scissors-cut-line' : 'ri-hospital-line'" class="text-mint-600"></i>
          <span>{{ isSalon ? '영업 정보' : '진료 정보' }}</span>
          <span
            v-if="open24Hours"
            class="ml-1 text-[11px] font-bold px-2 py-0.5 rounded-full bg-rose-50 text-rose-600 border border-rose-200"
            data-testid="open-24h-badge"
          >
            24시
          </span>
        </h3>
        <dl v-if="hospitalHours.length > 0" class="text-sm text-stone-600 space-y-1">
          <div v-for="(item, index) in hospitalHours" :key="index" class="flex gap-2">
            <dt v-if="item.label" class="font-bold text-stone-500 flex-shrink-0">{{ item.label }}</dt>
            <dd class="whitespace-pre-line">{{ item.value }}</dd>
          </div>
        </dl>
        <p v-else class="text-sm text-stone-400">등록된 {{ serviceHoursWord }} 정보가 없습니다.</p>
        <a
          v-if="phoneHref"
          :href="phoneHref"
          class="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-sm font-bold bg-mint-50 text-mint-700 border border-mint-200 hover:bg-mint-100 transition"
          data-testid="hospital-call"
        >
          <i class="ri-phone-line"></i>
          <span>전화하기 {{ place.phone }}</span>
        </a>
        <p class="flex items-center gap-1.5 pt-1 text-xs font-semibold text-mint-700" data-testid="hospital-tip">
          <CharacterIllust pose="nabi-face" size="icon" class="shrink-0" />
          <span>{{ serviceHoursWord }}{{ phoneHref ? '은 바뀔 수 있어요. 가기 전에 전화로 확인부터 해요.' : '은 바뀔 수 있어요. 가기 전에 꼭 확인해요.' }}</span>
        </p>
      </div>

      <div v-else class="pt-4 border-t border-stone-100 space-y-2">
        <h3 class="text-sm font-bold text-stone-700 flex items-center gap-1.5">
          <i class="ri-shield-check-line text-mint-600"></i>
          <span>반려동물 동반 수칙</span>
        </h3>
        <template v-if="hasPetPolicyInfo">
          <div v-if="place.allowedSizes && place.allowedSizes.length > 0" class="flex flex-wrap gap-1.5">
            <span
              v-for="size in place.allowedSizes"
              :key="size"
              class="text-xs font-bold px-2.5 py-1 rounded-full bg-mint-50 text-mint-700 border border-mint-200"
            >
              {{ sizeLabel(size) }}
            </span>
          </div>
          <p v-if="place.maxWeightLimitKg != null" class="text-sm text-stone-600 flex items-center gap-2">
            <i class="ri-scales-3-line text-mint-600"></i>
            <span>최대 체중 {{ place.maxWeightLimitKg }}kg까지 동반 가능</span>
          </p>
          <div v-if="petRequirementBadges.length > 0" class="flex flex-wrap gap-1.5" data-testid="pet-requirements">
            <span
              v-for="badge in petRequirementBadges"
              :key="badge"
              class="text-xs font-bold px-2.5 py-1 rounded-full bg-stone-50 text-stone-600 border border-stone-200"
            >
              {{ badge }}
            </span>
          </div>
          <p v-if="policyDetail.allowedPetsText" class="text-sm text-stone-600 whitespace-pre-line">
            {{ policyDetail.allowedPetsText }}
          </p>
          <p v-if="policyDetail.etcText" class="text-xs text-stone-500 whitespace-pre-line">{{ policyDetail.etcText }}</p>
        </template>
        <p v-else class="text-sm text-stone-400">등록된 반려동물 동반 수칙 정보가 없습니다.</p>
        <p class="flex items-center gap-1.5 pt-1 text-xs font-semibold text-mint-700" data-testid="policy-tip">
          <CharacterIllust pose="nabi-face" size="icon" class="shrink-0" />
          <span>{{ policySpeech }}</span>
        </p>
        <!-- 방문자 기록 (TSK-FE-042, ADR-018): 공식 동반 조건과 다른 색·점선으로 구분한다 -->
        <div
          v-if="visitSummary"
          class="mt-2 p-3 rounded-2xl border border-dashed border-amber-300 bg-amber-50/60 space-y-1"
          data-testid="visit-summary"
        >
          <p class="text-xs font-bold text-amber-700 flex items-center gap-1.5">
            <i class="ri-footprint-line" aria-hidden="true"></i>
            <span>방문자 기록 {{ visitSummary.count }}건</span>
          </p>
          <p class="text-sm font-semibold text-stone-700">{{ visitSizeText(visitSummary) }}</p>
          <p v-if="visitDetailParts(visitSummary).length > 0" class="text-xs text-stone-600">
            {{ visitDetailParts(visitSummary).join(' · ') }}
          </p>
          <p class="text-[11px] text-stone-400">다녀온 분들이 남긴 기록이에요. 공식 동반 조건은 아니에요.</p>
        </div>
      </div>

      <div v-if="place.description" class="pt-4 border-t border-stone-100 space-y-2" data-testid="place-description">
        <h3 class="text-sm font-bold text-stone-700 flex items-center gap-1.5">
          <i class="ri-information-line text-amber-500"></i>
          <span>장소 소개</span>
        </h3>
        <!-- 서버가 HTML을 제거한 평문으로 내려준다. v-html을 쓰지 않고 텍스트로만 렌더링한다(XSS 방지). -->
        <p class="text-sm text-stone-600 leading-relaxed whitespace-pre-line">{{ place.description }}</p>
      </div>

      <div v-if="place.operatingHours && !isServicePlace" class="pt-4 border-t border-stone-100 space-y-2" data-testid="place-operating-hours">
        <h3 class="text-sm font-bold text-stone-700 flex items-center gap-1.5">
          <i class="ri-time-line text-amber-500"></i>
          <span>운영 시간</span>
        </h3>
        <p class="text-sm text-stone-600 leading-relaxed whitespace-pre-line">{{ place.operatingHours }}</p>
      </div>

      <div v-if="petAmenities.length > 0" class="pt-4 border-t border-stone-100 space-y-2" data-testid="pet-amenities">
        <h3 class="text-sm font-bold text-stone-700 flex items-center gap-1.5">
          <i class="ri-service-line text-amber-500"></i>
          <span>반려견 편의시설</span>
        </h3>
        <dl class="text-sm text-stone-600 space-y-1">
          <div v-for="item in petAmenities" :key="item.label" class="flex gap-2">
            <dt class="font-bold text-stone-500 flex-shrink-0">{{ item.label }}</dt>
            <dd class="whitespace-pre-line">{{ item.value }}</dd>
          </div>
        </dl>
      </div>

      <div
        v-if="extraInfoItems.length > 0 || homepageUrl"
        class="pt-4 border-t border-stone-100 space-y-2 text-sm text-stone-600"
        data-testid="place-extra-info"
      >
        <div v-for="item in extraInfoItems" :key="item.label" class="flex gap-2">
          <i :class="[item.icon, 'text-amber-500']"></i>
          <span class="font-bold text-stone-500 flex-shrink-0">{{ item.label }}</span>
          <span class="whitespace-pre-line">{{ item.value }}</span>
        </div>
        <a
          v-if="homepageUrl"
          :href="homepageUrl"
          target="_blank"
          rel="noopener noreferrer"
          class="inline-flex items-center gap-1.5 py-2 text-amber-600 font-bold hover:underline"
        >
          <i class="ri-global-line"></i>
          <span>홈페이지</span>
        </a>
      </div>

      <div class="pt-4 border-t border-stone-100 grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm text-stone-600">
        <template v-if="place.phone">
          <a v-if="phoneHref" :href="phoneHref" class="flex items-center gap-2 py-2 hover:underline">
            <i class="ri-phone-line text-amber-500"></i>
            <span>{{ place.phone }}</span>
          </a>
          <div v-else class="flex items-center gap-2">
            <i class="ri-phone-line text-amber-500"></i>
            <span>{{ place.phone }}</span>
          </div>
        </template>
        <a
          :href="directionsUrl"
          target="_blank"
          rel="noopener noreferrer"
          class="flex items-center gap-2 py-2 text-amber-600 font-bold hover:underline"
          data-testid="kakao-directions"
          @click="trackEvent('directions', { placeId })"
        >
          <i class="ri-route-line"></i>
          <span>카카오맵 길찾기</span>
        </a>
      </div>

      <!-- 정보 최신성 (TSK-FE-047) + 정보 수정 제보 (TSK-FE-043). 로그인하지 않았으면 로그인 화면으로 보낸 뒤 돌아온다 -->
      <div class="pt-4 border-t border-stone-100 space-y-2" data-testid="freshness">
        <p class="text-xs text-stone-500 flex items-center gap-1.5" data-testid="last-checked">
          <i class="ri-calendar-check-line text-mint-600" aria-hidden="true"></i>
          <span>{{ lastCheckedText }}</span>
          <span
            v-if="place.stale"
            class="text-[10px] font-bold px-2 py-0.5 rounded-full bg-amber-50 text-amber-700 border border-amber-200"
          >
            {{ STALE_LABEL }}
          </span>
        </p>
        <p v-if="confirmResult" class="text-sm font-semibold text-mint-700" role="status" data-testid="confirm-result">
          {{ confirmResult === 'done' ? '확인해 주셔서 고마워요! 다른 분들께 큰 도움이 돼요.' : '오늘 이미 확인해 주셨어요. 고마워요!' }}
        </p>
        <div v-else class="flex flex-wrap items-center gap-2" data-testid="report-link">
          <span class="w-full sm:w-auto text-sm font-bold text-stone-700">아직 그대로인가요?</span>
          <button
            type="button"
            data-testid="confirm-same"
            :disabled="confirmLoading"
            @click="confirmStillSame"
            class="px-3 py-2 sm:py-1.5 rounded-xl text-sm font-bold border transition bg-mint-50 border-mint-200 text-mint-700 hover:bg-mint-100 disabled:opacity-50 disabled:cursor-not-allowed"
          >
            그대로예요
          </button>
          <button
            type="button"
            data-testid="confirm-changed"
            @click="goToReport"
            class="px-3 py-2 sm:py-1.5 rounded-xl text-sm font-bold border transition bg-stone-50 border-stone-200 text-stone-600 hover:bg-stone-100"
          >
            달라졌어요
          </button>
        </div>
        <ErrorMessage v-if="confirmErrorMessage" :message="confirmErrorMessage" />
      </div>
    </div>

    <!-- 근처 동물병원 가까운 3곳 (TSK-FE-039) -->
    <div
      v-if="place && nearbyHospitals.length > 0"
      class="bg-white p-6 sm:p-8 rounded-3xl border border-stone-100 shadow-sm space-y-3"
      data-testid="nearby-hospitals"
    >
      <h2 class="text-lg font-extrabold text-stone-800 flex items-center gap-2">
        <i class="ri-hospital-line text-mint-600"></i>
        <span>근처 동물병원</span>
      </h2>
      <ul class="divide-y divide-stone-100">
        <li v-for="hospital in nearbyHospitals" :key="hospital.id">
          <router-link
            :to="`/place/${hospital.id}`"
            class="flex items-center justify-between gap-3 py-3 hover:bg-stone-50 rounded-xl px-2 -mx-2 transition"
          >
            <div class="min-w-0">
              <p class="font-bold text-stone-800 text-sm truncate flex items-center gap-1.5">
                <span class="truncate">{{ hospital.name }}</span>
                <span
                  v-if="isOpen24Hours(hospital.operatingHours)"
                  class="shrink-0 text-[10px] font-bold px-2 py-0.5 rounded-full bg-rose-50 text-rose-600 border border-rose-200"
                >
                  24시
                </span>
              </p>
              <p class="text-xs text-stone-500 truncate mt-0.5">{{ hospital.address }}</p>
            </div>
            <span v-if="hospital.distanceKm != null" class="shrink-0 text-xs font-bold text-mint-700">{{ hospital.distanceKm }}km</span>
          </router-link>
        </li>
      </ul>
      <p class="text-[11px] text-stone-400">{{ NEARBY_HOSPITAL_RADIUS_KM }}km 안에서 가까운 순으로 보여 드려요.</p>
    </div>

    <div v-if="place" class="bg-white p-8 rounded-3xl border border-stone-100 shadow-sm space-y-6">
      <h2 class="text-xl font-extrabold text-stone-800">리뷰</h2>

      <div
        v-if="reviewSubmitted"
        class="relative flex items-center gap-4 p-4 rounded-2xl bg-mint-50 border border-mint-200"
        role="status"
        data-testid="review-thanks"
      >
        <!-- 축하 별 (TSK-FE-030): 한 번 떠올랐다 사라진다. 동작 줄이기 설정이면 아예 보이지 않는다 -->
        <span aria-hidden="true" class="pointer-events-none absolute left-6 top-1 hidden motion-safe:block">
          <span class="absolute left-0 top-0 text-amber-400 text-sm opacity-0 motion-safe:animate-sparkle">★</span>
          <span class="absolute left-10 top-2 text-amber-300 text-xs opacity-0 motion-safe:animate-sparkle [animation-delay:0.2s]">★</span>
          <span class="absolute left-5 -top-2 text-mint-400 text-xs opacity-0 motion-safe:animate-sparkle [animation-delay:0.4s]">★</span>
        </span>
        <CharacterIllust pose="nabi-review" size="sm" class="shrink-0 motion-safe:animate-hop" />
        <div class="text-sm">
          <p class="font-bold text-stone-800">리뷰가 등록됐어요. 고마워요!</p>
          <p class="text-stone-600 mt-0.5">다음에 올 친구들이 헛걸음하지 않게 도와주셨어요.</p>
        </div>
      </div>
      <div v-else-if="authStore.isAuthenticated" class="space-y-3 p-4 rounded-2xl bg-stone-50 border border-stone-100">
        <div class="flex items-center gap-3">
          <CharacterIllust pose="nabi-memo" size="xs" class="shrink-0" />
          <p class="text-xs text-stone-500">크기 제한, 실내 출입 같은 동반 조건도 함께 적어 주시면 다음 친구들에게 큰 도움이 돼요.</p>
        </div>
        <div class="flex items-center gap-1">
          <button
            v-for="star in 5"
            :key="star"
            type="button"
            @click="newRating = star"
            class="text-2xl"
            :class="star <= newRating ? 'text-amber-500' : 'text-stone-300'"
          >
            ★
          </button>
        </div>
        <textarea
          v-model="newContent"
          maxlength="1000"
          rows="3"
          placeholder="이 장소에 대한 리뷰를 남겨주세요."
          class="w-full rounded-xl border border-stone-200 p-3 text-sm text-stone-700 focus:outline-none focus:ring-2 focus:ring-amber-300"
        ></textarea>
        <!-- 사진 1장 (선택) -->
        <div class="flex items-center gap-3" data-testid="review-image-field">
          <input
            ref="reviewImageInput"
            id="review-image"
            type="file"
            accept="image/*"
            class="sr-only"
            data-testid="review-image-input"
            @change="onReviewImageChange"
          />
          <template v-if="newImagePreview">
            <img :src="newImagePreview" alt="첨부할 사진 미리보기" class="w-16 h-16 rounded-xl object-cover border border-stone-200" />
            <button type="button" class="text-xs font-semibold text-stone-500 hover:text-stone-700 underline" @click="clearNewImage">
              사진 빼기
            </button>
          </template>
          <label
            v-else
            for="review-image"
            class="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-dashed border-stone-300 bg-white text-xs font-semibold text-stone-600 cursor-pointer hover:border-mint-300 hover:bg-mint-50 transition focus-within:ring-2 focus-within:ring-amber-300"
          >
            <i class="ri-camera-line text-base text-mint-600" aria-hidden="true"></i>
            사진 1장 추가 (선택)
          </label>
        </div>
        <!-- 같이 다녀왔어요 (반려동물이 없으면 숨김) -->
        <div v-if="petStore.pets.length > 0" class="space-y-2" data-testid="review-visit-field">
          <label class="inline-flex items-center gap-2 text-sm font-semibold text-stone-700 cursor-pointer">
            <input v-model="visitEnabled" type="checkbox" class="w-4 h-4 accent-amber-500" data-testid="review-visit-toggle" />
            <i class="ri-footprint-line text-amber-600" aria-hidden="true"></i>
            같이 다녀왔어요
          </label>
          <div v-if="visitEnabled" class="pl-6 space-y-2">
            <div v-if="petStore.pets.length > 1" class="flex flex-wrap gap-1.5" role="radiogroup" aria-label="같이 간 반려동물">
              <button
                v-for="pet in petStore.pets"
                :key="pet.id"
                type="button"
                role="radio"
                :aria-checked="visitPetId === pet.id"
                class="px-3 py-1 rounded-full text-xs font-bold border transition"
                :class="visitPetId === pet.id ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
                @click="visitPetId = pet.id"
              >
                {{ pet.name }} · {{ sizeLabel(pet.sizeCategory) }}
              </button>
            </div>
            <p v-else class="text-xs text-stone-600">
              {{ petStore.pets[0].name }} · {{ sizeLabel(petStore.pets[0].sizeCategory) }} {{ petStore.pets[0].weightKg }}kg
            </p>
            <div class="flex flex-wrap items-center gap-1.5" role="radiogroup" aria-label="실내 출입">
              <span class="text-xs text-stone-500 mr-1">실내에</span>
              <button
                v-for="option in VISIT_INDOOR_OPTIONS"
                :key="option.value"
                type="button"
                role="radio"
                :aria-checked="visitIndoor === option.value"
                class="px-3 py-1 rounded-full text-xs font-bold border transition"
                :class="visitIndoor === option.value ? 'bg-amber-500 border-amber-500 text-white' : 'bg-white border-stone-200 text-stone-600 hover:border-amber-300'"
                @click="visitIndoor = option.value"
              >
                {{ option.label }}
              </button>
            </div>
          </div>
        </div>
        <ErrorMessage v-if="reviewFormValidationMessage" :message="reviewFormValidationMessage" />
        <ErrorMessage v-if="reviewSubmitErrorMessage" :message="reviewSubmitErrorMessage" />
        <button
          type="button"
          @click="submitReview"
          :disabled="reviewSubmitLoading"
          class="px-4 py-2 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600 transition disabled:opacity-50 disabled:cursor-not-allowed"
        >
          {{ reviewSubmitLoading ? '등록 중...' : '리뷰 등록' }}
        </button>
      </div>
      <div v-else class="p-4 rounded-2xl bg-stone-50 border border-stone-100 text-sm text-stone-600 flex items-center justify-between gap-3">
        <span>리뷰를 작성하려면 로그인이 필요합니다.</span>
        <button
          type="button"
          @click="goToLogin"
          class="px-3 py-1.5 rounded-xl text-sm font-bold bg-amber-500 text-white hover:bg-amber-600 transition shrink-0"
        >
          로그인
        </button>
      </div>

      <LoadingSpinner v-if="reviewsLoading" text="리뷰 로딩 중..." />

      <ErrorMessage v-else-if="reviewsErrorMessage" :message="reviewsErrorMessage" />

      <EmptyState
        v-else-if="reviews.length === 0"
        character="nabi-review"
        title="아직 작성된 리뷰가 없습니다."
        description="가장 먼저 리뷰를 남겨보세요!"
      />

      <div v-else class="space-y-4">
        <div
          v-for="review in reviews"
          :key="review.id"
          class="p-4 rounded-2xl border border-stone-100 flex gap-3"
        >
          <div class="flex-1 min-w-0 space-y-1.5">
            <div class="flex items-center justify-between gap-2">
              <span class="font-bold text-stone-700 text-sm">{{ review.userNickname }}</span>
              <span class="text-amber-500 text-sm font-bold whitespace-nowrap">{{ '★'.repeat(review.rating) }}</span>
            </div>
            <div v-if="review.visit" class="flex flex-wrap gap-1" data-testid="review-visit-chips">
              <span
                v-for="chip in reviewVisitChips(review.visit)"
                :key="chip"
                class="text-[11px] font-bold px-2 py-0.5 rounded-full bg-amber-50 text-amber-700 border border-dashed border-amber-300"
              >
                {{ chip }}
              </span>
            </div>
            <p class="text-stone-600 text-sm whitespace-pre-wrap">{{ review.content }}</p>
            <p class="text-stone-400 text-xs">{{ formatReviewDate(review.createdAt) }}</p>
          </div>
          <!-- 목록에는 작은 썸네일만, 누르면 원본 크게 보기 -->
          <button
            v-if="review.imageUrl"
            type="button"
            :aria-label="`${review.userNickname}님 리뷰 사진 크게 보기`"
            class="shrink-0 w-16 h-16 rounded-xl overflow-hidden border border-stone-100 cursor-zoom-in"
            data-testid="review-thumbnail"
            @click="reviewPhoto = review"
          >
            <img :src="review.thumbnailUrl ?? review.imageUrl" alt="" loading="lazy" class="w-full h-full object-cover" />
          </button>
        </div>
      </div>
      <PhotoViewer
        v-if="reviewPhoto?.imageUrl"
        :images="[{ url: reviewPhoto.imageUrl, thumbnailUrl: reviewPhoto.thumbnailUrl ?? reviewPhoto.imageUrl }]"
        :index="0"
        :alt="`${reviewPhoto.userNickname}님 리뷰 사진`"
        @close="reviewPhoto = null"
      />
    </div>
  </div>
</template>
