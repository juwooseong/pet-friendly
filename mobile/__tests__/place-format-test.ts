import {
  absoluteImageUrl,
  formatDistance,
  formatRating,
  imageSources,
  isOpen24Hours,
  isSizeUnverified,
} from '@/places/format';
import { place } from '../test-utils/places';

describe('장소 표시 규칙 (웹과 같음)', () => {
  test('사진 순서: 목록은 공식 작은 사진 → 공식 원본 → 방문자 사진, 같은 주소는 한 번만', () => {
    const p = place({
      imageUrl: 'http://tong.visitkorea.or.kr/a.jpg',
      thumbnailUrl: 'https://tong.visitkorea.or.kr/a_s.jpg',
      reviewImageUrl: '/api/v1/review-images/r.jpg',
      reviewThumbnailUrl: '/api/v1/review-images/r.jpg',
    });
    expect(imageSources(p)).toEqual([
      { uri: 'https://tong.visitkorea.or.kr/a_s.jpg', visitor: false },
      { uri: 'https://tong.visitkorea.or.kr/a.jpg', visitor: false },
      { uri: 'https://petspot.example/api/v1/review-images/r.jpg', visitor: true },
    ]);
    expect(imageSources(p, false)[0].uri).toBe('https://tong.visitkorea.or.kr/a.jpg');
    expect(imageSources(place())).toEqual([]);
    expect(absoluteImageUrl('  ')).toBeNull();
  });

  test('리뷰가 없으면 평점 대신 "평가 없음"', () => {
    expect(formatRating(0, 0)).toBe('평가 없음');
    expect(formatRating(4.25, 3)).toBe('4.3');
  });

  test('24시는 매일 00:00~24:00이나 24시간만', () => {
    expect(isOpen24Hours('진료 시간: 매일 00:00~24:00')).toBe(true);
    expect(isOpen24Hours('24시간 진료')).toBe(true);
    expect(isOpen24Hours('월~금 10:00~24:00')).toBe(false);
  });

  test('거리: 1km 아래는 m', () => {
    expect(formatDistance(0.42)).toBe('420m');
    expect(formatDistance(3.456)).toBe('3.5km');
    expect(formatDistance(null)).toBeNull();
  });

  test('크기 조건 확인 필요: 크기를 골랐고 크기 정보가 없을 때만, 병원·미용은 아님', () => {
    expect(isSizeUnverified(place(), 'SMALL')).toBe(true);
    expect(isSizeUnverified(place({ allowedSizes: ['SMALL'] }), 'SMALL')).toBe(false);
    expect(isSizeUnverified(place(), null)).toBe(false);
    expect(isSizeUnverified(place({ category: 'HOSPITAL' }), 'SMALL')).toBe(false);
  });
});
