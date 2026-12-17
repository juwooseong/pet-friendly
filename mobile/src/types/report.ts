import type { SizeCategory } from './place';

/** 정보 수정 제보 (백엔드 TSK-BE-045, 웹 frontend/src/types/report.ts) */

/** 동반 조건 · 전화·운영시간 · 폐업·동반 중단 */
export type ReportType = 'POLICY' | 'INFO' | 'CLOSED';
/** 확인 중 · 반영됨 · 반영 안 됨 */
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

/** POST /places/{placeId}/reports */
export interface PlaceReportRequest {
  type: ReportType;
  policy?: PolicyProposal;
  info?: InfoProposal;
  description?: string;
}

/** 보낸 직후 응답, GET /users/me/reports */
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
