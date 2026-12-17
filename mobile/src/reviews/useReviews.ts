import { useCallback, useEffect, useState } from 'react';
import { Alert } from 'react-native';
import { ApiError, api } from '@/api/client';
import { useSession } from '@/auth/useSession';
import type { Review } from '@/types/review';
import { notifyReviewsChanged, useReviewsVersion } from './reviewEvents';

type ListState = { key: string; status: 'ok'; reviews: Review[] } | { key: string; status: 'error'; message: string };

const messageOf = (err: unknown, fallback: string) => (err instanceof ApiError ? err.message : fallback);

/** 목록 하나 받기: key가 바뀌거나 리뷰가 바뀌면(reviewEvents) 다시 받는다. key가 null이면 받지 않는다 */
function useReviewList(key: string | null, path: string, fallback: string) {
  const version = useReviewsVersion();
  const [state, setState] = useState<ListState | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!key) return;
    let cancelled = false;
    api
      .get<Review[]>(path)
      .then((reviews) => {
        if (!cancelled) setState({ key, status: 'ok', reviews: Array.isArray(reviews) ? reviews : [] });
      })
      .catch((err) => {
        if (!cancelled) setState({ key, status: 'error', message: messageOf(err, fallback) });
      });
    return () => {
      cancelled = true;
    };
  }, [key, path, fallback, version, attempt]);

  const retry = useCallback(() => setAttempt((n) => n + 1), []);
  const current = key && state?.key === key ? state : null;
  return {
    reviews: current?.status === 'ok' ? current.reviews : [],
    error: current?.status === 'error' ? current.message : '',
    loading: !!key && !current,
    retry,
  };
}

/** 장소의 리뷰 (최신순, 서버가 전부 준다) */
export function usePlaceReviews(placeId: string) {
  return useReviewList(placeId, `/places/${placeId}/reviews`, '리뷰를 불러오지 못했어요.');
}

/** 내가 쓴 리뷰. 로그인하지 않았으면 받지 않는다 */
export function useMyReviews() {
  const session = useSession();
  const userId = session && !session.requiresPasswordChange ? session.user.id : null;
  return useReviewList(userId, '/users/me/reviews', '내 리뷰를 불러오지 못했어요.');
}

/** 리뷰 지우기. 성공하면 화면들이 다시 받는다 */
export async function deleteReview(reviewId: string): Promise<void> {
  await api.delete(`/reviews/${reviewId}`);
  notifyReviewsChanged();
}

/** 지우기 전에 한 번 묻는다. 지우는 중인 리뷰 id와 실패 문구를 함께 준다 */
export function useDeleteReview() {
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [error, setError] = useState('');

  const confirmDelete = useCallback((review: Review) => {
    Alert.alert('리뷰 삭제', '이 리뷰를 지울까요? 지운 리뷰는 되돌릴 수 없어요.', [
      { text: '취소', style: 'cancel' },
      {
        text: '삭제',
        style: 'destructive',
        onPress: async () => {
          setDeletingId(review.id);
          setError('');
          try {
            await deleteReview(review.id);
          } catch (err) {
            setError(messageOf(err, '리뷰를 지우지 못했어요.'));
          } finally {
            setDeletingId(null);
          }
        },
      },
    ]);
  }, []);

  return { deletingId, error, confirmDelete };
}

export { messageOf as reviewErrorMessage };
