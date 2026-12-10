import { test, expect, type Page } from '@playwright/test';
import { SEED_HOSPITAL, SEED_PLACE } from './seed';

/**
 * v1.2.0 주변 편의 회귀 테스트 (TSK-QA-005).
 * - 동물병원: 홈 바로가기 → 병원 검색(24시 표시) → 병원 상세(진료 정보·전화), "전체" 검색에서는 빠짐, 장소 상세의 근처 동물병원.
 * - 산책 카드: 외부 API(기상청·에어코리아)를 부르지 않도록 `/walk-forecast` 응답을 가짜로 준다. 실패(503)해도 홈은 그대로.
 */

/** 오늘부터 n일 뒤 한국 날짜 (YYYY-MM-DD) */
const koreaDate = (n: number) =>
  new Date(Date.now() + n * 86_400_000).toLocaleDateString('sv-SE', { timeZone: 'Asia/Seoul' });

const forecastDay = (n: number, overrides: Record<string, unknown> = {}) => ({
  date: koreaDate(n),
  score: 88,
  grade: 'GOOD',
  gradeLabel: '좋음',
  message: '산책하기 좋은 날이에요.',
  reasons: [],
  minTemperature: 5,
  maxTemperature: 12,
  maxPrecipitationProbability: 10,
  precipitation: null,
  air: { grade: 1, gradeLabel: '좋음' },
  bestTime: { startHour: 13, endHour: 15, grade: 'GOOD' },
  prep: ['물·물그릇'],
  hours: [],
  ...overrides,
});

const FAKE_FORECAST = {
  success: true,
  data: {
    days: [
      forecastDay(0),
      forecastDay(1, {
        score: 45, grade: 'BAD', gradeLabel: '나쁨', message: '산책은 짧게 해요.',
        reasons: ['비가 와요.'], maxPrecipitationProbability: 80, precipitation: '비', bestTime: null, prep: ['우비'],
      }),
      forecastDay(2),
    ],
    airRegion: '서울',
    forecastBaseTime: null,
    partial: false,
  },
};

/** 산책 예보 API를 가짜 응답으로 바꾼다. 백엔드가 기상청·에어코리아를 부르지 않는다 */
async function fakeWalkForecast(page: Page, status = 200) {
  await page.route('**/api/v1/walk-forecast**', (route) =>
    status === 200
      ? route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(FAKE_FORECAST) })
      : route.fulfill({
          status,
          contentType: 'application/json',
          body: JSON.stringify({ success: false, error: { code: 'WALK_001', message: '날씨 정보를 받지 못했습니다.' } }),
        })
  );
}

test.describe('동물병원 (TSK-FE-039, TSK-BE-041)', () => {
  test.beforeEach(async ({ page }) => {
    await fakeWalkForecast(page);
  });

  test('홈 바로가기로 병원을 찾아 24시 표시와 진료 정보·전화하기를 본다', async ({ page }) => {
    await page.goto('/');
    await page.getByRole('navigation', { name: '장소 유형 바로가기' }).getByRole('link', { name: '동물병원' }).click();
    await expect(page).toHaveURL(/\/search\?category=HOSPITAL/);

    // 병원만 나오고 24시 표시가 붙는다. 병원을 고르면 크기 필터가 없다
    const hospitalCard = page.getByText(SEED_HOSPITAL.name).first();
    await expect(hospitalCard).toBeVisible();
    await expect(page.getByTestId('open-24h-badge').first()).toBeVisible();
    await expect(page.getByText(SEED_PLACE.name)).toHaveCount(0);
    await expect(page.getByRole('option', { name: '반려동물 크기 전체' })).toHaveCount(0);

    // 상세: 동반 수칙 대신 진료 정보
    await hospitalCard.click();
    await expect(page).toHaveURL(new RegExp(`/place/${SEED_HOSPITAL.id}$`));
    const info = page.getByTestId('hospital-info');
    await expect(info).toContainText('진료 정보');
    await expect(info).toContainText('연중무휴');
    await expect(info.getByTestId('open-24h-badge')).toBeVisible();
    await expect(info.getByTestId('hospital-call')).toHaveAttribute('href', 'tel:0212345678');
    await expect(page.getByText('반려동물 동반 수칙')).toHaveCount(0);
  });

  test('"전체" 검색에는 병원이 빠지고, 장소 상세 아래 근처 동물병원으로 이어진다', async ({ page }) => {
    await page.goto('/search');
    await page.getByPlaceholder('장소명 또는 주소를 입력하세요').fill('E2E');
    await page.getByRole('button', { name: '검색', exact: true }).click();
    await expect(page.getByText(SEED_PLACE.name).first()).toBeVisible();
    await expect(page.getByText(SEED_HOSPITAL.name)).toHaveCount(0);

    await page.getByText(SEED_PLACE.name).first().click();
    await expect(page).toHaveURL(new RegExp(`/place/${SEED_PLACE.id}$`));
    const nearby = page.getByTestId('nearby-hospitals');
    await expect(nearby).toContainText(SEED_HOSPITAL.name);

    await nearby.getByText(SEED_HOSPITAL.name).click();
    await expect(page).toHaveURL(new RegExp(`/place/${SEED_HOSPITAL.id}$`));
    await expect(page.getByTestId('hospital-info')).toBeVisible();
  });
});

test.describe('홈 산책 예보 카드 (TSK-FE-040)', () => {
  test('가짜 예보로 오늘 등급을 보여 주고, 나쁜 날을 고르면 실내 바로가기가 나온다', async ({ page }) => {
    await fakeWalkForecast(page);
    await page.goto('/');

    const card = page.getByTestId('walk-index-card');
    await expect(card).toBeVisible();
    await expect(card.getByTestId('walk-index-area')).toHaveText('서울 기준');
    await expect(card.getByTestId('walk-index-indoor')).toHaveCount(0);

    const days = card.getByTestId('walk-index-day');
    await expect(days).toHaveCount(3);
    await days.nth(1).click();
    await expect(card.getByTestId('walk-index-indoor')).toBeVisible();
    await expect(card).toContainText('우비');

    // 예보 자세히 → /walk
    await card.getByTestId('walk-index-forecast-link').or(card.getByTestId('walk-index-forecast-link-mobile')).first().click();
    await expect(page).toHaveURL(/\/walk$/);
  });

  test('예보를 받지 못하면(503) 카드만 숨기고 홈은 그대로 쓸 수 있다', async ({ page }) => {
    await fakeWalkForecast(page, 503);
    await page.goto('/');

    await expect(page.getByRole('navigation', { name: '장소 유형 바로가기' })).toBeVisible();
    await expect(page.getByTestId('walk-index-loading')).toHaveCount(0);
    await expect(page.getByTestId('walk-index-card')).toHaveCount(0);
  });
});
