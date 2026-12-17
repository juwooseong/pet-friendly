import {
  galleryOf,
  homepageUrl,
  kakaoDirectionsUrl,
  parseServiceHours,
  petRequirementBadges,
  policyTip,
  sourceText,
  telUrl,
  visitDetailParts,
  visitSizeText,
} from '@/places/detail';
import { placeDetail } from '../test-utils/places';

describe('장소 상세 규칙 (웹과 같음)', () => {
  test('사진: 상세 사진 목록 → 대표 사진 → 방문자 사진 순으로 하나만 고른다', () => {
    expect(
      galleryOf(
        placeDetail({
          imageUrl: 'https://img/main.jpg',
          galleryImages: [{ url: 'http://img/1.jpg', thumbnailUrl: 'x', copyrightType: 'Type3' }],
        })
      )
    ).toEqual([{ uri: 'https://img/1.jpg', copyrightType: 'Type3', visitor: false }]);
    expect(galleryOf(placeDetail({ imageUrl: 'https://img/main.jpg', imageCopyrightType: 'Type1' }))).toEqual([
      { uri: 'https://img/main.jpg', copyrightType: 'Type1', visitor: false },
    ]);
    expect(galleryOf(placeDetail({ reviewImageUrl: '/api/v1/review-images/r.jpg' }))).toEqual([
      { uri: 'https://petspot.example/api/v1/review-images/r.jpg', copyrightType: null, visitor: true },
    ]);
    expect(galleryOf(placeDetail())).toEqual([]);
  });

  test('동반 조건 배지는 근거가 있는 것만 (실내 null은 표시하지 않음)', () => {
    expect(
      petRequirementBadges(
        placeDetail({
          isIndoorAllowed: false,
          petPolicyDetail: { accompanyScope: 'PARTIAL_AREAS', leashRequired: true, maxPetCount: 2 },
        })
      )
    ).toEqual(['일부 구역만 동반 가능', '실내 출입 불가', '목줄 필수', '최대 2마리']);
    expect(petRequirementBadges(placeDetail({ isIndoorAllowed: null }))).toEqual([]);
  });

  test('안내 한 줄: 정보가 있으면 다시 확인, 없으면 전화 또는 리뷰로', () => {
    expect(policyTip(placeDetail({ allowedSizes: ['SMALL'] }))).toContain('한 번 더');
    expect(policyTip(placeDetail({ phone: '02-123-4567' }))).toContain('전화로 확인');
    expect(policyTip(placeDetail({ phone: ' ' }))).toContain('리뷰로 알려');
  });

  test('진료 시간을 항목별로 나누고, 전화번호는 숫자만', () => {
    expect(parseServiceHours('진료 시간: 매일 09:00~21:00\n쉬는 날: 없음\n점심 13~14시')).toEqual([
      { label: '진료 시간', value: '매일 09:00~21:00' },
      { label: '쉬는 날', value: '없음' },
      { label: null, value: '점심 13~14시' },
    ]);
    expect(telUrl('02) 123-4567')).toBe('tel:021234567');
    expect(telUrl('123')).toBeNull();
  });

  test('출처: 관광공사는 그 사진의 공공누리 유형, 문화정보원은 한국 날짜 기준일, 행정안전부는 진료 시간 출처', () => {
    const tour = placeDetail({ dataSource: 'TOURAPI', imageCopyrightType: 'Type1' });
    expect(sourceText(tour, { uri: 'u', copyrightType: 'Type3', visitor: false })).toBe(
      '사진·정보 출처: 한국관광공사 · 공공누리 제3유형(출처표시·변경금지)'
    );
    expect(sourceText(tour, { uri: 'u', copyrightType: null, visitor: true })).toBe(
      '정보 출처: 한국관광공사 · 공공누리 제1유형(출처표시)'
    );
    expect(sourceText(placeDetail({ dataSource: 'KCISA', sourceUpdatedAt: '2025-03-23T16:00:00Z' }), null)).toBe(
      '정보 출처: 한국문화정보원 · 정보 기준일 2025-03-24'
    );
    expect(sourceText(placeDetail({ dataSource: 'MOIS', operatingHours: '진료 시간: 09~18' }), null)).toBe(
      '정보 출처: 행정안전부 · 진료 시간 한국문화정보원'
    );
    expect(sourceText(placeDetail({ dataSource: null, publicDataId: null }), null)).toBeNull();
  });

  test('방문자 기록 문구: 있었던 일로만, 조사 이/가', () => {
    const summary = { count: 4, sizeCounts: { SMALL: 3, MEDIUM: 0, LARGE: 2 }, indoorYes: 2, indoorNo: 0, maxWeightKg: 14 };
    expect(visitSizeText(summary)).toBe('소형 3·대형 2가 다녀갔어요');
    expect(visitSizeText({ ...summary, sizeCounts: { SMALL: 1, MEDIUM: 0, LARGE: 0 } })).toBe('소형 1이 다녀갔어요');
    expect(visitDetailParts(summary)).toEqual(['실내 함께 2', '가장 무거운 친구 14kg']);
  });

  test('링크: 홈페이지는 http(s)만, 길찾기는 좌표가 있을 때만', () => {
    expect(homepageUrl(placeDetail({ detailInfo: { homepage: 'javascript:alert(1)' } }))).toBeNull();
    expect(homepageUrl(placeDetail({ detailInfo: { homepage: 'https://cafe.example' } }))).toBe('https://cafe.example');
    expect(kakaoDirectionsUrl({ name: '멍 카페', latitude: 37.5, longitude: 127 })).toBe(
      'https://map.kakao.com/link/to/%EB%A9%8D%20%EC%B9%B4%ED%8E%98,37.5,127'
    );
    expect(kakaoDirectionsUrl({ name: 'x', latitude: null, longitude: null })).toBeNull();
  });
});
