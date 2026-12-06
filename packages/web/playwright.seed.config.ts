import { defineConfig } from '@playwright/test'
import { fileURLToPath, URL } from 'node:url'

const logDir =
  process.env.E2E_SEED_DIR ||
  fileURLToPath(new URL('../../../tasks/T-002-qos-evaluation-pc-web/logs/seed-eval', import.meta.url))

export default defineConfig({
  testDir: './e2e',
  testMatch: /seed-eval\.spec\.ts/,
  timeout: 180_000,
  expect: { timeout: 15_000 },
  retries: 0,
  workers: 1,
  reporter: [['list']],
  outputDir: `${logDir}/artifacts`,
  use: {
    baseURL: 'http://localhost:5173/qos/evaluation/',
    trace: 'off',
    screenshot: 'only-on-failure',
    video: 'off',
  },
  webServer: {
    command: 'pnpm dev',
    port: 5173,
    reuseExistingServer: true,
    timeout: 60_000,
  },
})
