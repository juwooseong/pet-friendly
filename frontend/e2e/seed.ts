/** E2E 백엔드 주소 (playwright.config.ts의 BACKEND_PORT와 같은 환경변수를 읽는다) */
export const E2E_BACKEND_URL = `http://127.0.0.1:${process.env.E2E_BACKEND_PORT ?? 8090}`;

/** E2E 시드 데이터 (global-setup.ts가 넣고, 테스트가 이름으로 찾는다) */
export const SEED_PLACE = {
  id: 'e2e00000-0000-4000-8000-000000000001',
  // 공공데이터 장소가 아니어야(public_data_id 없음) 상세 화면에서 TourAPI를 호출하지 않는다
  name: 'E2E 리뷰 테스트 카페',
  category: 'CAFE',
  categoryName: '카페',
  address: '서울특별시 중구 세종대로 110',
  latitude: 37.5663,
  longitude: 126.9779,
} as const;

/**
 * 동물병원 시드 (TSK-QA-005). 카페에서 북쪽으로 약 300m. 행정안전부 장소처럼 출처 MOIS로 넣어
 * 상세 화면이 TourAPI를 부르지 않게 한다. 진료 시간이 "매일 00:00~24:00"이라 "24시"로 보인다.
 */
export const SEED_HOSPITAL = {
  id: 'e2e00000-0000-4000-8000-000000000002',
  publicDataId: 'mois:e2e-hospital-1',
  name: 'E2E 24시 동물병원',
  category: 'HOSPITAL',
  categoryName: '동물병원',
  address: '서울특별시 중구 세종대로 120',
  latitude: 37.5690,
  longitude: 126.9779,
  phone: '02-1234-5678',
  operatingHours: '진료 시간: 매일 00:00~24:00\n쉬는 날: 연중무휴',
} as const;

/**
 * 사용자 참여 흐름 시드 (TSK-QA-006). 리뷰 흐름 테스트("리뷰 없음"으로 시작)와 섞이지 않게 장소를 따로 둔다.
 * 처음 동반 조건은 소형만, 실내 모름. 제보 승인으로 소형·중형·대형, 실내 가능이 되어야 한다.
 */
export const SEED_REPORT_PLACE = {
  id: 'e2e00000-0000-4000-8000-000000000003',
  name: 'E2E 제보 테스트 카페',
  category: 'CAFE',
  categoryName: '카페',
  address: '서울특별시 중구 세종대로 130',
  latitude: 37.5640,
  longitude: 126.9779,
} as const;

/** 회원가입 비밀번호 정책(영문+숫자+특수문자, 8자 이상)을 만족하는 테스트 비밀번호 */
export const E2E_PASSWORD = 'E2eTest!2026';
