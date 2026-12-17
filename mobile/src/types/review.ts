import type { SizeCategory } from './place';

/** 리뷰 API 모양 (백엔드 ReviewResponseDto, 웹 frontend/src/types/review.ts) */

/** 같이 다녀왔어요: 실내에 함께 들어갔는지 (TSK-BE-044) */
export type VisitIndoor = 'YES' | 'NO' | 'UNKNOWN';

/** 리뷰의 같이 다녀왔어요 기록. 크기·체중은 기록한 때의 값 */
export interface ReviewVisit {
  petSize: SizeCategory;
  petWeightKg: number | null;
  indoor: VisitIndoor;
}

export interface Review {
  id: string;
  placeId: string;
  placeName: string;
  userId: string;
  userNickname: string;
  userAvatarUrl: string | null;
  rating: number;
  content: string;
  /** 사진 원본 (크게 보기, 없으면 null) */
  imageUrl: string | null;
  /** 목록용 정사각형 썸네일 (없으면 null) */
  thumbnailUrl: string | null;
  visit: ReviewVisit | null;
  createdAt: string;
}

/** POST /reviews */
export interface ReviewCreateRequest {
  placeId: string;
  rating: number;
  content: string;
  imageUrl?: string;
  visit?: { petId: string; indoor: VisitIndoor };
}

/** PUT /reviews/{id}. imageUrl: 생략=그대로, ''=사진 삭제. visit: 생략=그대로, removeVisit=지움 */
export interface ReviewUpdateRequest {
  rating: number;
  content: string;
  imageUrl?: string;
  visit?: { petId: string; indoor: VisitIndoor };
  removeVisit?: boolean;
}

/** POST /review-images 응답 */
export interface ReviewImageUpload {
  imageUrl: string;
  thumbnailUrl: string;
}
