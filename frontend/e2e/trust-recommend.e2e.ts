import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import { E2E_BACKEND_URL, E2E_PASSWORD, RECOMMEND_ORIGIN, SEED_RECOMMEND_PLACES, SEED_STALE_PLACE } from './seed';

/**
 * v2.1.0 "믿을 수 있는 정보 + 맞춤 추천" 회귀 테스트 (TSK-QA-008).
 * - 정보 최신성: 오래된 정보 배지·안내 → "그대로예요"(로그인 → 돌아와서 확인) → 마지막 확인 오늘·방문자 확인
 * - 맞춤 추천: 로그인 전 서울시청 → "내 위치로 다시 고르기", 소형견 회원은 크기에 맞는 곳만 + 전체 보기 묶음
 * 백엔드의 산책 예보 호출은 playwright.config.ts에서 막아 날씨 없이 추천한다. 웹 산책 카드는 가짜 실패(카드 숨김).
 */

const [cafe, park, hotel] = SEED_RECOMMEND_PLACES;

async function registerUser(request: APIRequestContext, prefix: string): Promise<string> {
  const suffix = `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`;
  const email = `${prefix}-${suffix}@petspot.test`;
  const response = await request.post(`${E2E_BACKEND_URL}/api/v1/auth/register`, {
    data: { email, password: E2E_PASSWORD, nickname: `${prefix}${suffix}`.slice(0, 20) },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  return email;
}

async function apiToken(request: APIRequestContext, email: string): Promise<string> {
  const response = await request.post(`${E2E_BACKEND_URL}/api/v1/auth/login`, { data: { email, password: E2E_PASSWORD } });
  expect(response.ok(), await response.text()).toBeTruthy();
  return (await response.json()).data.accessToken;
}

async function fillLogin(page: Page, email: string) {
  await page.getByPlaceholder('example@petspot.com').fill(email);
  await page.locator('input[type="password"]').fill(E2E_PASSWORD);
  await page.getByRole('button', { name: '로그인' }).click();
}

test.beforeEach(async ({ page }) => {
  await page.route('**/api/v1/walk-forecast**', (route) =>
    route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ success: false, error: { code: 'WALK_001', message: '없음' } }) })
  );
});

test.describe('정보 최신성 (TSK-FE-047, TSK-BE-049)', () => {
  test('오래된 정보를 "그대로예요"로 확인하면 마지막 확인이 오늘·방문자 확인이 된다', async ({ page, request }) => {
    const email = await registerUser(request, 'fresh');

    // 검색 목록: 오래된 정보 배지
    await page.goto('/search');
    await page.getByPlaceholder('장소명 또는 주소를 입력하세요').fill(SEED_STALE_PLACE.name);
    await page.getByRole('button', { name: '검색', exact: true }).click();
    await expect(page.getByTestId('stale-badge').first()).toBeVisible();

    // 상세: 위쪽 안내와 "마지막 확인 N년 전 · 공식 정보"
    await page.goto(`/place/${SEED_STALE_PLACE.id}`);
    await expect(page.getByTestId('stale-notice')).toBeVisible();
    await expect(page.getByTestId('last-checked')).toContainText(/년 전 · 공식 정보/);

    // 로그인 전에 누르면 로그인 화면 → 로그인하면 이 장소로 돌아온다
    await page.getByTestId('confirm-same').click();
    await expect(page).toHaveURL(/\/login\?redirect=/);
    await fillLogin(page, email);
    await expect(page).toHaveURL(new RegExp(`/place/${SEED_STALE_PLACE.id}$`));

    await page.getByTestId('confirm-same').click();
    await expect(page.getByTestId('confirm-result')).toContainText('확인해 주셔서 고마워요');
    await expect(page.getByTestId('last-checked')).toHaveText('마지막 확인 오늘 · 방문자 확인');

    // 다시 열면 오래된 정보가 아니고, 같은 날 또 누르면 이미 확인했다는 안내
    await page.reload();
    await expect(page.getByTestId('stale-notice')).toHaveCount(0);
    await page.getByTestId('confirm-same').click();
    await expect(page.getByTestId('confirm-result')).toContainText('오늘 이미 확인해 주셨어요');
  });
});

