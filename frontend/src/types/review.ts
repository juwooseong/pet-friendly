import type { SizeCategory } from './user';

/** 같이 다녀왔어요: 실내에 함께 들어갔는지 (TSK-BE-044) */
export type VisitIndoor = 'YES' | 'NO' | 'UNKNOWN';

/** 리뷰의 같이 다녀왔어요 기록. 크기·체중은 기록한 때의 값 */
export interface ReviewVisit {
  petSize: SizeCategory;
  petWeightKg: number;
  indoor: VisitIndoor;
}

/** 백엔드 `ReviewResponseDto`(`GET /places/{placeId}/reviews`, `POST /reviews`)와 1:1로 매핑되는 응답 타입 */
export interface Review {
  id: string;
  placeId: string;
  placeName: string;
  userId: string;
  userNickname: string;
  userAvatarUrl: string | null;
  rating: number;
  content: string;
  /** 리뷰 사진 원본 (크게 보기용, 없으면 null) */
  imageUrl: string | null;
  /** 리뷰 목록용 정사각형 썸네일 (없으면 null) */
  thumbnailUrl: string | null;
  /** 같이 다녀왔어요 기록 (없으면 null) */
  visit?: ReviewVisit | null;
  createdAt: string;
}

/** 백엔드 `ReviewCreateRequestDto`(`POST /reviews`)와 1:1로 매핑되는 요청 타입 */
export interface ReviewCreateRequest {
  placeId: string;
  rating: number;
  content: string;
  imageUrl?: string;
  /** 같이 다녀왔어요 (선택): 내 반려동물 ID와 실내 함께 들어감 */
  visit?: { petId: string; indoor: VisitIndoor };
}

/** `POST /review-images` 응답 - imageUrl을 리뷰 등록 요청에 넣는다 */
export interface ReviewImageUpload {
  imageUrl: string;
  thumbnailUrl: string;
}
