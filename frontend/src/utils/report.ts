import type { PolicyProposal, InfoProposal, ReportStatus, ReportType, AdminReport } from '@/types/report';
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

/** 가능 / 불가 / 모름(null) */
export type TriState = boolean | null;

/** 제보·승인 입력 칸의 값 (ReportValueFields) */
export interface ReportFormValues {
  sizes: SizeCategory[];
  /** 숫자 입력 칸이라 v-model이 숫자를 넣을 수 있다 */
  maxWeight: string | number;
  indoor: TriState;
  outdoor: TriState;
  leashFree: TriState;
  phone: string;
  operatingHours: string;
}

export function emptyFormValues(): ReportFormValues {
  return { sizes: [], maxWeight: '', indoor: null, outdoor: null, leashFree: null, phone: '', operatingHours: '' };
}

/** 비교 기준 (회원 제보: 장소의 지금 값. 관리자 승인: 없음 → 입력한 값을 모두 보냄) */
export interface ReportBaseline {
  allowedSizes?: readonly string[] | null;
  maxWeightKg?: number | null;
  indoorAllowed?: boolean | null;
  phone?: string | null;
  operatingHours?: string | null;
}

/**
 * 입력 칸에서 동반 조건 값을 만든다. 기준이 있으면 기준과 달라진 칸만. 잘못된 입력이면 안내 문구(string).
 */
export function policyFromForm(form: ReportFormValues, baseline?: ReportBaseline): PolicyProposal | string {
  const policy: PolicyProposal = {};
  const sizesChanged = baseline ? !sameSizes(baseline.allowedSizes, form.sizes) : form.sizes.length > 0;
  if (sizesChanged) {
    if (form.sizes.length === 0) {
      return '허용 크기를 하나 이상 골라 주세요. 동반을 받지 않게 됐다면 "폐업·동반 중단"으로 알려 주세요.';
    }
    policy.allowedSizes = SIZE_ORDER.filter((size) => form.sizes.includes(size));
  }
  const weightText = String(form.maxWeight ?? '').trim();
  if (weightText !== '') {
    const weight = Number(weightText);
    if (!Number.isFinite(weight) || weight < 0.1 || weight > 100) return '최대 체중은 0.1~100kg 사이로 적어 주세요.';
    const current = baseline?.maxWeightKg != null ? Number(baseline.maxWeightKg) : null;
    if (!baseline || weight !== current) policy.maxWeightKg = weight;
  }
  if (form.indoor !== null && (!baseline || form.indoor !== (baseline.indoorAllowed ?? null))) policy.indoorAllowed = form.indoor;
  if (form.outdoor !== null) policy.outdoorAllowed = form.outdoor;
  if (form.leashFree !== null) policy.leashFreeZone = form.leashFree;
  return policy;
}

/** 입력 칸에서 전화·운영시간 값을 만든다. 기준이 있으면 기준과 달라진 칸만 */
export function infoFromForm(form: ReportFormValues, baseline?: ReportBaseline): InfoProposal {
  const info: InfoProposal = {};
  const phone = form.phone.trim();
  const hours = form.operatingHours.trim();
  if (phone && (!baseline || phone !== (baseline.phone ?? '').trim())) info.phone = phone;
  if (hours && (!baseline || hours !== (baseline.operatingHours ?? '').trim())) info.operatingHours = hours;
  return info;
}

/** 관리자 "고쳐서 승인": 제보 값으로 입력 칸을 채운다 */
export function formFromProposal(proposed: PolicyProposal & InfoProposal): ReportFormValues {
  return {
    sizes: [...(proposed.allowedSizes ?? [])],
    maxWeight: proposed.maxWeightKg != null ? String(proposed.maxWeightKg) : '',
    indoor: proposed.indoorAllowed ?? null,
    outdoor: proposed.outdoorAllowed ?? null,
    leashFree: proposed.leashFreeZone ?? null,
    phone: proposed.phone ?? '',
    operatingHours: proposed.operatingHours ?? '',
  };
}

const FIELD_LABEL: Record<string, string> = {
  allowedSizes: '허용 크기',
  maxWeightKg: '최대 체중',
  indoorAllowed: '실내 동반',
  outdoorAllowed: '야외 동반',
  leashFreeZone: '목줄 프리존',
  phone: '전화',
  operatingHours: '운영시간',
  petPolicySource: '동반 조건 출처',
  hiddenAt: '검색 노출',
  adminHiddenAt: '관리자 숨김',
};
const FIELD_ORDER = Object.keys(FIELD_LABEL);
const POLICY_SOURCE_LABEL: Record<string, string> = { TOURAPI: '한국관광공사', KCISA: '한국문화정보원', ADMIN: '관리자 확인' };

export const fieldLabel = (field: string) => FIELD_LABEL[field] ?? field;

/** 칸 값을 사람이 읽는 글로. 값이 없으면 "정보 없음" */
export function formatFieldValue(field: string, value: unknown): string {
  if (field === 'hiddenAt') return value ? '숨김' : '노출 중';
  if (field === 'adminHiddenAt') return value ? '숨김' : '아니오';
  if (value === null || value === undefined || value === '') return '정보 없음';
  if (field === 'allowedSizes' && Array.isArray(value)) {
    return value.length === 0 ? '없음' : SIZE_ORDER.filter((s) => value.includes(s)).map((s) => SIZE_LABEL[s]).join('·');
  }
  if (field === 'maxWeightKg') return `${value}kg`;
  if (field === 'leashFreeZone') return value ? '있음' : '없음';
  if (typeof value === 'boolean') return yesNo(value);
  if (field === 'petPolicySource') return POLICY_SOURCE_LABEL[String(value)] ?? String(value);
  return String(value);
}

export interface CompareRow {
  field: string;
  label: string;
  current: string;
  proposed: string;
  changed: boolean;
}

/** 관리자 화면: 지금 값과 제보 값을 나란히 (제보한 칸만, 폐업은 노출 여부) */
export function compareRows(report: AdminReport): CompareRow[] {
  const place = report.place;
  const current: Record<string, unknown> = {
    allowedSizes: place.allowedSizes,
    maxWeightKg: place.maxWeightKg,
    indoorAllowed: place.indoorAllowed,
    outdoorAllowed: place.outdoorAllowed,
    leashFreeZone: place.leashFreeZone,
    phone: place.phone,
    operatingHours: place.operatingHours,
  };
  if (report.type === 'CLOSED') {
    const now = formatFieldValue('hiddenAt', place.hidden);
    return [{ field: 'hiddenAt', label: fieldLabel('hiddenAt'), current: now, proposed: '숨김', changed: !place.hidden }];
  }
  return FIELD_ORDER.filter((field) => field in report.proposed).map((field) => {
    const before = formatFieldValue(field, current[field]);
    const after = formatFieldValue(field, (report.proposed as Record<string, unknown>)[field]);
    return { field, label: fieldLabel(field), current: before, proposed: after, changed: before !== after };
  });
}

/** 승인으로 바뀐 칸: "허용 크기: 정보 없음 → 소형·중형" */
export function appliedChangeLines(changes: Record<string, { before: unknown; after: unknown }> | null): string[] {
  if (!changes) return [];
  return FIELD_ORDER.filter((field) => field in changes).map(
    (field) => `${fieldLabel(field)}: ${formatFieldValue(field, changes[field].before)} → ${formatFieldValue(field, changes[field].after)}`
  );
}
