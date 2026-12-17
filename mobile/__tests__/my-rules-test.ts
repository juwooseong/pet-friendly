import { appVersionLabel } from '@/config';
import { petFormErrors, petRequest, sizeFromWeight } from '@/my/petRules';
import { buildReportRequest, formFromPlace, proposalLines } from '@/my/reportRules';
import { placeDetail } from '../test-utils/places';

describe('제보 규칙', () => {
  const place = placeDetail({ allowedSizes: ['SMALL'], maxWeightLimitKg: 10, isIndoorAllowed: false, phone: '02-1', operatingHours: '10~18' });

  test('지금 값을 채우고, 동반 조건은 달라진 칸만 보낸다', () => {
    const form = formFromPlace(place);
    expect(buildReportRequest('POLICY', form, place, '')).toBe('지금 정보와 달라진 칸을 하나 이상 고쳐 주세요.');
    expect(buildReportRequest('POLICY', { ...form, sizes: ['MEDIUM', 'SMALL'], indoor: true, outdoor: true }, place, ' 어제 확인 ')).toEqual({
      type: 'POLICY',
      policy: { allowedSizes: ['SMALL', 'MEDIUM'], indoorAllowed: true, outdoorAllowed: true },
      description: '어제 확인',
    });
    expect(buildReportRequest('POLICY', { ...form, sizes: [] }, place, '')).toContain('허용 크기를 하나 이상');
    expect(buildReportRequest('POLICY', { ...form, maxWeight: '200' }, place, '')).toBe('최대 체중은 0.1~100kg 사이로 적어 주세요.');
  });

  test('전화·운영시간은 바뀐 것만, 폐업은 설명만', () => {
    const form = formFromPlace(place);
    expect(buildReportRequest('INFO', { ...form, phone: '02-2' }, place, '')).toEqual({
      type: 'INFO',
      info: { phone: '02-2' },
      description: undefined,
    });
    expect(buildReportRequest('CLOSED', form, place, '')).toEqual({ type: 'CLOSED', description: undefined });
    expect(proposalLines({ allowedSizes: ['MEDIUM', 'SMALL'], indoorAllowed: false, leashFreeZone: true, phone: '02-2' })).toEqual([
      '허용 크기: 소형·중형',
      '실내: 불가',
      '목줄 프리존: 있음',
      '전화: 02-2',
    ]);
  });
});

describe('반려동물 규칙', () => {
  const today = new Date(2026, 11, 17);
  const form = { name: '콩이', breed: '말티즈', gender: 'MALE' as const, birthDate: '', weightKg: '4,5', neutered: true };

  test('크기는 서버와 같은 체중 기준', () => {
    expect([sizeFromWeight(10), sizeFromWeight(10.1), sizeFromWeight(20), sizeFromWeight(20.1)]).toEqual(['SMALL', 'MEDIUM', 'MEDIUM', 'LARGE']);
  });

  test('필수 칸·체중·생년월일을 확인하고, 요청은 다듬어 보낸다', () => {
    expect(petFormErrors(form, today)).toEqual({});
    expect(petFormErrors({ ...form, name: ' ', weightKg: '0', birthDate: '2027-01-01' }, today)).toEqual({
      name: '이름을 적어 주세요.',
      weightKg: '체중을 0.1kg 이상으로 적어 주세요.',
      birthDate: '생년월일은 오늘보다 뒤일 수 없어요.',
    });
    expect(petFormErrors({ ...form, birthDate: '2020-02-30' }, today).birthDate).toBe('있는 날짜로 적어 주세요.');
    expect(petRequest({ ...form, name: ' 콩이 ' }, '/p.jpg')).toEqual({
      name: '콩이',
      breed: '말티즈',
      gender: 'MALE',
      birthDate: null,
      weightKg: 4.5,
      neutered: true,
      photoUrl: '/p.jpg',
    });
  });
});

describe('appVersionLabel', () => {
  it('설치 파일은 버전과 빌드 번호, Expo Go는 개발로', () => {
    expect(appVersionLabel('1.0.0', '3', false)).toBe('버전 1.0.0 (3)');
    expect(appVersionLabel('1.0.0', '2.300', true)).toBe('버전 1.0.0 (개발)');
    expect(appVersionLabel('1.0.0', null, false)).toBe('버전 1.0.0');
  });
});
