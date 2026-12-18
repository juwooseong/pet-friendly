import { test, expect } from '@playwright/test';
import { SEED_AREA_PLACE, SEED_PLACE, SEED_REPORT_PLACE } from './seed';

/**
 * v2.2.0 "검색에 잘 보이기" 회귀 테스트 (TSK-QA-009): 지역 둘러보기 → 모음 → 장소 상세 → 지역 경로로 다시 모음.
 * 로봇이 받는 HTML(SSI)은 nginx가 있어야 해서 여기서는 보지 않는다 — scripts/seo-check.mjs로 운영 주소에서 확인한다.
 * 서울 중구 카페 3곳: SEED_PLACE·SEED_REPORT_PLACE·SEED_AREA_PLACE.
 */

test('지역 둘러보기 → 모음 → 상세 → 지역 경로', async ({ page }) => {
  await page.goto('/');
  // 바닥글 링크로 들어간다
  await page.getByRole('link', { name: '지역별 애견동반 장소' }).click();
  await expect(page).toHaveURL(/\/area$/);
  await expect(page.getByTestId('area-hub-heading')).toHaveText('지역별 애견동반 장소');

  await page.getByTestId('area-hub-sidos').getByRole('link', { name: /서울/ }).click();
  await expect(page).toHaveURL(/\/area\/seoul$/);
  await expect(page.getByTestId('area-hub-heading')).toHaveText('서울 애견동반 장소');
  await expect(page).toHaveTitle('서울 애견동반 장소 | PetSpot 펫스팟');

  await page.getByTestId('area-hub-sigungus').getByRole('link', { name: /^중구/ }).click();
  await expect(page).toHaveURL(/\/area\/seoul\/jung-gu$/);
  await page.getByTestId('area-hub-types').getByRole('link', { name: /카페/ }).click();

  // 모음: 제목·탭 제목·조건 요약·목록, 3곳이라 색인 대상(noindex 없음)
  await expect(page).toHaveURL(/\/area\/seoul\/jung-gu\/cafe$/);
  await expect(page.getByTestId('area-heading')).toHaveText('서울 중구 애견동반 카페 3곳');
  await expect(page).toHaveTitle('서울 중구 애견동반 카페 3곳 | PetSpot 펫스팟');
  await expect(page.getByTestId('area-summary')).toContainText('대형견 가능 1곳');
  await expect(page.getByTestId('area-summary')).toContainText('실내 가능 1곳');
  const list = page.getByTestId('area-places');
  for (const name of [SEED_PLACE.name, SEED_REPORT_PLACE.name, SEED_AREA_PLACE.name]) {
    await expect(list).toContainText(name);
  }
  await expect(page.getByTestId('area-faq')).toContainText('대형견과 갈 수 있는 카페가 있나요?');
  await expect(page.locator('meta[name="robots"]')).toHaveCount(0);

  // 상세: 지역 경로와 지역 규칙 탭 제목
  await list.getByRole('link', { name: new RegExp(SEED_AREA_PLACE.name) }).click();
  await expect(page).toHaveURL(new RegExp(`/place/${SEED_AREA_PLACE.id}$`));
  const crumbs = page.getByTestId('area-crumbs');
  await expect(crumbs).toContainText('서울');
  await expect(crumbs).toContainText('중구');
  await expect(page).toHaveTitle(`${SEED_AREA_PLACE.name} - 서울 중구 애견동반 카페 | PetSpot 펫스팟`);

  // 지역 경로의 "카페" → 다시 모음
  await crumbs.getByRole('link', { name: '카페' }).click();
  await expect(page).toHaveURL(/\/area\/seoul\/jung-gu\/cafe$/);
  await expect(page.getByTestId('area-heading')).toHaveText('서울 중구 애견동반 카페 3곳');
});

test('장소가 적은 모음은 noindex, 없는 모음은 안내', async ({ page }) => {
  // 광주 서구 카페는 오래된 정보 시드 1곳뿐 (전남광주로 모임)
  await page.goto('/area/jeonnam-gwangju/seo-gu/cafe');
  await expect(page.getByTestId('area-heading')).toHaveText('광주 서구 애견동반 카페 1곳');
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', 'noindex, follow');

  await page.goto('/area/seoul/nowhere-gu/cafe');
  await expect(page.getByTestId('area-not-found')).toBeVisible();
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', 'noindex, follow');
});
