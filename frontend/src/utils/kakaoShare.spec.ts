import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';

const PLACE = { id: 'p1', name: '콩이 카페', address: '서울 중구', categoryName: '카페', imageUrl: 'https://img.example/a.jpg' };
const ORIGIN = 'https://petspot.example';

describe('kakaoShare', () => {
  beforeEach(() => {
    vi.resetModules();
    delete (window as any).Kakao;
    document.head.innerHTML = '';
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it('위치 템플릿: 장소 이름·주소, 상세 링크, https 이미지가 아니면 대표 이미지', async () => {
    const { kakaoLocationTemplate } = await import('./kakaoShare');

    const template = kakaoLocationTemplate(PLACE, ORIGIN);
    expect(template).toMatchObject({
      objectType: 'location',
      address: '서울 중구',
      addressTitle: '콩이 카페',
      content: {
        title: '콩이 카페',
        description: '카페 · 서울 중구',
        imageUrl: 'https://img.example/a.jpg',
        link: { webUrl: `${ORIGIN}/place/p1`, mobileWebUrl: `${ORIGIN}/place/p1` },
      },
    });
    expect(kakaoLocationTemplate({ ...PLACE, imageUrl: 'http://tong.visitkorea.or.kr/a.jpg' }, ORIGIN).content.imageUrl)
      .toBe(`${ORIGIN}/images/og-image.png`);
    expect(kakaoLocationTemplate({ ...PLACE, imageUrl: null }, ORIGIN).content.imageUrl).toBe(`${ORIGIN}/images/og-image.png`);
  });

  it('키가 있으면 SDK를 한 번만 불러와 초기화하고 카카오톡으로 보낸다', async () => {
    vi.stubEnv('VITE_KAKAO_MAP_APP_KEY', 'test-key');
    const { sharePlace } = await import('./kakaoShare');
    const sendDefault = vi.fn();
    const init = vi.fn();

    const pending = sharePlace(PLACE);
    const script = document.head.querySelector('script') as HTMLScriptElement;
    expect(script.src).toContain('kakao_js_sdk');
    (window as any).Kakao = { isInitialized: () => false, init, Share: { sendDefault } };
    script.onload?.(new Event('load'));

    await expect(pending).resolves.toBe('kakao');
    expect(init).toHaveBeenCalledWith('test-key');
    expect(sendDefault).toHaveBeenCalledWith(expect.objectContaining({ objectType: 'location', addressTitle: '콩이 카페' }));
    expect(document.head.querySelectorAll('script')).toHaveLength(1);
  });

  it('키가 없으면 기기 공유 창을 쓰고, 사용자가 닫으면 cancelled', async () => {
    vi.stubEnv('VITE_KAKAO_MAP_APP_KEY', '');
    const share = vi.fn().mockResolvedValueOnce(undefined).mockRejectedValueOnce(Object.assign(new Error('x'), { name: 'AbortError' }));
    vi.stubGlobal('navigator', { share, clipboard: { writeText: vi.fn() } });
    const { sharePlace } = await import('./kakaoShare');

    await expect(sharePlace(PLACE)).resolves.toBe('native');
    expect(share).toHaveBeenCalledWith(expect.objectContaining({ url: `${window.location.origin}/place/p1` }));
    await expect(sharePlace(PLACE)).resolves.toBe('cancelled');
  });

  it('SDK를 못 불러오고 공유 창도 없으면 링크를 복사하고, 복사도 안 되면 failed', async () => {
    vi.stubEnv('VITE_KAKAO_MAP_APP_KEY', 'test-key');
    const writeText = vi.fn().mockResolvedValueOnce(undefined).mockRejectedValueOnce(new Error('denied'));
    vi.stubGlobal('navigator', { clipboard: { writeText } });
    const { sharePlace } = await import('./kakaoShare');

    const first = sharePlace(PLACE);
    (document.head.querySelector('script') as HTMLScriptElement).onerror?.(new Event('error'));
    await expect(first).resolves.toBe('copied');
    expect(writeText).toHaveBeenCalledWith(`${window.location.origin}/place/p1`);

    const second = sharePlace(PLACE);
    (document.head.querySelector('script:last-of-type') as HTMLScriptElement).onerror?.(new Event('error'));
    await expect(second).resolves.toBe('failed');
  });
});
