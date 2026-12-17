import { reviewsChanged } from '@/data/changeSignal';

/** 리뷰를 쓰거나 고치거나 지우면 부른다. 장소 상세(평점·리뷰 수·리뷰 목록)·내 리뷰·마이 요약이 다시 받는다 */
export const notifyReviewsChanged = () => reviewsChanged.notify();
export const useReviewsVersion = () => reviewsChanged.useVersion();
