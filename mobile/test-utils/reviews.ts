import type { Review } from '@/types/review';

/** 리뷰 테스트용 기본값 (필요한 칸만 덮어쓴다) */
export function review(overrides: Partial<Review> = {}): Review {
  return {
    id: 'r1',
    placeId: 'p1',
    placeName: '멍멍 카페',
    userId: 'u2',
    userNickname: '댕댕이아빠',
    userAvatarUrl: null,
    rating: 4,
    content: '넓고 좋아요',
    imageUrl: null,
    thumbnailUrl: null,
    visit: null,
    createdAt: '2026-12-17T10:00:00+09:00',
    ...overrides,
  };
}
