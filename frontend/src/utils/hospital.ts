/**
 * 동물병원 화면용 유틸 (TSK-FE-039, ADR-017).
 * 병원 정보는 행정안전부(이름·주소·전화), 진료 시간은 문화정보원 CSV에서 붙인 "진료 시간: …\n쉬는 날: …" 평문이다.
 */

/** 동반 조건 대신 영업 정보를 보여 주는 카테고리. 서버 검색도 이 둘에는 크기·체중 조건을 적용하지 않는다 (TSK-BE-041) */
export const SERVICE_CATEGORIES = ['HOSPITAL', 'SALON'] as const;

export function isServiceCategory(category: string | null | undefined): boolean {
  return !!category && (SERVICE_CATEGORIES as readonly string[]).includes(category);
}

/**
 * 하루 종일 진료하는 병원인지. "매일 00:00~24:00"이나 "24시간"만 본다.
 * "월~금 10:00~24:00"처럼 밤늦게까지만 하는 곳이나 일부 요일만 24시간인 곳은 24시가 아니다.
 */
export function isOpen24Hours(hours: string | null | undefined): boolean {
  if (!hours) return false;
  return /매일\s*00:00\s*~\s*24:00/.test(hours) || /24\s*시간/.test(hours);
}

/** "진료 시간: …\n쉬는 날: …"을 항목별로 나눈다. "이름: 값" 모양이 아닌 줄은 이름 없이 둔다 */
export function parseHospitalHours(hours: string | null | undefined): { label: string | null; value: string }[] {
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

/** 전화 걸기 링크. 숫자·하이픈이 아닌 글자는 뺀다. 번호가 없으면 null */
export function telHref(phone: string | null | undefined): string | null {
  const digits = phone?.replace(/[^0-9+]/g, '') ?? '';
  return digits.length >= 7 ? `tel:${digits}` : null;
}
