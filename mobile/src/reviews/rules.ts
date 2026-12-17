import type { Review, ReviewCreateRequest, ReviewUpdateRequest, ReviewVisit, VisitIndoor } from '@/types/review';

/**
 * 리뷰 화면 규칙 (TSK-APP-006, 웹 PlaceDetailPage·utils/visit.ts와 같은 문구).
 * 같이 다녀왔어요 기록은 공식 동반 조건이 아니므로 "다녀왔어요"처럼 있었던 일로만 말한다 (ADR-018).
 */

export const REVIEW_MAX_LENGTH = 1000;

export const VISIT_INDOOR_OPTIONS: { value: VisitIndoor; label: string }[] = [
  { value: 'YES', label: '실내 함께 들어갔어요' },
  { value: 'NO', label: '실내는 못 들어갔어요' },
  { value: 'UNKNOWN', label: '잘 모르겠어요' },
];

/** 리뷰 한 개의 칩: "소형견과 다녀왔어요", 실내를 골랐으면 "실내 함께" / "실내 못 들어감" */
export function reviewVisitChips(visit: ReviewVisit | null | undefined): string[] {
  if (!visit) return [];
  const sizeWord = { SMALL: '소형견', MEDIUM: '중형견', LARGE: '대형견' }[visit.petSize] ?? '반려동물';
  const chips = [`${sizeWord}과 다녀왔어요`];
  if (visit.indoor === 'YES') chips.push('실내 함께');
  if (visit.indoor === 'NO') chips.push('실내 못 들어감');
  return chips;
}

/** "2026. 12. 17." (웹과 같이 날짜만) */
export function formatReviewDate(createdAt: string): string {
  const date = new Date(createdAt);
  if (Number.isNaN(date.getTime())) return createdAt;
  return `${date.getFullYear()}. ${date.getMonth() + 1}. ${date.getDate()}.`;
}

/** 리뷰 사진: 고르지 않음 / 저장된 사진 그대로 / 새로 고른 사진(기기 안 주소) */
export type ReviewPhoto =
  | { kind: 'none' }
  | { kind: 'existing'; imageUrl: string; thumbnailUrl: string | null }
  | { kind: 'new'; uri: string; width: number; height: number };

export interface ReviewDraft {
  rating: number;
  content: string;
  photo: ReviewPhoto;
  visitEnabled: boolean;
  /** 같이 다녀온 반려동물. 수정할 때 null이면 저장된 기록을 그대로 둔다 */
  petId: string | null;
  indoor: VisitIndoor;
}

export function emptyDraft(defaultPetId: string | null): ReviewDraft {
  return { rating: 0, content: '', photo: { kind: 'none' }, visitEnabled: false, petId: defaultPetId, indoor: 'UNKNOWN' };
}

/** 수정 화면의 처음 값: 저장된 리뷰 그대로 (같이 다녀왔어요는 반려동물을 다시 고르기 전까지 그대로) */
export function draftFromReview(review: Review): ReviewDraft {
  return {
    rating: review.rating,
    content: review.content,
    photo: review.imageUrl
      ? { kind: 'existing', imageUrl: review.imageUrl, thumbnailUrl: review.thumbnailUrl }
      : { kind: 'none' },
    visitEnabled: !!review.visit,
    petId: null,
    indoor: review.visit?.indoor ?? 'UNKNOWN',
  };
}

/** 보내기 전 확인. 문제가 있으면 안내 문구, 괜찮으면 빈 문자열 */
export function draftProblem(draft: ReviewDraft): string {
  if (draft.rating < 1 || draft.rating > 5) return '별점을 골라 주세요.';
  if (!draft.content.trim()) return '리뷰 내용을 적어 주세요.';
  if (draft.content.length > REVIEW_MAX_LENGTH) return `리뷰는 ${REVIEW_MAX_LENGTH}자까지 쓸 수 있어요.`;
  return '';
}

const visitOf = (draft: ReviewDraft) =>
  draft.visitEnabled && draft.petId ? { petId: draft.petId, indoor: draft.indoor } : undefined;

/** 새 리뷰. uploadedImageUrl은 새로 고른 사진을 올리고 받은 주소 */
export function createRequest(placeId: string, draft: ReviewDraft, uploadedImageUrl?: string): ReviewCreateRequest {
  return {
    placeId,
    rating: draft.rating,
    content: draft.content.trim(),
    imageUrl: uploadedImageUrl,
    visit: visitOf(draft),
  };
}

/** 리뷰 수정: 바뀐 것만 보낸다 (사진을 뺐으면 '', 같이 다녀왔어요를 껐으면 removeVisit) */
export function updateRequest(original: Review, draft: ReviewDraft, uploadedImageUrl?: string): ReviewUpdateRequest {
  const request: ReviewUpdateRequest = { rating: draft.rating, content: draft.content.trim() };
  if (draft.photo.kind === 'new') request.imageUrl = uploadedImageUrl;
  else if (draft.photo.kind === 'none' && original.imageUrl) request.imageUrl = '';
  const visit = visitOf(draft);
  if (visit) request.visit = visit;
  else if (!draft.visitEnabled && original.visit) request.removeVisit = true;
  return request;
}

/** 내 리뷰 (한 장소에 하나만 쓸 수 있다 — 서버 DUPLICATE_REVIEW) */
export function findMyReview(reviews: Review[], userId: string | null): Review | null {
  if (!userId) return null;
  return reviews.find((review) => review.userId === userId) ?? null;
}
