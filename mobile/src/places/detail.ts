import { WEB_BASE_URL } from '@/config';
import type { PlaceDetail, PlaceVisitSummary, SizeCategory } from '@/types/place';
import { absoluteImageUrl, isServiceCategory } from './format';

/**
 * 장소 상세 표시 규칙 (TSK-APP-004). 웹 PlaceDetailPage·utils(visit·hospital·publicData)와 같은 문구·규칙.
 * 근거 없는 항목은 보여 주지 않는다 (ADR-007: null = 정보 없음).
 */

export interface GalleryImage {
  uri: string;
  copyrightType: string | null;
  visitor: boolean;
}

/** 사진: 상세 사진 목록 → 없으면 대표 사진 1장 → 그것도 없으면 방문자 사진 1장 */
export function galleryOf(place: PlaceDetail): GalleryImage[] {
  const gallery = (place.galleryImages ?? [])
    .map((image) => ({ uri: absoluteImageUrl(image.url), copyrightType: image.copyrightType ?? null, visitor: false }))
    .filter((image): image is GalleryImage => !!image.uri);
  if (gallery.length > 0) return gallery;
  const main = absoluteImageUrl(place.imageUrl);
  if (main) return [{ uri: main, copyrightType: place.imageCopyrightType, visitor: false }];
  const visitor = absoluteImageUrl(place.reviewImageUrl);
  return visitor ? [{ uri: visitor, copyrightType: null, visitor: true }] : [];
}

export function petRequirementBadges(place: PlaceDetail): string[] {
  const d = place.petPolicyDetail ?? {};
  const badges: string[] = [];
  if (d.accompanyScope === 'ALL_AREAS') badges.push('전 구역 동반 가능');
  if (d.accompanyScope === 'PARTIAL_AREAS') badges.push('일부 구역만 동반 가능');
  if (place.isIndoorAllowed === true) badges.push('실내 동반 가능');
  if (place.isIndoorAllowed === false) badges.push('실내 출입 불가');
  if (d.leashRequired) badges.push('목줄 필수');
  if (d.carrierRequired) badges.push('이동장·유모차 필요');
  if (d.vaccinationRequired) badges.push('예방접종 필수');
  if (d.muzzleRequiredForDangerousDogs) badges.push('맹견 입마개 필수');
  if (d.maxPetCount) badges.push(`최대 ${d.maxPetCount}마리`);
  return badges;
}

export function hasPetPolicyInfo(place: PlaceDetail): boolean {
  const d = place.petPolicyDetail ?? {};
  return (
    (place.allowedSizes?.length ?? 0) > 0 ||
    place.maxWeightLimitKg != null ||
    petRequirementBadges(place).length > 0 ||
    !!d.allowedPetsText ||
    !!d.etcText
  );
}

/** 동반 조건 아래 한 줄: 정보가 있어도 없어도 "확인부터 해요" */
export function policyTip(place: PlaceDetail): string {
  if (hasPetPolicyInfo(place)) return '공식 정보도 바뀔 수 있어요. 가기 전에 한 번 더, 확인부터 해요.';
  if (place.phone?.trim()) return '동반 조건이 아직 등록되지 않았어요. 가기 전에 전화로 확인부터 해요.';
  return '동반 조건이 아직 등록되지 않았어요. 다녀오시면 리뷰로 알려 주세요.';
}

export function petAmenities(place: PlaceDetail): { label: string; value: string }[] {
  const d = place.petPolicyDetail ?? {};
  return [
    { label: '구비 시설', value: d.facilities },
    { label: '비치 품목', value: d.furnishedItems },
    { label: '구매 가능', value: d.purchasableItems },
    { label: '대여 가능', value: d.rentalItems },
  ].filter((item): item is { label: string; value: string } => !!item.value);
}

export function extraInfoItems(place: PlaceDetail): { label: string; value: string }[] {
  const info = place.detailInfo ?? {};
  return [
    { label: '주차', value: info.parking },
    { label: '문의', value: info.infoCenter },
    { label: '유모차', value: info.babyCarriage },
    { label: '이용 요금', value: info.useFee },
  ].filter((item): item is { label: string; value: string } => !!item.value);
}

/** http(s) 주소만 링크로 (javascript: 같은 값을 막는다) */
export function homepageUrl(place: PlaceDetail): string | null {
  const value = place.detailInfo?.homepage?.trim();
  return value && /^https?:\/\//i.test(value) ? value : null;
}

/** "진료 시간: …\n쉬는 날: …"을 항목별로. "이름: 값" 모양이 아닌 줄은 이름 없이 */
export function parseServiceHours(hours: string | null | undefined): { label: string | null; value: string }[] {
  if (!hours) return [];
  return hours
    .split('\n')
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const match = /^([^:\d]{1,10}):\s*(.+)$/.exec(line);
      return match ? { label: match[1].trim(), value: match[2].trim() } : { label: null, value: line };
    });
}

