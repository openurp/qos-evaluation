import { defineConfig } from '@playwright/test'
import { fileURLToPath, URL } from 'node:url'

const screenshotDir =
  process.env.E2E_SCREENSHOT_DIR ||
  fileURLToPath(new URL('../../../tasks/T-002-qos-evaluation-pc-web/logs/A7-e2e', import.meta.url))

export default defineConfig({
  testDir: './e2e',
  testMatch: /routes\.spec\.ts/,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: true,
  workers: process.env.CI ? 2 : 4,
  retries: 0,
  reporter: [['list']],
  outputDir: `${screenshotDir}/artifacts`,
  use: {
    baseURL: process.env.E2E_BASE_URL || 'http://localhost:5173/qos/evaluation/',
    trace: 'off',
    video: 'off',
    screenshot: 'off',
  },
  webServer: {
    command: 'pnpm dev',
    port: Number(process.env.E2E_PORT || 5173),
    reuseExistingServer: true,
    timeout: 60_000,
  },
})
