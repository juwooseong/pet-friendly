import type { PlaceSummary } from '@/types/place';

/** 테스트용 장소 (필요한 칸만 바꿔 쓴다) */
export const place = (overrides: Partial<PlaceSummary> = {}): PlaceSummary => ({
  id: 'p1',
  publicDataId: null,
  name: '멍멍 카페',
  category: 'CAFE',
  categoryName: '음식점·카페',
  address: '서울 마포구',
  latitude: 37.5,
  longitude: 126.9,
  phone: null,
  operatingHours: null,
  imageUrl: null,
  thumbnailUrl: null,
  imageCopyrightType: null,
  reviewImageUrl: null,
  reviewThumbnailUrl: null,
  rating: 0,
  reviewCount: 0,
  maxWeightLimitKg: null,
  allowedSizes: null,
  distanceKm: null,
  visitorSizeConfirmed: false,
  dataSource: 'TOURAPI',
  ...overrides,
});
