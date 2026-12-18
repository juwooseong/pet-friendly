import { defineConfig, devices } from '@playwright/test';

/**
 * E2E 테스트 설정 (TSK-QA-002). 실행: `npm run e2e`
 *
 * - 백엔드: E2E 전용 DB(petspot_e2e)에 붙은 Spring Boot를 8090 포트로 띄운다(개발 DB·백엔드 테스트 DB와 분리).
 *   Docker의 petspot-db 컨테이너가 실행 중이어야 한다. DB가 없으면 `e2e/prepare-db.mjs`가 만든다.
 * - 프런트: Vite 개발 서버를 3100 포트로 띄우고 `/api`를 위 백엔드로 프록시한다.
 * - 시드: 두 서버가 뜬 뒤(Flyway 완료 후) `e2e/global-setup.ts`가 데이터를 비우고 테스트 장소를 넣는다.
 *
 * Vitest와 섞이지 않도록 E2E 파일은 `*.e2e.ts`로 만든다.
 */
// 8090이 이미 쓰이는 곳(예: OCI 서버의 상시 개발 백엔드)에서는 E2E_BACKEND_PORT로 바꾼다. e2e/seed.ts도 같은 값을 읽는다
const BACKEND_PORT = Number(process.env.E2E_BACKEND_PORT ?? 8090);
const FRONTEND_PORT = 3100;
const DB_PORT = process.env.DB_PORT ?? '5433';
const isWindows = process.platform === 'win32';

const backendArgs = [
  `--server.port=${BACKEND_PORT}`,
  `--spring.datasource.url=jdbc:postgresql://localhost:${DB_PORT}/petspot_e2e`,
  '--spring.devtools.restart.enabled=false',
  '--spring.jpa.show-sql=false',
  // 메일 계정을 비워 실제 메일이 나가지 않게 한다
  '--spring.mail.username=',
  '--spring.mail.password=',
  // 맞춤 추천이 부르는 산책 예보(기상청)를 바로 실패시켜 날씨 없이 같은 결과가 나오게 한다 (외부 API를 부르지 않음, TSK-QA-008).
  // Redis도 붙지 않게 해 개발 백엔드가 담아 둔 예보 캐시를 읽지 않는다
  '--public-data.kma.base-url=http://127.0.0.1:9',
  '--spring.data.redis.port=9',
].join(' ');

export default defineConfig({
  testDir: './e2e',
  testMatch: '**/*.e2e.ts',
  globalSetup: './e2e/global-setup.ts',
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
  outputDir: 'test-results',
  use: {
    baseURL: `http://127.0.0.1:${FRONTEND_PORT}`,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      command: `node ../frontend/e2e/prepare-db.mjs && ${isWindows ? '.\\gradlew.bat' : './gradlew'} bootRun --args="${backendArgs}"`,
      cwd: '../backend',
      url: `http://127.0.0.1:${BACKEND_PORT}/api/v1/places/search?size=1`,
      timeout: 240_000,
      reuseExistingServer: !process.env.CI,
    },
    {
      command: `npx vite --port ${FRONTEND_PORT} --strictPort`,
      url: `http://127.0.0.1:${FRONTEND_PORT}`,
      timeout: 60_000,
      reuseExistingServer: !process.env.CI,
      // 개발용 .env.development는 API를 http://localhost:8080으로 직접 부르므로, E2E는 상대 경로로 바꿔 프록시를 거치게 한다
      // (Vite는 이미 있는 환경변수를 .env 파일보다 우선한다)
      env: { VITE_API_BASE_URL: '/api/v1', VITE_API_PROXY_TARGET: `http://127.0.0.1:${BACKEND_PORT}` },
    },
  ],
});
