import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { initAnalytics, trackEvent } from './analytics';

const CONFIG = { prod: true, websiteId: 'site-1', domain: 'petspot.kr' };

const openAt = (url: string) => {
  vi.stubGlobal('location', new URL(url));
};

describe('analytics', () => {
  beforeEach(() => {
    document.head.innerHTML = '';
    delete window.umami;
    delete window.petspotUmamiBeforeSend;
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('운영 빌드·petspot.kr이면 스크립트를 한 번 넣는다: 주소의 ? 뒤·# 뒤 제외, 그 도메인만', () => {
    openAt('https://petspot.kr/search?keyword=카페');

    expect(initAnalytics(CONFIG)).toBe(true);
    expect(initAnalytics(CONFIG)).toBe(false);

    const scripts = document.head.querySelectorAll('script');
    expect(scripts).toHaveLength(1);
    const script = scripts[0];
    expect(script.getAttribute('src')).toBe('/stats/p.js');
    expect(script.dataset).toMatchObject({
      websiteId: 'site-1',
      domains: 'petspot.kr',
      excludeSearch: 'true',
      excludeHash: 'true',
      beforeSend: 'petspotUmamiBeforeSend',
    });
  });

  it.each([
    ['개발 빌드', { ...CONFIG, prod: false }, 'https://petspot.kr/'],
    ['웹사이트 ID 없음', { ...CONFIG, websiteId: undefined }, 'https://petspot.kr/'],
    ['다른 도메인(로컬 Docker)', CONFIG, 'http://localtest.me/'],
    ['앱 WebView 지도', CONFIG, 'https://petspot.kr/embed/map'],
  ])('%s면 넣지 않는다', (_label, config, url) => {
    openAt(url);

    expect(initAnalytics(config)).toBe(false);
    expect(document.head.querySelector('script')).toBeNull();
  });

  it('보내기 전에 /embed/ 화면은 버린다', () => {
    openAt('https://petspot.kr/');
    initAnalytics(CONFIG);
    const beforeSend = window.petspotUmamiBeforeSend!;

    expect(beforeSend('event', { url: '/embed/map' })).toBeNull();
    const payload = { url: '/place/12' };
    expect(beforeSend('event', payload)).toBe(payload);
  });

  it('이벤트는 Umami로 넘기고, 스크립트가 없거나 실패해도 오류를 내지 않는다', () => {
    expect(() => trackEvent('share', { placeId: '12' })).not.toThrow();

    const track = vi.fn();
    window.umami = { track };
    trackEvent('share', { placeId: '12' });
    expect(track).toHaveBeenCalledWith('share', { placeId: '12' });

    window.umami = { track: () => { throw new Error('blocked'); } };
    expect(() => trackEvent('directions')).not.toThrow();
  });
});
