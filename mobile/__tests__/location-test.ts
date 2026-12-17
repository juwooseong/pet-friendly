import * as Location from 'expo-location';
import { DEFAULT_COORDS, getCurrentCoords } from '@/places/location';

jest.mock('expo-location', () => ({
  Accuracy: { Balanced: 3 },
  requestForegroundPermissionsAsync: jest.fn(),
  getLastKnownPositionAsync: jest.fn(),
  getCurrentPositionAsync: jest.fn(),
}));

const mocked = Location as jest.Mocked<typeof Location>;
const position = (latitude: number, longitude: number) =>
  ({ coords: { latitude, longitude } }) as Location.LocationObject;

describe('내 위치 (TSK-APP-003)', () => {
  beforeEach(() => jest.resetAllMocks());

  test('권한을 거절하면 서울 시청 좌표와 이유', async () => {
    mocked.requestForegroundPermissionsAsync.mockResolvedValue({ granted: false } as Location.LocationPermissionResponse);
    await expect(getCurrentCoords()).resolves.toEqual({ coords: DEFAULT_COORDS, fallbackReason: 'denied' });
    expect(mocked.getCurrentPositionAsync).not.toHaveBeenCalled();
  });

  test('최근 위치가 있으면 그걸, 없으면 새로 받는다', async () => {
    mocked.requestForegroundPermissionsAsync.mockResolvedValue({ granted: true } as Location.LocationPermissionResponse);
    mocked.getLastKnownPositionAsync.mockResolvedValueOnce(position(35.1, 129.0));
    await expect(getCurrentCoords()).resolves.toEqual({
      coords: { latitude: 35.1, longitude: 129.0 },
      fallbackReason: null,
    });

    mocked.getLastKnownPositionAsync.mockResolvedValueOnce(null);
    mocked.getCurrentPositionAsync.mockResolvedValueOnce(position(33.5, 126.5));
    await expect(getCurrentCoords()).resolves.toMatchObject({ coords: { latitude: 33.5 } });
  });

  test('위치를 못 받으면(위치 꺼짐 등) 기본 위치', async () => {
    mocked.requestForegroundPermissionsAsync.mockResolvedValue({ granted: true } as Location.LocationPermissionResponse);
    mocked.getLastKnownPositionAsync.mockResolvedValue(null);
    mocked.getCurrentPositionAsync.mockRejectedValue(new Error('Location services are disabled'));
    await expect(getCurrentCoords()).resolves.toEqual({ coords: DEFAULT_COORDS, fallbackReason: 'unavailable' });
  });
});
