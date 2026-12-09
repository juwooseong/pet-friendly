import { describe, it, expect } from 'vitest';
import { formatSourceDate, imageFitClass, isHttpUrl, kakaoDirectionsUrl, koglLicenseLabel, placeSourceName } from './publicData';

describe('publicData utils', () => {
  it('공공누리 유형 코드를 읽을 수 있는 문구로 바꾸고, 모르는 값은 "공공누리"로 표시한다', () => {
    expect(koglLicenseLabel('Type1')).toBe('공공누리 제1유형(출처표시)');
    expect(koglLicenseLabel('Type3')).toBe('공공누리 제3유형(출처표시·변경금지)');
    expect(koglLicenseLabel(null)).toBe('공공누리');
  });

  it('변경금지 유형(제3·4유형) 이미지는 자르지 않고, 그 외에는 틀에 맞게 자른다 (TSK-FE-021)', () => {
    expect(imageFitClass('Type3')).toBe('object-contain');
    expect(imageFitClass('Type4')).toBe('object-contain');
    expect(imageFitClass('Type1')).toBe('object-cover');
    expect(imageFitClass('Type2')).toBe('object-cover');
    expect(imageFitClass(null)).toBe('object-cover');
  });

  it('http/https 주소만 링크로 허용한다', () => {
    expect(isHttpUrl('https://example.com')).toBe(true);
    expect(isHttpUrl('http://example.com')).toBe(true);
    expect(isHttpUrl('javascript:alert(1)')).toBe(false);
    expect(isHttpUrl(null)).toBe(false);
  });

  it('카카오맵 길찾기 링크는 장소명을 인코딩하고 좌표를 붙인다', () => {
    expect(kakaoDirectionsUrl('와룡공원 & 숲', 37.59, 126.99)).toBe(
      'https://map.kakao.com/link/to/%EC%99%80%EB%A3%A1%EA%B3%B5%EC%9B%90%20%26%20%EC%88%B2,37.59,126.99'
    );
  });

  it('장소 출처 기관: 문화정보원·관광공사·행정안전부, 출처 값이 없던 응답은 공공데이터 ID로, 직접 등록은 null (TSK-FE-037)', () => {
    expect(placeSourceName({ dataSource: 'KCISA', publicDataId: 'kcisa:abc' })).toBe('한국문화정보원');
    expect(placeSourceName({ dataSource: 'TOURAPI', publicDataId: '123' })).toBe('한국관광공사');
    expect(placeSourceName({ dataSource: 'MOIS', publicDataId: 'mois:1' })).toBe('행정안전부');
    expect(placeSourceName({ publicDataId: '123' })).toBe('한국관광공사');
    expect(placeSourceName({ dataSource: null })).toBeNull();
  });

  it('정보 기준일은 한국 날짜로 (UTC로 와도 하루 밀리지 않음)', () => {
    expect(formatSourceDate('2022-11-30T00:00:00+09:00')).toBe('2022-11-30');
    expect(formatSourceDate('2022-11-29T15:00:00Z')).toBe('2022-11-30');
    expect(formatSourceDate(null)).toBeNull();
    expect(formatSourceDate('not-a-date')).toBeNull();
  });
});
