import type { SizeCategory } from './user';

export type PlaceCategory =
  | 'CAFE'
  | 'HOTEL'
  | 'PARK'
  | 'HOSPITAL'
  | 'SALON'
  | 'SHOPPING'
  | 'CULTURE'
  | 'FESTIVAL'
  | 'COURSE'
  | 'ETC';

/** 상세 사진 한 장 (TourAPI detailImage2) */
export interface PlaceGalleryImage {
  url: string;
  thumbnailUrl: string;
  /** 공공누리 유형 (Type1 등) */
  copyrightType?: string;
  /** 화면 전용: 공식 사진 대신 보여 주는 방문자(리뷰) 사진 (TSK-FE-036) */
  visitor?: boolean;
}

/** 상세 부가 정보 (값이 없는 키는 생략됨) */
export interface PlaceDetailInfo {
  homepage?: string;
  parking?: string;
  infoCenter?: string;
  babyCarriage?: string;
  useFee?: string;
}

/** 반려동물 정책 해석 상세 (근거가 없는 항목은 키가 없음 - ADR-007) */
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

/**
 * 장소 응답 구조. 검색(`GET /places/search`)·상세(`GET /places/{id}`) 공용이며
 * 백엔드 `PlaceSearchResponseDto`(QueryDSL Projection)와 1:1로 매핑되는 평탄한(flat) 구조다.
 * 프런트의 장소 타입은 이것 하나로 통일한다 (TSK-FE-014: 응답과 맞지 않던 중첩 구조 `Place`/`PetPolicy` 제거).
 */
export interface PlaceSearchItem {
  id: string;
  publicDataId?: string;
  /** 데이터 출처 (TSK-DATA-016·018): TOURAPI 한국관광공사, KCISA 한국문화정보원, MOIS 행정안전부(동물병원), 없으면 직접 등록 */
  dataSource?: 'TOURAPI' | 'KCISA' | 'MOIS' | null;
  /** 원본 정보 기준 시각(ISO). 문화정보원 장소는 최종작성일 */
  sourceUpdatedAt?: string | null;
  name: string;
  category: PlaceCategory;
  categoryName: string;
  address: string;
  latitude: number;
  longitude: number;
  phone: string | null;
  /** 운영시간 안내(여러 줄 평문). 공공데이터 장소는 상세 화면을 처음 열 때 채워진다 */
  operatingHours: string | null;
  /** 장소 소개(평문, 줄바꿈 포함). 공공데이터 장소는 상세 화면을 처음 열 때 채워진다 */
  description?: string | null;
  imageUrl: string | null;
  rating: number;
  reviewCount: number;
  maxWeightLimitKg: number | null;
  allowedSizes: SizeCategory[] | null;
  /** 위도/경도 조건이 주어졌을 때만 값이 채워지는 DB 계산 거리(km) */
  distanceKm: number | null;
  /** 목록용 작은 대표 이미지 (없으면 imageUrl 사용) */
  thumbnailUrl?: string | null;
  /** 대표 이미지 공공누리 유형 */
  imageCopyrightType?: string | null;
  /** 방문자 사진: 공식 사진(imageUrl)이 없을 때만 최신 리뷰 사진 (TSK-BE-039) */
  reviewImageUrl?: string | null;
  reviewThumbnailUrl?: string | null;
  detailInfo?: PlaceDetailInfo | null;
  galleryImages?: PlaceGalleryImage[] | null;
  petPolicyDetail?: PetPolicyDetail | null;
  /** 실내 출입 가능 여부. true=가능 확인, false=불가 확인, null=정보 없음 */
  isIndoorAllowed?: boolean | null;
  /** 방문자 확인: 고른 크기의 공식 정보가 없지만 그 크기의 같이 다녀왔어요 기록이 있음. 검색 목록에서만 (TSK-BE-047) */
  visitorSizeConfirmed?: boolean;
  /** 방문자 기록: 같이 다녀왔어요 집계. 상세 조회에서만 (TSK-BE-044) */
  visitSummary?: PlaceVisitSummary | null;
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

/** 장소 상세의 방문자 기록 (공식 동반 조건과 따로 보여 준다, ADR-018) */
export interface PlaceVisitSummary {
  count: number;
  sizeCounts: Record<SizeCategory, number>;
  indoorYes: number;
  indoorNo: number;
  maxWeightKg: number | null;
}

/** 장소 검색 요청 쿼리 파라미터 (`PlaceSearchCondition` + Pageable) */
export interface PlaceSearchParams {
  latitude?: number;
  longitude?: number;
  radiusKm?: number;
  keyword?: string;
  category?: PlaceCategory;
  maxWeight?: number;
  sizeCategory?: SizeCategory;
  /** true면 sizeCategory 허용이 확인된 장소만. 기본은 확인 장소 먼저 + 크기 정보 없는 장소 뒤에 포함 */
  sizeVerifiedOnly?: boolean;
  page?: number;
  size?: number;
}

export type MatchStatus = 'PASS' | 'WARN' | 'DENY' | 'INFO';

export interface MatchResult {
  status: MatchStatus;
  message: string;
}
