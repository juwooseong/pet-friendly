import type { PolicyProposal, InfoProposal, ReportStatus, ReportType } from '@/types/report';
import type { SizeCategory } from '@/types/user';

/** 정보 수정 제보 문구 (TSK-FE-043) */

export const REPORT_TYPE_LABEL: Record<ReportType, string> = {
  POLICY: '동반 조건',
  INFO: '전화·운영시간',
  CLOSED: '폐업·동반 중단',
};

export const REPORT_STATUS_LABEL: Record<ReportStatus, string> = {
  PENDING: '확인 중',
  APPROVED: '반영됨',
  REJECTED: '반영 안 됨',
};

const SIZE_LABEL: Record<SizeCategory, string> = { SMALL: '소형', MEDIUM: '중형', LARGE: '대형' };
const SIZE_ORDER: SizeCategory[] = ['SMALL', 'MEDIUM', 'LARGE'];

const yesNo = (value: boolean) => (value ? '가능' : '불가');

/** 제보한 값을 한 줄씩: "허용 크기: 소형·중형", "실내: 가능", "전화: 02-..." */
export function proposalLines(proposed: PolicyProposal & InfoProposal): string[] {
  const lines: string[] = [];
  if (proposed.allowedSizes?.length) {
    const sizes = SIZE_ORDER.filter((size) => proposed.allowedSizes!.includes(size)).map((size) => SIZE_LABEL[size]);
    lines.push(`허용 크기: ${sizes.join('·')}`);
  }
  if (proposed.maxWeightKg != null) lines.push(`최대 체중: ${proposed.maxWeightKg}kg`);
  if (proposed.indoorAllowed != null) lines.push(`실내: ${yesNo(proposed.indoorAllowed)}`);
  if (proposed.outdoorAllowed != null) lines.push(`야외: ${yesNo(proposed.outdoorAllowed)}`);
  if (proposed.leashFreeZone != null) lines.push(`목줄 프리존: ${proposed.leashFreeZone ? '있음' : '없음'}`);
  if (proposed.phone) lines.push(`전화: ${proposed.phone}`);
  if (proposed.operatingHours) lines.push(`운영시간: ${proposed.operatingHours}`);
  return lines;
}

/** 고친 크기 목록이 지금 값과 같은지 (순서 무관) */
export function sameSizes(a: readonly string[] | null | undefined, b: readonly string[]): boolean {
  const left = [...(a ?? [])].sort();
  const right = [...b].sort();
  return left.length === right.length && left.every((size, i) => size === right[i]);
}
