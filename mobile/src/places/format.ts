import { WEB_BASE_URL } from '@/config';
import type { PlaceCategory, PlaceSummary, SizeCategory } from '@/types/place';

/**
 * 장소 표시 규칙 (TSK-APP-003). 웹 frontend/src/utils(rating·hospital·publicData)와 같은 규칙.
 */

/** 검색에서 고를 수 있는 유형 (데이터가 있는 것만, 웹 검색 화면과 같은 순서·이름) */
export const CATEGORIES: { value: PlaceCategory; label: string; shortLabel: string }[] = [
  { value: 'CAFE', label: '음식점·카페', shortLabel: '음식점·카페' },
  { value: 'HOTEL', label: '숙소/펜션', shortLabel: '숙소' },
  { value: 'PARK', label: '공원/놀이터', shortLabel: '공원' },
  { value: 'CULTURE', label: '문화시설', shortLabel: '문화시설' },
  { value: 'SHOPPING', label: '쇼핑', shortLabel: '쇼핑' },
  { value: 'HOSPITAL', label: '동물병원', shortLabel: '동물병원' },
  { value: 'SALON', label: '미용', shortLabel: '미용' },
];

export function isPlaceCategory(value: unknown): value is PlaceCategory {
  return typeof value === 'string' && CATEGORIES.some((c) => c.value === value);
}

export const SIZES: { value: SizeCategory; label: string; detail: string }[] = [
  { value: 'SMALL', label: '소형견', detail: '10kg 이하' },
  { value: 'MEDIUM', label: '중형견', detail: '10~20kg' },
  { value: 'LARGE', label: '대형견', detail: '20kg 초과' },
];

export function sizeLabel(size: string): string {
  return SIZES.find((s) => s.value === size)?.label ?? size;
}

/** 동반 조건 대신 영업 정보를 보여 주는 유형. 서버도 이 둘에는 크기·체중 조건을 적용하지 않는다 (TSK-BE-041) */
export function isServiceCategory(category: string | null | undefined): boolean {
  return category === 'HOSPITAL' || category === 'SALON';
}

/** 리뷰가 없으면 서버 평점은 0.0 - 만점처럼 보이지 않게 숫자 대신 "평가 없음" (TSK-BE-032) */
export function formatRating(rating: number | null | undefined, reviewCount: number | null | undefined): string {
  if (!reviewCount || reviewCount <= 0) return '평가 없음';
  return (rating ?? 0).toFixed(1);
}

/** 하루 종일 여는 곳 ("매일 00:00~24:00" 또는 "24시간"만) */
export function isOpen24Hours(hours: string | null | undefined): boolean {
  if (!hours) return false;
  return /매일\s*00:00\s*~\s*24:00/.test(hours) || /24\s*시간/.test(hours);
}

/** 크기를 골랐는데 이 장소의 크기 정보가 없는지 (허용 안 됨이 확인된 곳은 서버가 이미 뺐다) */
export function isSizeUnverified(place: PlaceSummary, size: SizeCategory | null): boolean {
  return !!size && !isServiceCategory(place.category) && (!place.allowedSizes || place.allowedSizes.length === 0);
}

export function formatDistance(km: number | null | undefined): string | null {
  if (km === null || km === undefined) return null;
  return km < 1 ? `${Math.round(km * 1000)}m` : `${km.toFixed(1)}km`;
}

/** 서버가 주는 상대 주소(리뷰 사진 /api/v1/review-images/…)를 절대 주소로, http는 https로 */
export function absoluteImageUrl(url: string | null | undefined): string | null {
  const value = url?.trim();
  if (!value) return null;
  if (value.startsWith('/')) return `${WEB_BASE_URL}${value}`;
  return value.replace(/^http:\/\//i, 'https://');
}

export interface ImageSource {
  uri: string;
  visitor: boolean;
}

/**
 * 시도할 사진 순서 (웹 PlaceImage와 같음): 공식 사진 → 방문자(리뷰) 사진. 목록은 작은 사진 먼저.
 * 관광공사 작은 사진은 원본이 멀쩡해도 404인 경우가 있어 하나가 깨지면 다음 것을 쓴다.
 */
export function imageSources(place: PlaceSummary, preferThumbnail = true): ImageSource[] {
  const pick = (large: string | null, small: string | null) => (preferThumbnail ? [small, large] : [large, small]);
  const candidates = [
    ...pick(place.imageUrl, place.thumbnailUrl).map((url) => ({ url, visitor: false })),
    ...pick(place.reviewImageUrl, place.reviewThumbnailUrl).map((url) => ({ url, visitor: true })),
  ];
  const seen = new Set<string>();
  const result: ImageSource[] = [];
  for (const { url, visitor } of candidates) {
    const uri = absoluteImageUrl(url);
    if (!uri || seen.has(uri)) continue;
    seen.add(uri);
    result.push({ uri, visitor });
  }
  return result;
}

/** 공공누리 변경금지(제3·4유형) 사진은 자르지 않고 원본 비율로 (ADR-012) */
export function isNoDerivativeLicense(type: string | null | undefined): boolean {
  return type === 'Type3' || type === 'Type4';
}

export const DATA_SOURCE_NOTICE =
  '장소 정보와 사진 일부는 한국관광공사(공공누리)·한국문화정보원·행정안전부에서 제공받았습니다.';
