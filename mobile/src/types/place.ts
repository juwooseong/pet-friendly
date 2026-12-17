/** 장소 API 모양 (백엔드 PlaceSearchResponseDto, 웹 frontend/src/types/place.ts) */
export type SizeCategory = 'SMALL' | 'MEDIUM' | 'LARGE';

export type PlaceCategory = 'CAFE' | 'HOTEL' | 'PARK' | 'SHOPPING' | 'CULTURE' | 'HOSPITAL' | 'SALON';

/** GET /places/search 목록 한 칸 */
export interface PlaceSummary {
  id: string;
  publicDataId: string | null;
  name: string;
  category: string;
  categoryName: string | null;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  phone: string | null;
  operatingHours: string | null;
  imageUrl: string | null;
  thumbnailUrl: string | null;
  imageCopyrightType: string | null;
  reviewImageUrl: string | null;
  reviewThumbnailUrl: string | null;
  rating: number | null;
  reviewCount: number | null;
  maxWeightLimitKg: number | null;
  /** null = 크기 정보 없음, [] = 허용 크기 없음 확인 (ADR-007) */
  allowedSizes: SizeCategory[] | null;
  distanceKm: number | null;
  /** 고른 크기의 공식 정보는 없지만 같이 다녀왔어요 기록이 있음 (TSK-BE-047) */
  visitorSizeConfirmed: boolean;
  dataSource: string | null;
}

export interface Pet {
  id: string;
  name: string;
  sizeCategory: SizeCategory;
  representative: boolean;
}
