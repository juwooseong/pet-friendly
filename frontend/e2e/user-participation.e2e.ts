import { test, expect, type APIRequestContext, type Page } from '@playwright/test';
import { E2E_DB, psql } from './db.mjs';
import { E2E_BACKEND_URL, E2E_PASSWORD, SEED_REPORT_PLACE } from './seed';

/**
 * 사용자 참여 흐름 (TSK-QA-006, ADR-018).
 * - 리뷰에 "같이 다녀왔어요" → 상세 "방문자 기록"
 * - 정보 제보 → 관리자 승인 → 상세 반영, 내 제보 "반영됨"
 * - 정보 제보 → 관리자 거절 → 내 제보 "반영 안 됨"과 이유
 */

const place = SEED_REPORT_PLACE;

/** API로 회원가입한다 (실행마다 고유 계정). 관리자는 운영과 같이 SQL로 역할을 바꾼다(RUNBOOK 5-1). */
async function registerUser(request: APIRequestContext, prefix: string, admin = false): Promise<string> {
  const suffix = `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`;
  const email = `${prefix}-${suffix}@petspot.test`;
  const response = await request.post(`${E2E_BACKEND_URL}/api/v1/auth/register`, {
    data: { email, password: E2E_PASSWORD, nickname: `${prefix}${suffix}`.slice(0, 20) },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  if (admin) {
    psql(E2E_DB, `UPDATE users SET role = 'ADMIN' WHERE email = '${email}';`);
  }
  return email;
}

async function login(page: Page, email: string) {
  await page.goto('/login');
  await page.getByPlaceholder('example@petspot.com').fill(email);
  await page.locator('input[type="password"]').fill(E2E_PASSWORD);
  await page.getByRole('button', { name: '로그인' }).click();
  await expect(page).not.toHaveURL(/\/login/);
}

/** 화면 로그인과 따로 API 토큰을 받아 반려동물 등록 같은 준비 작업에 쓴다 */
async function apiToken(request: APIRequestContext, email: string): Promise<string> {
  const response = await request.post(`${E2E_BACKEND_URL}/api/v1/auth/login`, {
    data: { email, password: E2E_PASSWORD },
  });
  expect(response.ok(), await response.text()).toBeTruthy();
  return (await response.json()).data.accessToken;
}

async function logout(page: Page) {
  await page.evaluate(() => localStorage.clear());
}

/** 장소 화면에서 "제보하기"로 들어가 동반 조건 제보 폼을 연다 */
async function openReportForm(page: Page) {
  await page.goto(`/place/${place.id}`);
  await page.getByTestId('report-link').getByRole('link', { name: '제보하기' }).click();
  await expect(page).toHaveURL(new RegExp(`/place/${place.id}/report$`));
  await expect(page.getByRole('heading', { name: place.name })).toBeVisible();
}

test('같이 다녀왔어요를 켠 리뷰가 상세 방문자 기록에 모인다', async ({ page, request }) => {
  const email = await registerUser(request, 'visit');
  const token = await apiToken(request, email);
  // 25kg → 서버가 대형견으로 분류한다. 장소의 공식 동반 조건(소형견만)과 다른 기록이 쌓이는 상황
  const pet = await request.post(`${E2E_BACKEND_URL}/api/v1/pets`, {
    headers: { Authorization: `Bearer ${token}` },
    data: { name: '보리', breed: '골든 리트리버', gender: 'MALE', weightKg: 25 },
  });
  expect(pet.ok(), await pet.text()).toBeTruthy();

  await login(page, email);
  await page.goto(`/place/${place.id}`);
  await expect(page.getByText('아직 작성된 리뷰가 없습니다.')).toBeVisible();
  await expect(page.getByTestId('visit-summary')).toHaveCount(0);

  // 리뷰 + 같이 다녀왔어요 (반려동물이 하나라 바로 골라져 있다) + 실내 함께 들어감
  const content = `E2E 방문 리뷰 ${Date.now().toString(36)}`;
  await page.getByRole('button', { name: '★', exact: true }).nth(4).click();
  await page.getByPlaceholder('이 장소에 대한 리뷰를 남겨주세요.').fill(content);
  await page.getByTestId('review-visit-toggle').check();
  await expect(page.getByTestId('review-visit-field')).toContainText(/보리 · 대형견 25(\.0+)?kg/);
  await page.getByRole('radiogroup', { name: '실내 출입' }).getByRole('radio', { name: '함께 들어갔어요' }).click();
  await page.getByRole('button', { name: '리뷰 등록' }).click();
  await expect(page.getByText(content)).toBeVisible();

  // 리뷰 칩 + 새로고침 후 방문자 기록 (공식 동반 조건은 그대로 소형견만)
  await page.reload();
  const chips = page.getByTestId('review-visit-chips');
  await expect(chips).toContainText('대형견과 다녀왔어요');
  await expect(chips).toContainText('실내 함께');
  const summary = page.getByTestId('visit-summary');
  await expect(summary).toContainText('방문자 기록 1건');
  await expect(summary).toContainText('대형 1이 다녀갔어요');
  await expect(summary).toContainText(/실내 함께 1 · 가장 무거운 친구 25(\.0+)?kg/);
  await expect(page.getByText('대형견', { exact: true })).toHaveCount(0);
});

test('동반 조건 제보를 관리자가 승인하면 상세에 반영되고 내 제보가 "반영됨"이 된다', async ({ page, request }) => {
  const member = await registerUser(request, 'report');
  const admin = await registerUser(request, 'admin', true);
  const description = `E2E 승인 제보 ${Date.now().toString(36)} - 대형견도 실내에 들어갈 수 있어요`;

  // 회원: 지금 값(소형견)이 미리 채워진 폼에서 중형견·대형견, 실내 가능을 더해 제보
  await login(page, member);
  await openReportForm(page);
  const form = page.getByTestId('report-policy-form');
  await form.getByText('중형견').click();
  await form.getByText('대형견').click();
  await form.getByRole('radiogroup', { name: '실내 동반' }).getByRole('radio', { name: '가능' }).click();
  await page.getByTestId('report-description').fill(description);
  await page.getByRole('button', { name: '제보 보내기' }).click();
  await expect(page.getByTestId('report-sent')).toBeVisible();

  await page.getByRole('button', { name: '내 제보 보기' }).click();
  await expect(page).toHaveURL(/\/mypage\/reports$/);
  const myReport = page.getByTestId('my-report').filter({ hasText: description });
  await expect(myReport.getByTestId('my-report-status')).toHaveText('확인 중');

  // 관리자: 대기 탭에서 비교표를 보고 그대로 승인
  await logout(page);
  await login(page, admin);
  await page.getByTestId('admin-nav').first().click();
  await expect(page).toHaveURL(/\/admin\/reports$/);
  const card = page.getByTestId('admin-report').filter({ hasText: description });
  await expect(card.getByTestId('admin-report-compare')).toContainText('소형·중형·대형');
  await card.getByRole('button', { name: '그대로 승인' }).click();
  await expect(page.getByTestId('admin-report').filter({ hasText: description })).toHaveCount(0);

  // 상세: 공식 동반 조건이 바뀐다
  await page.goto(`/place/${place.id}`);
  await expect(page.getByText('중형견', { exact: true })).toBeVisible();
  await expect(page.getByText('대형견', { exact: true })).toBeVisible();
  await expect(page.getByTestId('pet-requirements')).toContainText('실내 동반 가능');

  // 회원: 내 제보가 "반영됨"
  await logout(page);
  await login(page, member);
  await page.goto('/mypage/reports');
  await expect(
    page.getByTestId('my-report').filter({ hasText: description }).getByTestId('my-report-status')
  ).toHaveText('반영됨');
});

test('관리자가 거절하면 내 제보에 "반영 안 됨"과 이유가 보이고 장소는 그대로다', async ({ page, request }) => {
  const member = await registerUser(request, 'reject');
  const admin = await registerUser(request, 'admin', true);
  const description = `E2E 거절 제보 ${Date.now().toString(36)}`;
  const reason = '공식 안내와 달라 확인이 필요해요.';

  await login(page, member);
  await openReportForm(page);
  await page.getByRole('radio', { name: '전화·운영시간' }).click();
  await page.getByTestId('report-phone').fill('02-9999-0000');
  await page.getByTestId('report-description').fill(description);
  await page.getByRole('button', { name: '제보 보내기' }).click();
  await expect(page.getByTestId('report-sent')).toBeVisible();

  await logout(page);
  await login(page, admin);
  await page.goto('/admin/reports');
  const card = page.getByTestId('admin-report').filter({ hasText: description });
  await card.getByRole('button', { name: '거절', exact: true }).click();
  await card.getByTestId('admin-report-reject').locator('textarea').fill(reason);
  await card.getByRole('button', { name: '거절하기' }).click();
  await expect(page.getByTestId('admin-report').filter({ hasText: description })).toHaveCount(0);

  // "반영 안 함" 탭에 거절 이유와 함께 남는다
  await page.getByRole('tab', { name: '반영 안 함' }).click();
  await expect(page.getByTestId('admin-report').filter({ hasText: description })).toContainText(reason);

  // 장소 전화번호는 바뀌지 않는다
  await page.goto(`/place/${place.id}`);
  await expect(page.getByText('02-9999-0000')).toHaveCount(0);

  await logout(page);
  await login(page, member);
  await page.goto('/mypage/reports');
  const myReport = page.getByTestId('my-report').filter({ hasText: description });
  await expect(myReport.getByTestId('my-report-status')).toHaveText('반영 안 됨');
  await expect(myReport.getByTestId('my-report-reason')).toContainText(reason);
});
