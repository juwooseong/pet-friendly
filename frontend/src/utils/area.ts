import type { AreaList, AreaPage, AreaSummary, AreaTypeInfo, AreaTypeSlug, PlaceArea } from '@/types/area';
import type { SizeCategory } from '@/types/user';

/**
 * 지역 모음 화면 글 (TSK-FE-051, ADR-022). 모든 문장은 서버 집계 숫자로만 만든다 — 지어낸 말은 넣지 않는다.
 */

export const AREA_TYPE_SLUGS: readonly AreaTypeSlug[] = ['cafe', 'hotel', 'park', 'culture', 'shopping', 'hospital', 'salon'];

export const isAreaTypeSlug = (value: unknown): value is AreaTypeSlug =>
  typeof value === 'string' && (AREA_TYPE_SLUGS as readonly string[]).includes(value);

/** 모음 주소: 시군구가 없으면 시도 전체 */
export function areaPath(sido: string, sigungu: string | null | undefined, type?: AreaTypeSlug | string): string {
  return ['/area', sido, sigungu, type].filter(Boolean).join('/');
}

/** "애견동반 카페" / "동물병원" — 병원·미용은 동반이 아니라 유형 이름만 */
export function typePhrase(type: Pick<AreaTypeInfo, 'label' | 'companion'>): string {
  return type.companion ? `애견동반 ${type.label}` : type.label;
}

/** H1: "서울 강남구 애견동반 카페 24곳" */
export function areaHeading(page: Pick<AreaPage, 'label' | 'type' | 'summary'>): string {
  return `${page.label} ${typePhrase(page.type)} ${page.summary.total}곳`;
}

export function areaTitle(page: Pick<AreaPage, 'label' | 'type' | 'summary'>): string {
  return `${areaHeading(page)} | PetSpot 펫스팟`;
}

export interface SummaryChip {
  key: keyof AreaSummary;
  text: string;
}

/** 조건 요약: 0인 것은 빼고, 병원·미용은 최근 확인만 */
export function summaryChips(summary: AreaSummary, companion: boolean): SummaryChip[] {
  const chips: SummaryChip[] = companion
    ? [
        { key: 'largeOk', text: `대형견 가능 ${summary.largeOk}곳` },
        { key: 'smallOnly', text: `소형견만 ${summary.smallOnly}곳` },
        { key: 'indoorOk', text: `실내 가능 ${summary.indoorOk}곳` },
        { key: 'sizeUnknown', text: `크기 정보 없음 ${summary.sizeUnknown}곳` },
        { key: 'recentlyConfirmed', text: `한 달 안 방문자 확인 ${summary.recentlyConfirmed}곳` },
      ]
    : [{ key: 'recentlyConfirmed', text: `한 달 안 방문자 확인 ${summary.recentlyConfirmed}곳` }];
  return chips.filter((chip) => summary[chip.key] > 0);
}

/** 받침이 있으면 "이", 없으면 "가" (공원이 / 카페가) */
export function subjectParticle(word: string): '이' | '가' {
  const code = word.charCodeAt(word.length - 1) - 0xac00;
  if (code < 0 || code > 11171) return '가';
  return code % 28 === 0 ? '가' : '이';
}

export interface FaqItem {
  question: string;
  answer: string;
}

/** 자주 묻는 질문: 집계로 답할 수 있는 것만 (동반 장소만) */
export function areaFaq(page: Pick<AreaPage, 'label' | 'type' | 'summary'>): FaqItem[] {
  const { summary, type, label } = page;
  if (!type.companion) return [];
  const where = `${label} ${typePhrase(type)}`;
  const items: FaqItem[] = [
    {
      question: `${label}에서 대형견과 갈 수 있는 ${type.label}${subjectParticle(type.label)} 있나요?`,
      answer:
        summary.largeOk > 0
          ? `${where} ${summary.total}곳 중 ${summary.largeOk}곳이 대형견 동반 가능으로 알려져 있어요.`
          : `${where} ${summary.total}곳 중 대형견 동반이 확인된 곳은 아직 없어요.`,
    },
    {
      question: `실내까지 같이 들어갈 수 있나요?`,
      answer:
        summary.indoorOk > 0
          ? `${summary.indoorOk}곳이 실내 동반 가능으로 확인됐어요. 나머지는 야외만 되거나 정보가 없어요.`
          : `실내 동반이 확인된 곳은 아직 없어요. 야외 자리만 되는 곳이 많아요.`,
    },
  ];
  if (summary.sizeUnknown > 0) {
    items.push({
      question: '크기 정보가 없는 곳은 어떻게 하나요?',
      answer: `${summary.sizeUnknown}곳은 받는 크기가 알려지지 않았어요. 가기 전에 전화로 확인해 주세요.`,
    });
  }
  return items;
}

const SIZE_ORDER: readonly SizeCategory[] = ['SMALL', 'MEDIUM', 'LARGE'];
const SIZE_LABEL: Record<SizeCategory, string> = { SMALL: '소형', MEDIUM: '중형', LARGE: '대형' };

