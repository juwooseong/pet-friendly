import { describe, expect, it } from 'vitest';
import type { AreaList, AreaSummary, PlaceArea } from '@/types/area';
import {
  areaCrumbs, areaFaq, placeDocTitle, areaHeading, areaPath, isAreaTypeSlug, placeCrumbs, popularAreas, setRobots, sizeText,
  sigunguShort, subjectParticle, summaryChips,
} from './area';

const cafe = { slug: 'cafe', category: 'CAFE', label: '카페', companion: true } as const;
const hospital = { slug: 'hospital', category: 'HOSPITAL', label: '동물병원', companion: false } as const;
const summary: AreaSummary = { total: 24, smallOnly: 2, largeOk: 21, sizeUnknown: 0, indoorOk: 21, recentlyConfirmed: 0 };

describe('area utils', () => {
  it('주소와 유형 slug', () => {
    expect(areaPath('seoul', 'gangnam-gu', 'cafe')).toBe('/area/seoul/gangnam-gu/cafe');
    expect(areaPath('seoul', null, 'cafe')).toBe('/area/seoul/cafe');
    expect(areaPath('seoul', null)).toBe('/area/seoul');
    expect(isAreaTypeSlug('salon')).toBe(true);
    expect(isAreaTypeSlug('gangnam-gu')).toBe(false);
  });

  it('제목: 동반 장소는 "애견동반", 병원은 유형 이름만', () => {
    expect(areaHeading({ label: '서울 강남구', type: cafe, summary })).toBe('서울 강남구 애견동반 카페 24곳');
    expect(areaHeading({ label: '부산', type: hospital, summary: { ...summary, total: 7 } })).toBe('부산 동물병원 7곳');
  });

  it('조건 요약은 0인 것을 빼고, 병원은 최근 확인만', () => {
    expect(summaryChips(summary, true).map((c) => c.text)).toEqual(['대형견 가능 21곳', '소형견만 2곳', '실내 가능 21곳']);
    expect(summaryChips({ ...summary, recentlyConfirmed: 3 }, false).map((c) => c.text)).toEqual(['한 달 안 방문자 확인 3곳']);
  });

  it('자주 묻는 질문은 집계 숫자로만 답하고 조사를 맞춘다', () => {
    const faq = areaFaq({ label: '서울 강남구', type: cafe, summary });
    expect(faq[0]).toEqual({
      question: '서울 강남구에서 대형견과 갈 수 있는 카페가 있나요?',
      answer: '서울 강남구 애견동반 카페 24곳 중 21곳이 대형견 동반 가능으로 알려져 있어요.',
    });
    expect(faq).toHaveLength(2);
    const park = areaFaq({ label: '부산', type: { ...cafe, slug: 'park', label: '공원' }, summary: { ...summary, largeOk: 0, sizeUnknown: 4 } });
    expect(park[0].question).toContain('공원이 있나요');
    expect(park[0].answer).toContain('아직 없어요');
    expect(park[2].answer).toContain('4곳');
    expect(areaFaq({ label: '부산', type: hospital, summary })).toEqual([]);
    expect(subjectParticle('숙소')).toBe('가');
    expect(subjectParticle('문화시설')).toBe('이');
  });

  it('크기 한 줄', () => {
    expect(sizeText(['LARGE', 'SMALL'], true)).toBe('소형·대형견 가능');
    expect(sizeText(null, true)).toBe('크기 정보 없음');
    expect(sizeText(['SMALL'], false)).toBeNull();
  });

  it('지역 경로: 상세는 모든 칸이 링크, 모음은 마지막이 현재 화면', () => {
    const area: PlaceArea = {
      sido: { slug: 'seoul', name: '서울특별시', label: '서울' },
      sigungu: { slug: 'gangnam-gu', name: '강남구', label: '서울 강남구' },
      type: cafe, count: 24, indexable: true,
    };
    expect(placeCrumbs(area)).toEqual([
      { label: '홈', to: '/' },
      { label: '서울', to: '/area/seoul' },
      { label: '강남구', to: '/area/seoul/gangnam-gu' },
      { label: '카페', to: '/area/seoul/gangnam-gu/cafe' },
    ]);
    expect(placeCrumbs({ ...area, sigungu: null }).map((c) => c.to)).toEqual(['/', '/area/seoul', '/area/seoul/cafe']);
    expect(areaCrumbs(area).at(-1)).toEqual({ label: '카페', to: null });
    expect(areaCrumbs(area).map((c) => c.label)).toEqual(['홈', '지역', '서울', '강남구', '카페']);
    expect(sigunguShort('전남광주', { name: '서구', label: '광주 서구' })).toBe('광주 서구');
    expect(sigunguShort('전남광주', { name: '순천시', label: '전남광주 순천시' })).toBe('순천시');
  });

  it('상세 탭 제목: 지역·애견동반 유형, 동반 불가·지역 없음은 업종 이름', () => {
    const area: PlaceArea = {
      sido: { slug: 'seoul', name: '서울특별시', label: '서울' },
      sigungu: { slug: 'gangnam-gu', name: '강남구', label: '서울 강남구' },
      type: cafe, count: 24, indexable: true,
    };
    const place = { name: '콩이카페', categoryName: '음식점·카페', allowedSizes: ['SMALL'] };
    expect(placeDocTitle(place, area)).toBe('콩이카페 - 서울 강남구 애견동반 카페 | PetSpot 펫스팟');
    expect(placeDocTitle({ ...place, allowedSizes: [] }, area)).toBe('콩이카페 - 서울 강남구 카페 | PetSpot 펫스팟');
    expect(placeDocTitle(place, { ...area, sigungu: null, type: hospital })).toBe('콩이카페 - 서울 동물병원 | PetSpot 펫스팟');
    expect(placeDocTitle(place, null)).toBe('콩이카페 - 음식점·카페 | PetSpot 펫스팟');
  });

  it('인기 지역: 카페·숙소·공원 중 많은 순, 시군구마다 하나, 쇼핑은 뺀다', () => {
    const t = (type: string, label: string, count: number) => ({ type, category: 'CAFE', label, count }) as never;
    const list: AreaList = {
      minPlaces: 3,
      sidos: [{
        slug: 'seoul', name: '서울특별시', label: '서울', types: [],
        sigungus: [
          { slug: 'gangnam-gu', name: '강남구', label: '서울 강남구', types: [t('cafe', '카페', 24), t('hotel', '숙소', 30), t('shopping', '쇼핑', 99)] },
          { slug: 'mapo-gu', name: '마포구', label: '서울 마포구', types: [t('park', '공원', 10)] },
        ],
      }],
    };
    expect(popularAreas(list)).toEqual([
      { to: '/area/seoul/gangnam-gu/hotel', label: '서울 강남구 숙소', count: 30 },
      { to: '/area/seoul/mapo-gu/park', label: '서울 마포구 공원', count: 10 },
    ]);
  });

  it('noindex 메타를 넣고 뺀다', () => {
    setRobots(false);
    expect(document.head.querySelector('meta[name="robots"]')?.getAttribute('content')).toBe('noindex, follow');
    setRobots(true);
    expect(document.head.querySelector('meta[name="robots"]')).toBeNull();
  });
});
