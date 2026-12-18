#!/usr/bin/env node
/**
 * 검색 로봇처럼 받아 보기 (TSK-QA-009, ADR-022). 자바스크립트를 실행하지 않고 HTML만 받아
 * 제목·본문·구조화 데이터·noindex·사이트맵을 확인한다. nginx SSI가 있어야 해서 운영(또는 nginx를 띄운) 주소에 쓴다.
 *
 *   node scripts/seo-check.mjs                       # https://petspot.kr
 *   node scripts/seo-check.mjs http://127.0.0.1:18888
 *
 * 하나라도 틀리면 종료 코드 1.
 */
const BASE = (process.argv[2] ?? 'https://petspot.kr').replace(/\/+$/, '');
const UA = 'Mozilla/5.0 (compatible; Yeti/1.1; +https://naver.me/spd)';

let failures = 0;
const check = (ok, label, detail = '') => {
  console.log(`${ok ? '  ✓' : '  ✗'} ${label}${detail ? ` — ${detail}` : ''}`);
  if (!ok) failures += 1;
};

async function get(path) {
  const response = await fetch(BASE + path, { headers: { 'User-Agent': UA } });
  return { status: response.status, type: response.headers.get('content-type') ?? '', text: await response.text() };
}

const first = (html, re) => html.match(re)?.[1] ?? null;
const count = (html, re) => (html.match(re) ?? []).length;
const title = (html) => first(html, /<title>([^<]*)<\/title>/);
const robots = (html) => first(html, /<meta name="robots" content="([^"]*)"/);
const jsonLdTypes = (html) =>
  [...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)].flatMap((m) => {
    try {
      const data = JSON.parse(m[1]);
      return (data['@graph'] ?? [data]).map((x) => x['@type']);
    } catch {
      return ['(JSON 오류)'];
    }
  });
/** SSI로 들어간 로봇용 본문 (<main data-seo-body>…</main>) */
const seoBody = (html) => first(html, /<main data-seo-body[^>]*>([\s\S]*?)<\/main>/);

/** ssi: 장소 상세·지역처럼 nginx SSI를 쓰는 화면 — 다른 화면은 SSI 명령이 그냥 HTML 주석으로 남는다(무해) */
function commonHead(html, label, ssi = true) {
  check(count(html, /<title>/g) === 1, `${label}: 제목 하나`);
  check(count(html, /name="description"/g) === 1, `${label}: 설명 하나`);
  check(count(html, /property="og:image"/g) === 1, `${label}: 공유 그림 하나`);
  if (ssi) check(!html.includes('<!--#'), `${label}: SSI 명령이 남지 않음`);
}

console.log(`검색 로봇처럼 받아 보기: ${BASE}\n`);

// robots.txt · 사이트맵
console.log('robots.txt · 사이트맵');
const robotsTxt = await get('/robots.txt');
check(robotsTxt.text.includes(`Sitemap: ${BASE}/sitemap.xml`) || /Sitemap: https?:\/\/[^\s]+\/sitemap\.xml/.test(robotsTxt.text), 'robots.txt에 사이트맵 주소');
const index = await get('/sitemap.xml');
check(index.text.includes('<sitemapindex'), '/sitemap.xml은 사이트맵 색인');
const files = [...index.text.matchAll(/<loc>[^<]*\/(sitemap-[a-z0-9-]+\.xml)<\/loc>/g)].map((m) => m[1]);
check(files.includes('sitemap-pages.xml') && files.some((f) => f.startsWith('sitemap-places-')), '색인에 화면·장소 파일', files.join(', '));
const pages = await get('/sitemap-pages.xml');
const areaUrls = count(pages.text, /<loc>[^<]*\/area[^<]*<\/loc>/g);
check(pages.type.includes('xml') && areaUrls > 0, '화면 사이트맵에 지역 주소', `${areaUrls}개`);
let placeUrls = 0;
for (const f of files.filter((x) => x.startsWith('sitemap-places-'))) {
  placeUrls += count((await get(`/${f}`)).text, /<url>/g);
}
check(placeUrls > 0, '장소 사이트맵', `${placeUrls}곳`);

