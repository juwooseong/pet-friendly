import type { PlaceVisitSummary } from '@/types/place';
import type { ReviewVisit } from '@/types/review';
import type { SizeCategory } from '@/types/user';

/**
 * 같이 다녀왔어요 기록 문구 (TSK-FE-042, ADR-018).
 * 방문자 기록은 공식 동반 조건이 아니므로 "다녀갔어요"처럼 있었던 일로만 말하고 "가능"이라고 하지 않는다.
 */

const SIZE_ORDER: SizeCategory[] = ['SMALL', 'MEDIUM', 'LARGE'];
const SIZE_SHORT: Record<SizeCategory, string> = { SMALL: '소형', MEDIUM: '중형', LARGE: '대형' };

/** 숫자 뒤 조사 이/가 (읽을 때 끝소리 기준: 2·4·5·9로 끝나면 "가") */
const subjectParticle = (n: number) => ([2, 4, 5, 9].includes(n % 10) ? '가' : '이');

/** "소형 3·중형 1이 다녀갔어요" */
export function visitSizeText(summary: PlaceVisitSummary): string {
  const sizes = SIZE_ORDER.filter((size) => (summary.sizeCounts?.[size] ?? 0) > 0);
  if (sizes.length === 0) return '';
  const text = sizes.map((size) => `${SIZE_SHORT[size]} ${summary.sizeCounts[size]}`).join('·');
  return `${text}${subjectParticle(summary.sizeCounts[sizes[sizes.length - 1]])} 다녀갔어요`;
}

/** 실내·체중 줄: "실내 함께 2 · 실내 못 들어감 1 · 가장 무거운 친구 14kg" (값이 있는 것만) */
export function visitDetailParts(summary: PlaceVisitSummary): string[] {
  const parts: string[] = [];
  if (summary.indoorYes > 0) parts.push(`실내 함께 ${summary.indoorYes}`);
  if (summary.indoorNo > 0) parts.push(`실내 못 들어감 ${summary.indoorNo}`);
  if (summary.maxWeightKg != null) parts.push(`가장 무거운 친구 ${summary.maxWeightKg}kg`);
  return parts;
}

/** 리뷰 한 개의 칩: "소형견과 다녀왔어요", 실내를 골랐으면 "실내 함께" / "실내 못 들어감" */
export function reviewVisitChips(visit: ReviewVisit | null | undefined): string[] {
  if (!visit) return [];
  const sizeWord = { SMALL: '소형견', MEDIUM: '중형견', LARGE: '대형견' }[visit.petSize] ?? '반려동물';
  const chips = [`${sizeWord}과 다녀왔어요`];
  if (visit.indoor === 'YES') chips.push('실내 함께');
  if (visit.indoor === 'NO') chips.push('실내 못 들어감');
  return chips;
}
