/**
 * 장소 카카오톡 공유 (TSK-FE-045).
 * - 카카오 JS SDK(전역 `Kakao`)를 처음 누를 때만 불러온다. 지도 SDK(전역 `kakao.maps`)와 다른 스크립트지만 같은 JavaScript 앱 키를 쓴다.
 * - 키가 없거나 SDK를 못 불러오면 기기 공유 창(navigator.share), 그것도 없으면 링크 복사로 대신한다.
 * - 카카오 공유는 카카오 개발자 콘솔 [플랫폼 > Web]에 등록한 도메인에서만 동작한다.
 */
declare global {
  interface Window {
    Kakao?: any;
  }
}

const SDK_URL = 'https://t1.kakaocdn.net/kakao_js_sdk/2.7.4/kakao.min.js';

export interface SharePlace {
  id: string;
  name: string;
  address: string;
  categoryName?: string | null;
  imageUrl?: string | null;
}

/** 어떻게 공유했는지: 카카오톡 / 기기 공유 창 / 링크 복사 / 사용자가 닫음 / 실패 */
export type ShareResult = 'kakao' | 'native' | 'copied' | 'cancelled' | 'failed';

let sdkPromise: Promise<any> | null = null;

export function loadKakaoSdk(): Promise<any> {
  const appKey = import.meta.env.VITE_KAKAO_MAP_APP_KEY as string | undefined;
  if (!appKey) return Promise.reject(new Error('카카오 앱 키가 없습니다.'));

  const init = (Kakao: any) => {
    if (!Kakao.isInitialized()) Kakao.init(appKey);
    return Kakao;
  };
  if (window.Kakao?.Share) return Promise.resolve(init(window.Kakao));
  if (sdkPromise) return sdkPromise;

  sdkPromise = new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = SDK_URL;
    script.async = true;
    script.crossOrigin = 'anonymous';
    script.onload = () => {
      if (!window.Kakao?.Share) {
        sdkPromise = null;
        reject(new Error('카카오 SDK를 불러오지 못했습니다.'));
        return;
      }
      resolve(init(window.Kakao));
    };
    script.onerror = () => {
      sdkPromise = null;
      reject(new Error('카카오 SDK 스크립트를 불러오지 못했습니다.'));
    };
    document.head.appendChild(script);
  });
  return sdkPromise;
}

export function placeShareUrl(placeId: string, origin = window.location.origin): string {
  return `${origin}/place/${placeId}`;
}

/** 카카오 서버가 가져갈 수 있는 https 이미지만 쓰고, 없으면 사이트 대표 이미지 */
export function shareImageUrl(imageUrl: string | null | undefined, origin = window.location.origin): string {
  return imageUrl && imageUrl.startsWith('https://') ? imageUrl : `${origin}/images/og-image.png`;
}

/** 카카오톡 위치 템플릿 (지도 버튼이 함께 붙는다) */
export function kakaoLocationTemplate(place: SharePlace, origin = window.location.origin) {
  const url = placeShareUrl(place.id, origin);
  const link = { mobileWebUrl: url, webUrl: url };
  return {
    objectType: 'location',
    address: place.address,
    addressTitle: place.name,
    content: {
      title: place.name,
      description: [place.categoryName, place.address].filter(Boolean).join(' · '),
      imageUrl: shareImageUrl(place.imageUrl, origin),
      link,
    },
    buttons: [{ title: '펫스팟에서 보기', link }],
  };
}

export async function sharePlace(place: SharePlace): Promise<ShareResult> {
  try {
    const Kakao = await loadKakaoSdk();
    Kakao.Share.sendDefault(kakaoLocationTemplate(place));
    return 'kakao';
  } catch {
    // 아래 대안으로
  }

  const url = placeShareUrl(place.id);
  if (typeof navigator.share === 'function') {
    try {
      await navigator.share({ title: `${place.name} - 펫스팟`, text: place.address, url });
      return 'native';
    } catch (err) {
      // 사용자가 공유 창을 닫은 것은 실패로 알리지 않는다
      if ((err as Error)?.name === 'AbortError') return 'cancelled';
    }
  }
  try {
    await navigator.clipboard.writeText(url);
    return 'copied';
  } catch {
    return 'failed';
  }
}

export {};
