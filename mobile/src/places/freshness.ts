import type { PlaceSummary } from '@/types/place';

/**
 * 정보 최신성 문구 (TSK-APP-009, 웹 utils/freshness.ts와 같은 규칙). 서버가 준 마지막 확인일(`lastCheckedAt`)·확인 주체(`lastCheckedBy`)·
 * 오래된 정보(`stale`, 1년보다 전 — TSK-BE-049 PlaceFreshness)를 화면 글로 바꾼다.
 */

const DAY_MS = 24 * 60 * 60 * 1000;

/** "오늘", "3일 전", "5개월 전", "2년 전". 날짜가 없거나 잘못됐으면 null */
export function relativeCheckedText(iso: string | null | undefined, now: Date = new Date()): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  const days = Math.floor((now.getTime() - date.getTime()) / DAY_MS);
  if (days < 1) return '오늘';
  if (days < 30) return `${days}일 전`;
  const months = Math.floor(days / 30);
  if (months < 12) return `${months}개월 전`;
  return `${Math.floor(days / 365)}년 전`;
}

/** 상세 화면 한 줄: "마지막 확인 3개월 전 · 방문자 확인" / "마지막 확인 1년 전 · 공식 정보" / "마지막 확인일 정보 없음" */
export function lastCheckedLine(place: Pick<PlaceSummary, 'lastCheckedAt' | 'lastCheckedBy'>, now: Date = new Date()): string {
  const when = relativeCheckedText(place.lastCheckedAt, now);
  if (!when) return '마지막 확인일 정보 없음';
  const by = place.lastCheckedBy === 'VISITOR' ? '방문자 확인' : '공식 정보';
  return `마지막 확인 ${when} · ${by}`;
}

export const STALE_LABEL = '오래된 정보';
export const STALE_HINT = '1년 넘게 확인되지 않은 정보예요. 가기 전에 꼭 확인해 주세요.';
