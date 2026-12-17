// 앱 아이콘·스플래시·로고 그림 만들기 (TSK-DES-003, 웹 frontend/scripts/make-brand-icons.mjs와 같은 방법).
// Chromium으로 HTML을 그려 PNG로 저장한다. 캐릭터 그림·로고를 바꾸면 다시 실행:
//   mobile 폴더에서 `node scripts/make-app-assets.mjs` (Chromium은 frontend의 Playwright를 쓴다)
import fs from 'node:fs';
import { createRequire } from 'node:module';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const MOBILE = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const { chromium } = createRequire(path.join(MOBILE, '../frontend/package.json'))('playwright');
const OUT = MOBILE + '/assets/images';
const dataUrl = (p) => 'data:image/webp;base64,' + fs.readFileSync(p).toString('base64');
const kongi = dataUrl(MOBILE + '/assets/characters/kongi-face.webp');
const nabi = dataUrl(MOBILE + '/assets/characters/nabi-face.webp');

// 로고의 지도 핀 + 발자국 (웹 BrandLogo.vue와 같은 모양)
const PIN = (fill = '#2fb585', paw = '#fff') => `<svg viewBox="0 0 32 40" xmlns="http://www.w3.org/2000/svg" style="width:100%;height:100%">
  <path d="M16 39 C12 34 2 24 2 15 A14 14 0 1 1 30 15 C30 24 20 34 16 39 Z" fill="${fill}"/>
  <g fill="${paw}"><ellipse cx="16" cy="19.5" rx="5" ry="4.2"/><circle cx="9.8" cy="14" r="2.3"/><circle cx="13.6" cy="10.3" r="2.3"/><circle cx="18.4" cy="10.3" r="2.3"/><circle cx="22.2" cy="14" r="2.3"/></g>
</svg>`;

// 한 가지 색 핀: 발자국 자리를 비운다 (테마 아이콘은 그림의 모양만 쓴다)
const PIN_MASKED = `<svg viewBox="0 0 32 40" xmlns="http://www.w3.org/2000/svg" style="width:100%;height:100%">
  <mask id="paw"><rect width="32" height="40" fill="#fff"/><g fill="#000"><ellipse cx="16" cy="19.5" rx="5" ry="4.2"/><circle cx="9.8" cy="14" r="2.3"/><circle cx="13.6" cy="10.3" r="2.3"/><circle cx="18.4" cy="10.3" r="2.3"/><circle cx="22.2" cy="14" r="2.3"/></g></mask>
  <path d="M16 39 C12 34 2 24 2 15 A14 14 0 1 1 30 15 C30 24 20 34 16 39 Z" fill="#000" mask="url(#paw)"/>
</svg>`;

const base = `<style>*{margin:0;box-sizing:border-box}html,body{background:transparent}</style>`;
const BG = 'linear-gradient(160deg,#fff4e2,#fffbf5 55%,#d3f5e6)';
const center = (size, inner, background = 'transparent') =>
  `${base}<div style="width:${size}px;height:${size}px;display:flex;align-items:center;justify-content:center;background:${background}">${inner}</div>`;
const face = (size, ratio) => `<img src="${kongi}" style="width:${Math.round(size * ratio)}px;height:auto">`;

const jobs = [
  // 앱 아이콘 (iOS·스토어): 크림→민트 바탕 + 콩이 얼굴 (웹 홈 화면 아이콘과 같음)
  ['icon.png', center(1024, face(1024, 0.72), BG), 1024, 1024, false],
  // 안드로이드 적응형 아이콘: 바탕과 앞 그림을 따로. 기기가 모양대로 자르므로 얼굴은 가운데 안전 영역(약 61%) 안에
  ['android-icon-background.png', center(1024, '', BG), 1024, 1024, false],
  ['android-icon-foreground.png', center(1024, face(1024, 0.5)), 1024, 1024, true],
  // 테마 아이콘(한 가지 색): 얼굴은 한 색으로 뭉개지므로 로고 핀 모양을 쓴다
  ['android-icon-monochrome.png', center(1024, `<div style="width:420px;height:525px">${PIN_MASKED}</div>`), 1024, 1024, true],
  // 스플래시: 콩이·나비 얼굴. 안드로이드 12+는 가운데 원 안만 보이므로 원 안에 들어오게 작게
  [
    'splash-icon.png',
    center(
      1024,
      `<div style="display:flex;align-items:center;gap:28px"><img src="${kongi}" style="width:300px"><img src="${nabi}" style="width:300px"></div>`
    ),
    1024,
    1024,
    true,
  ],
  // 웹(expo web) 파비콘: 핀
  ['favicon.png', center(48, `<div style="width:36px;height:45px">${PIN()}</div>`), 48, 48, true],
  // 홈 머리글 로고 핀 (3배 크기로 그려 작게 쓴다)
  ['logo-pin.png', `${base}<div style="width:96px;height:120px">${PIN()}</div>`, 96, 120, true],
];

const browser = await chromium.launch();
for (const [name, html, w, h, transparent] of jobs) {
  const page = await browser.newPage({ viewport: { width: w, height: h } });
  await page.setContent(html, { waitUntil: 'load' });
  await page.evaluate(() => Promise.all([...document.images].map((i) => i.decode())));
  await page.screenshot({ path: `${OUT}/${name}`, omitBackground: transparent, clip: { x: 0, y: 0, width: w, height: h } });
  console.log(name, fs.statSync(`${OUT}/${name}`).size);
  await page.close();
}
await browser.close();
