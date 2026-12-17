// 테스트는 항상 같은 API 주소로 (개발용 .env 값에 기대지 않는다)
process.env.EXPO_PUBLIC_API_BASE_URL = 'https://petspot.example/api/v1';

// 안전 영역(노치·내비게이션 바) 값: 라이브러리가 주는 테스트용 값
jest.mock('react-native-safe-area-context', () => require('react-native-safe-area-context/jest/mock').default);
