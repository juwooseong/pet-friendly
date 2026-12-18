import type { PageResponse } from './api';
import type { PlaceCategory, PlaceSearchItem } from './place';

/** 지역×유형 모음 API (TSK-BE-051, ADR-022) */
export type AreaTypeSlug = 'cafe' | 'hotel' | 'park' | 'culture' | 'shopping' | 'hospital' | 'salon';

export interface AreaTypeCount {
  type: AreaTypeSlug;
  category: PlaceCategory;
  label: string;
  count: number;
}

export interface AreaSigunguItem {
  slug: string;
  name: string;
  /** "서울 강남구", 옛 광주 구는 "광주 서구" */
  label: string;
  types: AreaTypeCount[];
}

export interface AreaSidoItem {
  slug: string;
  name: string;
  label: string;
  types: AreaTypeCount[];
  sigungus: AreaSigunguItem[];
}

export interface AreaList {
  minPlaces: number;
  sidos: AreaSidoItem[];
}

export interface AreaRegion {
  slug: string;
  name: string;
  label: string;
}

export interface AreaTypeInfo {
  slug: AreaTypeSlug;
  category: PlaceCategory;
  label: string;
  /** 동반 장소인지 — 병원·미용은 false */
  companion: boolean;
}

export interface AreaSummary {
  total: number;
  smallOnly: number;
  largeOk: number;
  sizeUnknown: number;
  indoorOk: number;
  recentlyConfirmed: number;
}

export interface AreaLink {
  sido: string;
  sigungu: string;
  label: string;
  count: number;
}

export interface AreaPage {
  sido: AreaRegion;
  sigungu: AreaRegion | null;
  type: AreaTypeInfo;
  label: string;
  indexable: boolean;
  summary: AreaSummary;
  places: PageResponse<PlaceSearchItem>;
  otherTypes: AreaTypeCount[];
  nearby: AreaLink[];
}

/** 장소 하나의 지역 경로 (GET /places/{id}/area) */
export interface PlaceArea {
  sido: AreaRegion;
  sigungu: AreaRegion | null;
  type: AreaTypeInfo;
  count: number;
  indexable: boolean;
}
