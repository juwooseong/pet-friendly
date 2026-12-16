import type { SizeCategory } from './user';

/** 제보 종류: 동반 조건 · 전화·운영시간 · 폐업·동반 중단 (TSK-BE-045) */
export type ReportType = 'POLICY' | 'INFO' | 'CLOSED';
/** 대기 · 반영됨 · 반영 안 됨 */
export type ReportStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

/** 동반 조건 제보 값 (바꾸자는 칸만) */
export interface PolicyProposal {
  allowedSizes?: SizeCategory[];
  maxWeightKg?: number;
  indoorAllowed?: boolean;
  outdoorAllowed?: boolean;
  leashFreeZone?: boolean;
}

/** 전화·운영시간 제보 값 (바꾸자는 칸만) */
export interface InfoProposal {
  phone?: string;
  operatingHours?: string;
}

/** `POST /places/{placeId}/reports` 요청 */
export interface PlaceReportRequest {
  type: ReportType;
  policy?: PolicyProposal;
  info?: InfoProposal;
  description?: string;
}

/** 백엔드 `PlaceReportResponseDto` (보낸 직후, `GET /users/me/reports`) */
export interface PlaceReport {
  id: string;
  placeId: string;
  placeName: string;
  type: ReportType;
  proposed: PolicyProposal & InfoProposal;
  description: string | null;
  status: ReportStatus;
  rejectReason: string | null;
  createdAt: string;
  processedAt: string | null;
}

/** 관리자 목록 한 건의 장소 지금 값 (백엔드 `AdminReportResponseDto.CurrentPlace`) */
export interface AdminReportPlace {
  id: string;
  name: string;
  category: string;
  categoryName: string | null;
  address: string | null;
  allowedSizes: SizeCategory[] | null;
  maxWeightKg: number | null;
  indoorAllowed: boolean | null;
  outdoorAllowed: boolean | null;
  leashFreeZone: boolean | null;
  petPolicySource: string | null;
  phone: string | null;
  operatingHours: string | null;
  hidden: boolean;
  adminHidden: boolean;
}

/** `GET /admin/reports` 한 건 (TSK-BE-046) */
export interface AdminReport {
  id: string;
  type: ReportType;
  proposed: PolicyProposal & InfoProposal;
  description: string | null;
  status: ReportStatus;
  rejectReason: string | null;
  appliedChanges: Record<string, { before: unknown; after: unknown }> | null;
  createdAt: string;
  processedAt: string | null;
  reporterId: string;
  reporterNickname: string;
  place: AdminReportPlace;
}
