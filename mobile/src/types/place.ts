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
  /** 마지막 확인일(ISO): 공식 기준일과 방문자 확인일 중 늦은 때. 없으면 null (TSK-BE-049) */
  lastCheckedAt?: string | null;
  /** 마지막 확인 주체 */
  lastCheckedBy?: 'OFFICIAL' | 'VISITOR' | null;
  /** 오래된 정보: 마지막 확인일이 1년보다 전 */
  stale?: boolean;
}

/** "아직 그대로예요" 응답 (POST /places/{id}/confirmations, TSK-BE-049) */
export interface PlaceConfirmation {
  lastCheckedAt: string | null;
  lastCheckedBy: 'OFFICIAL' | 'VISITOR' | null;
  stale: boolean;
  alreadyConfirmedToday: boolean;
}

export type PetGender = 'MALE' | 'FEMALE';

/** GET /pets (백엔드 PetResponseDto). 크기는 서버가 체중으로 정한다 (10kg 이하 소형, 20kg 이하 중형) */
export interface Pet {
  id: string;
  name: string;
  breed: string;
  gender: PetGender;
  /** YYYY-MM-DD, 없으면 null */
  birthDate: string | null;
  weightKg: number;
  sizeCategory: SizeCategory;
  neutered: boolean;
  representative: boolean;
  photoUrl: string | null;
}

export interface PetPolicyDetail {
  accompanyScope?: 'ALL_AREAS' | 'PARTIAL_AREAS';
  maxPetCount?: number;
  leashRequired?: boolean;
  carrierRequired?: boolean;
  vaccinationRequired?: boolean;
  muzzleRequiredForDangerousDogs?: boolean;
  allowedPetsText?: string;
  requirementsText?: string;
  etcText?: string;
  facilities?: string;
  furnishedItems?: string;
  purchasableItems?: string;
  rentalItems?: string;
}

/** 같이 다녀왔어요 집계 (TSK-BE-044, ADR-018). 공식 동반 조건이 아니다 */
export interface PlaceVisitSummary {
  count: number;
  sizeCounts: Record<SizeCategory, number>;
  indoorYes: number;
  indoorNo: number;
  maxWeightKg: number | null;
}

export interface PlaceGalleryImage {
  url: string;
  thumbnailUrl: string;
  copyrightType?: string;
}

/** GET /places/{id} (목록 칸 + 상세에서만 채워지는 값) */
export interface PlaceDetail extends PlaceSummary {
  description: string | null;
  /** 키: homepage, parking, infoCenter, babyCarriage, useFee */
  detailInfo: Record<string, string> | null;
  galleryImages: PlaceGalleryImage[] | null;
  petPolicyDetail: PetPolicyDetail | null;
  /** true=가능 확인, false=불가 확인, null=정보 없음 */
  isIndoorAllowed: boolean | null;
  sourceUpdatedAt: string | null;
  visitSummary: PlaceVisitSummary | null;
}
