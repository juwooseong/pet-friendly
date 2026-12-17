import type { PlaceDetail, SizeCategory } from '@/types/place';
import type { InfoProposal, PlaceReportRequest, PolicyProposal, ReportStatus, ReportType } from '@/types/report';

/**
 * 정보 수정 제보 규칙 (TSK-APP-007, 웹 frontend/src/utils/report.ts·PlaceReportPage와 같음).
 * 지금 장소 값을 미리 채워 두고, 달라진 칸만 보낸다. 관리자가 확인한 뒤에만 장소에 반영된다.
 */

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

const SIZE_ORDER: SizeCategory[] = ['SMALL', 'MEDIUM', 'LARGE'];
const SIZE_LABEL: Record<SizeCategory, string> = { SMALL: '소형', MEDIUM: '중형', LARGE: '대형' };
const yesNo = (value: boolean) => (value ? '가능' : '불가');

/** 동물병원·미용은 동반 조건 제보를 받지 않는다 */
export function reportTypesFor(service: boolean): ReportType[] {
  return service ? ['INFO', 'CLOSED'] : ['POLICY', 'INFO', 'CLOSED'];
}

/** 가능 / 불가 / 모름(null) */
export type TriState = boolean | null;

export interface ReportForm {
  sizes: SizeCategory[];
  maxWeight: string;
  indoor: TriState;
  outdoor: TriState;
  leashFree: TriState;
  phone: string;
  operatingHours: string;
}

/** 지금 장소 값으로 채운다. 야외·목줄 프리존은 공개된 값이 없어 "모름"에서 시작 */
export function formFromPlace(place: PlaceDetail): ReportForm {
  return {
    sizes: [...(place.allowedSizes ?? [])],
    maxWeight: place.maxWeightLimitKg != null ? String(place.maxWeightLimitKg) : '',
    indoor: place.isIndoorAllowed ?? null,
    outdoor: null,
    leashFree: null,
    phone: place.phone ?? '',
    operatingHours: place.operatingHours ?? '',
  };
}

function sameSizes(a: readonly string[] | null | undefined, b: readonly string[]): boolean {
  const left = [...(a ?? [])].sort();
  const right = [...b].sort();
  return left.length === right.length && left.every((size, i) => size === right[i]);
}

/** 동반 조건: 지금 값과 달라진 칸만. 잘못된 입력이면 안내 문구(string) */
export function policyFromForm(form: ReportForm, place: PlaceDetail): PolicyProposal | string {
  const policy: PolicyProposal = {};
  if (!sameSizes(place.allowedSizes, form.sizes)) {
    if (form.sizes.length === 0) {
      return '허용 크기를 하나 이상 골라 주세요. 동반을 받지 않게 됐다면 "폐업·동반 중단"으로 알려 주세요.';
    }
    policy.allowedSizes = SIZE_ORDER.filter((size) => form.sizes.includes(size));
  }
  const weightText = form.maxWeight.trim().replace(',', '.');
  if (weightText !== '') {
    const weight = Number(weightText);
    if (!Number.isFinite(weight) || weight < 0.1 || weight > 100) return '최대 체중은 0.1~100kg 사이로 적어 주세요.';
    const current = place.maxWeightLimitKg != null ? Number(place.maxWeightLimitKg) : null;
    if (weight !== current) policy.maxWeightKg = weight;
  }
  if (form.indoor !== null && form.indoor !== (place.isIndoorAllowed ?? null)) policy.indoorAllowed = form.indoor;
  if (form.outdoor !== null) policy.outdoorAllowed = form.outdoor;
  if (form.leashFree !== null) policy.leashFreeZone = form.leashFree;
  return policy;
}

/** 전화·운영시간: 지금 값과 달라진 칸만 */
export function infoFromForm(form: ReportForm, place: PlaceDetail): InfoProposal {
  const info: InfoProposal = {};
  const phone = form.phone.trim();
  const hours = form.operatingHours.trim();
  if (phone && phone !== (place.phone ?? '').trim()) info.phone = phone;
  if (hours && hours !== (place.operatingHours ?? '').trim()) info.operatingHours = hours;
  return info;
}

const NOTHING_CHANGED = '지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.';

/** 보낼 요청. 보낼 수 없으면 안내 문구(string) */
export function buildReportRequest(
  type: ReportType,
  form: ReportForm,
  place: PlaceDetail,
  description: string
): PlaceReportRequest | string {
  const desc = description.trim() || undefined;
  if (type === 'POLICY') {
    const policy = policyFromForm(form, place);
    if (typeof policy === 'string') return policy;
    if (Object.keys(policy).length === 0) return NOTHING_CHANGED;
    return { type, policy, description: desc };
  }
  if (type === 'INFO') {
    const info = infoFromForm(form, place);
    if (Object.keys(info).length === 0) return NOTHING_CHANGED;
    return { type, info, description: desc };
  }
  return { type: 'CLOSED', description: desc };
}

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
