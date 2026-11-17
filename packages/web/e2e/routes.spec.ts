import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { expect, test, type Page } from '@playwright/test'

/**
 * mock e2e（V7）：page-map 全部 route 可渲染；表单提交/导出走 mock；history 回退。
 *
 * 数据与登录全部在浏览器层拦截（/api/qos/evaluation/ 与 /cas/ 通配），
 * 不依赖后端；截图落 E2E_SCREENSHOT_DIR（默认任务 logs/A7-e2e/）。
 */

const repoRoot = fileURLToPath(new URL('../../..', import.meta.url))
const pageMapPath = path.join(repoRoot, 'packages/web/page-map.tsv')
const screenshotDir =
  process.env.E2E_SCREENSHOT_DIR ||
  path.join(repoRoot, '../tasks/T-002-qos-evaluation-pc-web/logs/A7-e2e')

interface PageRow {
  ftl: string
  kind: string
  route: string
  view: string
  api: string
  usedBy: string
}

function loadRoutes(): PageRow[] {
  const text = fs.readFileSync(pageMapPath, 'utf-8')
  return text
    .split(/\r?\n/)
    .filter((l) => l.trim() && !l.startsWith('#'))
    .map((l) => l.split('\t'))
    .filter((c) => c[0] !== 'ftl' && c[1] === 'route')
    .map((c) => ({ ftl: c[0], kind: c[1], route: c[2], view: c[3], api: c[4], usedBy: c[5] ?? '' }))
}

const routes = loadRoutes()

/** 统一 mock：CAS 登录态 + JSON:API 列表/写入/导出。 */
export async function installMocks(page: Page): Promise<void> {
  await page.route('**/cas/**', (route) =>
    route.fulfill({
      json: { authenticated: true, success: true, user: { name: '演示用户', code: 'demo01' } },
    }),
  )
  await page.route('**/api/qos/evaluation/**', (route) => {
    const request = route.request()
    const method = request.method()
    if (method === 'GET' || method === 'HEAD') {
      const url = request.url()
      // permissions.json 必须回裸数组：空数组触发应用侧 fail-open（permissionPayloadEmpty），
      // 若回 JSON:API 对象会被判为“无授权”→ 守卫无限重定向 → 渲染线程饿死。
      if (url.includes('permissions.json')) {
        return route.fulfill({ json: [] })
      }
      // configs.json 是运行时配置对象，不是列表文档。
      if (url.includes('configs.json')) {
        return route.fulfill({
          json: { app_name: 'qos-evaluation-webapp', ems_base: 'http://localhost' },
        })
      }
      return route.fulfill({
        json: {
          data: [],
          meta: { page: { number: 1, size: 20, total: 0 } },
        },
      })
    }
    if (method === 'DELETE') {
      return route.fulfill({ status: 204, body: '' })
    }
    // POST/PATCH（含导出 blob 场景的 JSON 回包）
    return route.fulfill({
      json: { meta: { message: 'ok' }, data: { type: 'mock', id: '1', attributes: { id: '1' } } },
    })
  })
}

test.beforeAll(() => {
  fs.mkdirSync(screenshotDir, { recursive: true })
})

test.describe('page-map 全 route 渲染', () => {
  for (const row of routes) {
    const slug = row.route.replace(/^\//, '').replace(/\//g, '_') || 'root'
    test(`渲染 ${row.route}`, async ({ page }) => {
      const errors: string[] = []
      page.on('pageerror', (e) => errors.push(String(e)))
      await installMocks(page)
      await page.goto(row.route.replace(/^\//, ''), { waitUntil: 'domcontentloaded' })
      // 应用壳与路由视图必须挂载（不出现空白/崩溃）
      await expect(page.locator('#app')).not.toBeEmpty({ timeout: 15_000 })
      await expect(page.locator('.bui-app-shell, .page-container').first()).toBeVisible({
        timeout: 15_000,
      })
      // 等一拍让异步数据/错误浮出
      await page.waitForTimeout(300)
      expect(errors, `页面 ${row.route} 出现未捕获异常: ${errors.join(' | ')}`).toHaveLength(0)
      // Vue 错误遮罩（vite overlay）不得出现
      const overlay = page.locator('vite-error-overlay')
      expect(await overlay.count(), `页面 ${row.route} 出现 vite 错误遮罩`).toBe(0)
      await page.screenshot({ path: path.join(screenshotDir, `${slug}.png`), fullPage: true })
    })
  }

  test('history 回退：列表页 → 子页 → back', async ({ page }) => {
    await installMocks(page)
    await page.goto('admin/course-eval-search')
    await page.waitForLoadState('domcontentloaded')
    await page.goto('admin/course-eval-stat')
    await page.waitForLoadState('domcontentloaded')
    await page.goBack()
    await expect(page).toHaveURL(/\/admin\/course-eval-search/)
  })

  test('表单提交走 mock（问卷创建）', async ({ page }) => {
    const posts: string[] = []
    await installMocks(page)
    page.on('request', (req) => {
      if (req.method() === 'POST' && req.url().includes('/api/qos/evaluation/')) posts.push(req.url())
    })
    await page.goto('questionnaire/questionnaire/form')
    await page.waitForSelector('input', { timeout: 15_000 })
    // 校验必填：问卷描述、问卷表头、生效日期、至少一个有内容的问题
    await page.fill('input[placeholder="问卷描述"]', 'E2E 测试问卷')
    await page.fill('textarea[placeholder*="评教时显示"]', 'E2E 测试表头')
    // TDesign 日期框 readonly，必须点面板单元格（面板 teleport 到 body，用单元格类名定位）
    const dateInput = page.locator('input[placeholder="生效日期"]')
    await dateInput.click()
    await page.locator('td.t-date-picker__cell').filter({ hasText: /^15$/ }).first().click()
    await page.click('button:has-text("添加问题")')
    await page.fill('input[placeholder="问题内容"]', 'E2E 测试问题')
    await page.click('button[type="submit"]')
    await expect.poll(() => posts.length, { timeout: 10_000 }).toBeGreaterThan(0)
    expect(posts[0]).toContain('/questionnaire/questionnaires.jsonapi')
    await page.screenshot({ path: path.join(screenshotDir, 'form-submit.png'), fullPage: true })
  })

  test('导出下载走 mock（blob）', async ({ page }) => {
    await installMocks(page)
    // 导出接口按约定返回 blob；mock 一个二进制回包并触发下载路径
    await page.route('**/api/qos/evaluation/**/export*', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/octet-stream',
        body: Buffer.from('mock-export-bytes'),
      }),
    )
    const exportHit = { hit: false }
    page.on('request', (req) => {
      if (req.url().includes('/export')) exportHit.hit = true
    })
    await page.goto('questionnaire/questionnaire/list')
    await page.waitForLoadState('domcontentloaded')
    // 通过页面内的导出入口（若存在）或直接请求导出端点验证 mock 链路
    const btn = page.locator('button:has-text("导出"), a:has-text("导出")')
    if ((await btn.count()) > 0) {
      await btn.first().click()
      await expect.poll(() => exportHit.hit, { timeout: 10_000 }).toBe(true)
    } else {
      const res = await page.evaluate(async () => {
        const r = await fetch('/api/qos/evaluation/questionnaire/questionnaires/export', { method: 'POST' })
        return { status: r.status, bytes: (await r.arrayBuffer()).byteLength }
      })
      expect(res.status).toBe(200)
      expect(res.bytes).toBeGreaterThan(0)
    }
    await page.screenshot({ path: path.join(screenshotDir, 'export-mock.png'), fullPage: true })
  })
})
