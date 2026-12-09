import { describe, it, expect } from 'vitest';
import { isOpen24Hours, isServiceCategory, parseHospitalHours, telHref } from './hospital';

describe('hospital utils', () => {
  it('병원·미용만 영업 정보 카테고리로 본다', () => {
    expect(isServiceCategory('HOSPITAL')).toBe(true);
    expect(isServiceCategory('SALON')).toBe(true);
    expect(isServiceCategory('CAFE')).toBe(false);
    expect(isServiceCategory(null)).toBe(false);
  });

  it('매일 00:00~24:00이나 24시간만 24시로 본다', () => {
    expect(isOpen24Hours('진료 시간: 매일 00:00~24:00\n쉬는 날: 연중무휴')).toBe(true);
    expect(isOpen24Hours('진료 시간: 24시간 진료')).toBe(true);
    expect(isOpen24Hours('진료 시간: 월~금 10:00~24:00')).toBe(false);
    expect(isOpen24Hours('진료 시간: 월~금 09:00~20:00, 일 00:00~24:00')).toBe(false);
    expect(isOpen24Hours(null)).toBe(false);
  });

  it('진료 시간·쉬는 날을 항목별로 나눈다', () => {
    expect(parseHospitalHours('진료 시간: 월~금 09:30~19:30, 토 10:00~16:00\n쉬는 날: 매주 일요일')).toEqual([
      { label: '진료 시간', value: '월~금 09:30~19:30, 토 10:00~16:00' },
      { label: '쉬는 날', value: '매주 일요일' },
    ]);
    expect(parseHospitalHours('평일 오전만 진료')).toEqual([{ label: null, value: '평일 오전만 진료' }]);
    expect(parseHospitalHours('월~금 09:30~19:30')).toEqual([{ label: null, value: '월~금 09:30~19:30' }]);
    expect(parseHospitalHours(null)).toEqual([]);
  });

  it('전화 번호를 tel 링크로 바꾼다', () => {
    expect(telHref('02-123-4567')).toBe('tel:021234567');
    expect(telHref('없음')).toBeNull();
    expect(telHref(null)).toBeNull();
  });
});