/** 목록 한 줄: "소형·중형견 가능" / "크기 정보 없음". 병원·미용은 null */
export function sizeText(sizes: readonly SizeCategory[] | null | undefined, companion: boolean): string | null {
  if (!companion) return null;
  if (!sizes) return '크기 정보 없음';
  if (sizes.length === 0) return null;
  const names = SIZE_ORDER.filter((size) => sizes.includes(size)).map((size) => SIZE_LABEL[size]);
  return `${names.join('·')}견 가능`;
}

/** 시도 안에서 부를 시군구 이름: 보통 "강남구", 전남광주의 옛 광주 구는 "광주 서구" (label이 시도 이름으로 시작하지 않음) */
export function sigunguShort(sidoLabel: string, sigungu: { name: string; label: string }): string {
  return sigungu.label.startsWith(`${sidoLabel} `) ? sigungu.name : sigungu.label;
}

/**
 * 장소 상세 탭 제목 (TSK-FE-052, 서버 SeoService.placeTitle과 같은 규칙): "콩이카페 - 서울 강남구 애견동반 카페 | PetSpot 펫스팟".
 * 지역을 아직 못 받았거나 동반 불가로 확인된 곳([])이면 업종 이름으로.
 */
export function placeDocTitle(
  place: { name: string; categoryName: string; allowedSizes?: readonly string[] | null },
  area: PlaceArea | null
): string {
  if (!area) return `${place.name} - ${place.categoryName} | PetSpot 펫스팟`;
  const noPets = Array.isArray(place.allowedSizes) && place.allowedSizes.length === 0;
  const kind = area.type.companion && !noPets ? typePhrase(area.type) : area.type.label;
  return `${place.name} - ${area.sigungu?.label ?? area.sido.label} ${kind} | PetSpot 펫스팟`;
}

export interface Crumb {
  label: string;
  to: string | null;
}

/** 상세 화면 지역 경로: 홈 › 서울 › 강남구 › 카페 (마지막도 모음 링크) */
export function placeCrumbs(area: PlaceArea): Crumb[] {
  const crumbs: Crumb[] = [
    { label: '홈', to: '/' },
    { label: area.sido.label, to: areaPath(area.sido.slug, null) },
  ];
  if (area.sigungu) {
    crumbs.push({ label: sigunguShort(area.sido.label, area.sigungu), to: areaPath(area.sido.slug, area.sigungu.slug) });
  }
  crumbs.push({ label: area.type.label, to: areaPath(area.sido.slug, area.sigungu?.slug, area.type.slug) });
  return crumbs;
}

/** 모음 페이지 경로: 홈 › 지역 › 서울 › 강남구 › 카페(현재) */
export function areaCrumbs(page: Pick<AreaPage, 'sido' | 'sigungu' | 'type'>): Crumb[] {
  const crumbs: Crumb[] = [
    { label: '홈', to: '/' },
    { label: '지역', to: '/area' },
    { label: page.sido.label, to: areaPath(page.sido.slug, null) },
  ];
  if (page.sigungu) crumbs.push({ label: sigunguShort(page.sido.label, page.sigungu), to: areaPath(page.sido.slug, page.sigungu.slug) });
  crumbs.push({ label: page.type.label, to: null });
  return crumbs;
}

export interface PopularArea {
  to: string;
  label: string;
  count: number;
}

/** 홈 "인기 지역": 동반 장소가 많은 시군구×유형(쇼핑은 체인 매장이라 뺌), 시군구마다 하나 */
export function popularAreas(list: AreaList, limit = 8): PopularArea[] {
  const kinds: readonly AreaTypeSlug[] = ['cafe', 'hotel', 'park'];
  const candidates = list.sidos.flatMap((sido) =>
    sido.sigungus.flatMap((sigungu) =>
      sigungu.types
        .filter((t) => kinds.includes(t.type))
        .map((t) => ({
          key: `${sido.slug}/${sigungu.slug}`,
          to: areaPath(sido.slug, sigungu.slug, t.type),
          label: `${sigungu.label} ${t.label}`,
          count: t.count,
        }))
    )
  );
  candidates.sort((a, b) => b.count - a.count || a.label.localeCompare(b.label, 'ko'));
  const seen = new Set<string>();
  const picked: PopularArea[] = [];
  for (const c of candidates) {
    if (seen.has(c.key)) continue;
    seen.add(c.key);
    picked.push({ to: c.to, label: c.label, count: c.count });
    if (picked.length >= limit) break;
  }
  return picked;
}

/** 검색엔진에 보여 줄지: 3곳 미만 모음은 noindex (서버 SSI는 TSK-BE-052) */
export function setRobots(index: boolean): void {
  let tag = document.head.querySelector<HTMLMetaElement>('meta[name="robots"]');
  if (index) {
    tag?.remove();
    return;
  }
  if (!tag) {
    tag = document.createElement('meta');
    tag.name = 'robots';
    document.head.appendChild(tag);
  }
  tag.content = 'noindex, follow';
}