// 지역 모음: 사이트맵의 첫 시군구 모음(…/{시도}/{시군구}/{유형})
console.log('\n지역 모음');
const collectionPath =
  first(pages.text, /<loc>https?:\/\/[^/<]+(\/area\/seoul\/gangnam-gu\/cafe)<\/loc>/) ??
  first(pages.text, /<loc>https?:\/\/[^/<]+(\/area\/[a-z0-9-]+\/[a-z0-9-]+-(?:gu|si|gun)\/[a-z]+)<\/loc>/);
check(!!collectionPath, '사이트맵에 시군구 모음', collectionPath ?? '');
let placePath = null;
if (collectionPath) {
  const { status, text } = await get(collectionPath);
  const body = seoBody(text) ?? '';
  check(status === 200, `${collectionPath} 200`);
  commonHead(text, '모음');
  check(/애견동반|동물병원|애견미용/.test(title(text) ?? '') && /\d+곳/.test(title(text) ?? ''), '모음 제목', title(text));
  check(robots(text) === null, '색인 대상(noindex 없음)');
  check(text.includes(`<link rel="canonical" href="`) && text.includes(`${collectionPath}" />`), '대표 주소(canonical)');
  check(/<h1>[^<]+<\/h1>/.test(body), '본문 H1', first(body, /<h1>([^<]+)<\/h1>/));
  const placeLinks = count(body, /href="\/place\//g);
  check(placeLinks >= 3, '본문에 장소 링크', `${placeLinks}개`);
  const types = jsonLdTypes(text);
  check(types.includes('BreadcrumbList') && types.includes('ItemList'), '구조화 데이터 BreadcrumbList·ItemList', types.join(', '));
  placePath = first(body, /href="(\/place\/[0-9a-f-]{36})"/);
}

// 둘러보기
console.log('\n둘러보기');
const hub = await get('/area/seoul');
check(title(hub.text) === '서울 애견동반 장소 | PetSpot 펫스팟', '/area/seoul 제목', title(hub.text));
check(count(seoBody(hub.text) ?? '', /href="\/area\/seoul\//g) > 10, '/area/seoul 본문에 지역 링크');
check(jsonLdTypes(hub.text).includes('BreadcrumbList'), '/area/seoul 구조화 데이터');

// 없는 지역
const missing = await get('/area/seoul/nowhere-gu/cafe');
check(robots(missing.text) === 'noindex, follow', '없는 지역은 noindex, follow');
check(seoBody(missing.text) === null, '없는 지역은 본문 없음');

// 장소 상세
console.log('\n장소 상세');
check(!!placePath, '모음에서 장소 하나 고름', placePath ?? '');
if (placePath) {
  const { status, text } = await get(placePath);
  const body = seoBody(text) ?? '';
  check(status === 200, `${placePath} 200`);
  commonHead(text, '상세');
  check(/ - .+ \| PetSpot 펫스팟$/.test(title(text) ?? ''), '상세 제목 "이름 - 지역 유형 | PetSpot 펫스팟"', title(text));
  check(robots(text) === null, '색인 대상(noindex 없음)');
  check(/<h1>[^<]+<\/h1>/.test(body), '본문 H1', first(body, /<h1>([^<]+)<\/h1>/));
  check(body.includes('<dt>주소</dt>') && body.includes('<dt>마지막 확인</dt>'), '본문에 주소·마지막 확인');
  check(body.includes('href="/area/'), '본문에 지역 모음 링크');
  const types = jsonLdTypes(text);
  check(types.includes('BreadcrumbList') && types.length >= 3, '구조화 데이터 장소·BreadcrumbList', types.join(', '));
}

// 홈
console.log('\n홈');
const home = await get('/');
commonHead(home.text, '홈', false);
check((title(home.text) ?? '').includes('애견동반'), '홈 제목에 "애견동반"', title(home.text));
check(seoBody(home.text) === null, '홈은 로봇용 본문 없음(Vue 화면)');

console.log(failures ? `\n✗ ${failures}개 틀림` : '\n✓ 모두 통과');
process.exit(failures ? 1 : 0);
