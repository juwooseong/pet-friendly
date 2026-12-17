import {
  createRequest,
  draftFromReview,
  draftProblem,
  emptyDraft,
  findMyReview,
  formatReviewDate,
  reviewVisitChips,
  updateRequest,
} from '@/reviews/rules';
import { review } from '../test-utils/reviews';

describe('리뷰 규칙', () => {
  test('같이 다녀왔어요 칩과 날짜', () => {
    expect(reviewVisitChips({ petSize: 'MEDIUM', petWeightKg: 12, indoor: 'YES' })).toEqual(['중형견과 다녀왔어요', '실내 함께']);
    expect(reviewVisitChips({ petSize: 'SMALL', petWeightKg: 3, indoor: 'UNKNOWN' })).toEqual(['소형견과 다녀왔어요']);
    expect(reviewVisitChips(null)).toEqual([]);
    expect(formatReviewDate('2026-12-17T10:00:00+09:00')).toBe('2026. 12. 17.');
  });

  test('별점과 내용이 있어야 보낸다', () => {
    const draft = emptyDraft(null);
    expect(draftProblem(draft)).toBe('별점을 골라 주세요.');
    expect(draftProblem({ ...draft, rating: 5, content: '  ' })).toBe('리뷰 내용을 적어 주세요.');
    expect(draftProblem({ ...draft, rating: 5, content: '좋아요' })).toBe('');
  });

  test('새 리뷰: 내용은 앞뒤 공백을 빼고, 같이 다녀왔어요는 켜고 반려동물을 골랐을 때만', () => {
    const draft = { ...emptyDraft('pet1'), rating: 5, content: ' 좋아요 ', indoor: 'NO' as const };
    expect(createRequest('p1', draft, '/img.jpg')).toEqual({
      placeId: 'p1',
      rating: 5,
      content: '좋아요',
      imageUrl: '/img.jpg',
      visit: undefined,
    });
    expect(createRequest('p1', { ...draft, visitEnabled: true }).visit).toEqual({ petId: 'pet1', indoor: 'NO' });
  });

  test('수정: 손대지 않은 사진·기록은 보내지 않고, 뺀 사진은 빈 주소, 끈 기록은 removeVisit', () => {
    const original = review({
      imageUrl: '/a.jpg',
      thumbnailUrl: '/a_thumb.jpg',
      visit: { petSize: 'SMALL', petWeightKg: 4, indoor: 'YES' },
    });
    const draft = draftFromReview(original);
    expect(draft).toMatchObject({ rating: 4, visitEnabled: true, petId: null, indoor: 'YES', photo: { kind: 'existing' } });
    expect(updateRequest(original, draft)).toEqual({ rating: 4, content: '넓고 좋아요' });

    expect(updateRequest(original, { ...draft, photo: { kind: 'none' }, visitEnabled: false })).toEqual({
      rating: 4,
      content: '넓고 좋아요',
      imageUrl: '',
      removeVisit: true,
    });
    expect(
      updateRequest(original, { ...draft, photo: { kind: 'new', uri: 'file:///b.jpg', width: 1, height: 1 }, petId: 'pet2' }, '/b.jpg')
    ).toEqual({ rating: 4, content: '넓고 좋아요', imageUrl: '/b.jpg', visit: { petId: 'pet2', indoor: 'YES' } });
  });

  test('내 리뷰 찾기', () => {
    const list = [review({ id: 'a', userId: 'u2' }), review({ id: 'b', userId: 'u1' })];
    expect(findMyReview(list, 'u1')?.id).toBe('b');
    expect(findMyReview(list, null)).toBeNull();
  });
});