test.describe('맞춤 추천 (TSK-FE-048, TSK-BE-050)', () => {
  test('로그인 전: 서울시청 기준 + 로그인 안내, "내 위치로 다시 고르기"로 그 근처를 크기 상관없이', async ({ page, context }) => {
    await page.goto('/');
    const section = page.getByTestId('recommend-section');
    await expect(section.getByRole('heading', { name: '오늘 가기 좋은 곳' })).toBeVisible();
    await expect(section.getByTestId('recommend-summary')).toContainText('서울시청');
    await expect(section.getByTestId('recommend-login')).toBeVisible();

    await context.grantPermissions(['geolocation']);
    await context.setGeolocation(RECOMMEND_ORIGIN);
    await section.getByTestId('recommend-locate').click();
    await expect(section.getByTestId('recommend-summary')).toContainText('내 위치');
    const list = section.getByTestId('recommend-list');
    for (const p of [cafe, park, hotel]) await expect(list.getByText(p.name)).toBeVisible();
    await expect(section.getByTestId('recommend-locate')).toHaveCount(0);
  });

  test('소형견 회원: 내 위치 근처에서 크기에 맞는 곳만, 전체 보기에서 묶음과 이유', async ({ page, context, request }) => {
    const email = await registerUser(request, 'rec');
    const token = await apiToken(request, email);
    const pet = await request.post(`${E2E_BACKEND_URL}/api/v1/pets`, {
      headers: { Authorization: `Bearer ${token}` },
      data: { name: '보리', breed: '말티즈', gender: 'FEMALE', weightKg: 4.5, neutered: true },
    });
    expect(pet.ok(), await pet.text()).toBeTruthy();

    // 위치를 이미 허락한 상태: 권한 창 없이 내 위치
    await context.grantPermissions(['geolocation']);
    await context.setGeolocation(RECOMMEND_ORIGIN);
    await page.goto('/login');
    await fillLogin(page, email);
    await expect(page).not.toHaveURL(/\/login/);

    const section = page.getByTestId('recommend-section');
    await expect(section.getByRole('heading', { name: '보리에게 맞는 곳' })).toBeVisible();
    // 후보가 10곳보다 적어 30km로 넓힌다. 날씨는 없음
    await expect(section.getByTestId('recommend-summary')).toHaveText('소형견 · 4.5kg · 내 위치 30km 안');
    await expect(section.getByTestId('recommend-expanded')).toBeVisible();
    const list = section.getByTestId('recommend-list');
    await expect(list.getByText(cafe.name)).toBeVisible();
    await expect(list.getByText(park.name)).toBeVisible();
    await expect(list.getByText(hotel.name)).toHaveCount(0);
    await expect(section.getByTestId('recommend-login')).toHaveCount(0);

    await section.getByTestId('recommend-all').click();
    await expect(page).toHaveURL(/\/recommendations\?lat=35\.1796&lng=129\.0756$/);
    await expect(page.getByTestId('recommend-heading')).toHaveText('보리에게 맞는 곳 2곳');
    const nearGroup = page.getByTestId('group-NEAR');
    await expect(nearGroup.getByText(cafe.name)).toBeVisible();
    await expect(nearGroup.getByTestId('reason-chips')).toContainText('소형견 OK');
    const sizeGroup = page.getByTestId('group-SIZE_CHECK');
    await expect(sizeGroup.getByText(park.name)).toBeVisible();
    await expect(sizeGroup.getByTestId('reason-chips')).toContainText('크기 조건 확인 필요');

    await nearGroup.getByText(cafe.name).click();
    await expect(page).toHaveURL(new RegExp(`/place/${cafe.id}$`));
  });
});