/** 전화 걸기 주소. 숫자가 7자리 아래면 null */
export function telUrl(phone: string | null | undefined): string | null {
  const digits = phone?.replace(/[^0-9+]/g, '') ?? '';
  return digits.length >= 7 ? `tel:${digits}` : null;
}

export function kakaoDirectionsUrl(place: Pick<PlaceDetail, 'name' | 'latitude' | 'longitude'>): string | null {
  if (place.latitude == null || place.longitude == null) return null;
  return `https://map.kakao.com/link/to/${encodeURIComponent(place.name)},${place.latitude},${place.longitude}`;
}

export function placeWebUrl(id: string): string {
  return `${WEB_BASE_URL}/place/${id}`;
}

/** 기기 공유 창 문구 (카카오톡도 이 창에서 고른다) */
export function shareMessage(place: PlaceDetail): string {
  return [`[PetSpot] ${place.name}`, place.address, placeWebUrl(place.id)].filter(Boolean).join('\n');
}

const KOGL_LABELS: Record<string, string> = {
  Type1: '공공누리 제1유형(출처표시)',
  Type2: '공공누리 제2유형(출처표시·상업적 이용금지)',
  Type3: '공공누리 제3유형(출처표시·변경금지)',
  Type4: '공공누리 제4유형(출처표시·상업적 이용금지·변경금지)',
};

function formatSourceDate(iso: string | null): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  // 한국 날짜 YYYY-MM-DD
  const kst = new Date(date.getTime() + 9 * 60 * 60 * 1000);
  return kst.toISOString().slice(0, 10);
}

/**
 * 출처 문구 (웹과 같음). 직접 등록한 장소는 null.
 * 관광공사는 공공누리 유형, 문화정보원은 정보 기준일, 행정안전부(병원·미용)는 진료 시간 출처를 함께.
 */
export function sourceText(place: PlaceDetail, image: GalleryImage | null): string | null {
  const source =
    place.dataSource === 'KCISA'
      ? '한국문화정보원'
      : place.dataSource === 'MOIS'
        ? '행정안전부'
        : place.dataSource === 'TOURAPI' || (!place.dataSource && place.publicDataId)
          ? '한국관광공사'
          : null;
  if (!source) return null;
  const label = image && !image.visitor ? '사진·정보 출처' : '정보 출처';
  if (source === '행정안전부') return `${label}: 행정안전부${place.operatingHours ? ' · 진료 시간 한국문화정보원' : ''}`;
  if (source === '한국문화정보원') {
    const date = formatSourceDate(place.sourceUpdatedAt);
    return `${label}: 한국문화정보원${date ? ` · 정보 기준일 ${date}` : ''}`;
  }
  const type = image?.copyrightType ?? place.imageCopyrightType;
  return `${label}: 한국관광공사 · ${(type && KOGL_LABELS[type]) || '공공누리'}`;
}

const SIZE_ORDER: SizeCategory[] = ['SMALL', 'MEDIUM', 'LARGE'];
const SIZE_SHORT: Record<SizeCategory, string> = { SMALL: '소형', MEDIUM: '중형', LARGE: '대형' };
/** 숫자 뒤 조사 이/가 (2·4·5·9로 끝나면 "가") */
const subjectParticle = (n: number) => ([2, 4, 5, 9].includes(n % 10) ? '가' : '이');

/** "소형 3·중형 1이 다녀갔어요" - 있었던 일로만 말하고 "가능"이라고 하지 않는다 */
export function visitSizeText(summary: PlaceVisitSummary): string {
  const sizes = SIZE_ORDER.filter((size) => (summary.sizeCounts?.[size] ?? 0) > 0);
  if (sizes.length === 0) return '';
  const text = sizes.map((size) => `${SIZE_SHORT[size]} ${summary.sizeCounts[size]}`).join('·');
  return `${text}${subjectParticle(summary.sizeCounts[sizes[sizes.length - 1]])} 다녀갔어요`;
}

export function visitDetailParts(summary: PlaceVisitSummary): string[] {
  const parts: string[] = [];
  if (summary.indoorYes > 0) parts.push(`실내 함께 ${summary.indoorYes}`);
  if (summary.indoorNo > 0) parts.push(`실내 못 들어감 ${summary.indoorNo}`);
  if (summary.maxWeightKg != null) parts.push(`가장 무거운 친구 ${summary.maxWeightKg}kg`);
  return parts;
}

export function isSalon(place: PlaceDetail): boolean {
  return place.category === 'SALON';
}

export { isServiceCategory };
