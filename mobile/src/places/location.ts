import * as Location from 'expo-location';

export interface Coords {
  latitude: number;
  longitude: number;
}

export interface LocationResult {
  coords: Coords;
  /** 내 위치를 못 받아 기본 위치를 쓴 이유 (받았으면 null) */
  fallbackReason: 'denied' | 'unavailable' | null;
}

/** 위치 권한을 거절했거나 위치를 못 받으면 쓰는 곳 (웹 산책 예보와 같은 서울 시청) */
export const DEFAULT_COORDS: Coords = { latitude: 37.5665, longitude: 126.978 };
export const DEFAULT_PLACE_NAME = '서울 시청';

const LAST_KNOWN_MAX_AGE_MS = 5 * 60 * 1000;
const POSITION_TIMEOUT_MS = 8000;

function withTimeout<T>(promise: Promise<T>, ms: number): Promise<T> {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('timeout')), ms);
    promise.then(
      (value) => {
        clearTimeout(timer);
        resolve(value);
      },
      (err) => {
        clearTimeout(timer);
        reject(err);
      }
    );
  });
}

/**
 * 내 위치 (TSK-APP-003). 5분 안에 받은 위치가 있으면 그걸 쓰고, 없으면 새로 받는다(8초까지).
 * 권한 거절·위치 꺼짐·시간 초과면 서울 시청 좌표와 이유를 돌려준다 - 화면은 이유를 안내만 하고 그대로 검색한다.
 */
export async function getCurrentCoords(): Promise<LocationResult> {
  try {
    const permission = await Location.requestForegroundPermissionsAsync();
    if (!permission.granted) return { coords: DEFAULT_COORDS, fallbackReason: 'denied' };

    const recent = await Location.getLastKnownPositionAsync({ maxAge: LAST_KNOWN_MAX_AGE_MS });
    const position =
      recent ??
      (await withTimeout(
        Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced }),
        POSITION_TIMEOUT_MS
      ));
    return { coords: { latitude: position.coords.latitude, longitude: position.coords.longitude }, fallbackReason: null };
  } catch {
    return { coords: DEFAULT_COORDS, fallbackReason: 'unavailable' };
  }
}

export function fallbackMessage(reason: LocationResult['fallbackReason']): string | null {
  if (reason === 'denied') return `위치 권한이 없어 ${DEFAULT_PLACE_NAME} 근처로 보여 드려요. 설정에서 위치를 허용할 수 있어요.`;
  if (reason === 'unavailable') return `내 위치를 찾지 못해 ${DEFAULT_PLACE_NAME} 근처로 보여 드려요.`;
  return null;
}
