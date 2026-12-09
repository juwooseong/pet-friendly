/**
 * 산책 지수·예보의 위치 (TSK-FE-040, TSK-FE-041).
 * 처음 화면에서는 권한 창을 띄우지 않는다: 이미 허락했으면 내 위치, 아니면 서울. "내 위치로 보기"를 눌렀을 때만 묻는다.
 */
export type Point = { latitude: number; longitude: number };

export const canLocate = (): boolean => typeof navigator !== 'undefined' && 'geolocation' in navigator;

export const getPosition = (): Promise<Point | null> =>
  new Promise((resolve) => {
    if (!canLocate()) {
      resolve(null);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ latitude: position.coords.latitude, longitude: position.coords.longitude }),
      () => resolve(null),
      { timeout: 5000, maximumAge: 10 * 60 * 1000 }
    );
  });

/** 이미 허락한 경우에만 true. Permissions API가 없으면 묻지 않은 것으로 본다 */
export const isLocationGranted = async (): Promise<boolean> => {
  try {
    const result = await navigator.permissions?.query({ name: 'geolocation' as PermissionName });
    return result?.state === 'granted';
  } catch {
    return false;
  }
};

/** 권한 창 없이 쓸 수 있는 내 위치. 없으면 null */
export const getGrantedPosition = async (): Promise<Point | null> =>
  canLocate() && (await isLocationGranted()) ? getPosition() : null;
