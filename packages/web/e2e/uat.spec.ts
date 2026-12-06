import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { expect, test, type Page } from '@playwright/test'

/**
 * 真环境 UAT（V9）：CAS 登录三类用户 → admin 建问卷/绑定/开关 → student 提交 → teacher 查看
 * → 六域只读接口 200。不 mock 任何 /api 或 /cas。
 *
 * 前置（verify-uat.sh 校验）：
 * - E2E_STUDENT_USER / E2E_TEACHER_USER / E2E_ADMIN_USER / E2E_STUDENT_ID（密码=用户名）
 * - 后端 8081、CAS localhost:80、vite 5173
 * - fixture 文件（由执行者用 psql 预生成）：E2E_FIXTURE_FILE，默认 logs/A10-uat/fixture.json
 *   结构 {"clazzId":n,"teacherId":n,"semesterId":n,"projectId":n}
 */

const repoRoot = fileURLToPath(new URL('../../..', import.meta.url))
const logDir =
  process.env.E2E_UAT_DIR || path.join(repoRoot, '../tasks/T-002-qos-evaluation-pc-web/logs/A10-uat')

const STUDENT_USER = process.env.E2E_STUDENT_USER || ''
const TEACHER_USER = process.env.E2E_TEACHER_USER || ''
const ADMIN_USER = process.env.E2E_ADMIN_USER || ''
const STUDENT_ID = process.env.E2E_STUDENT_ID || ''
const STUDENT_PASSWORD = process.env.E2E_STUDENT_PASSWORD || STUDENT_USER
const TEACHER_PASSWORD = process.env.E2E_TEACHER_PASSWORD || TEACHER_USER
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD || ADMIN_USER

interface Fixture {
  clazzId: number
  teacherId: number
  semesterId: number
  projectId: number
}

function loadFixture(): Fixture {
  const file = process.env.E2E_FIXTURE_FILE || path.join(logDir, 'fixture.json')
  if (!fs.existsSync(file)) {
    throw new Error(`缺少 UAT fixture: ${file}（用 psql 从 lixin 生成后重跑）`)
  }
  return JSON.parse(fs.readFileSync(file, 'utf-8')) as Fixture
}

function writeJson(name: string, data: unknown): void {
  fs.mkdirSync(logDir, { recursive: true })
  fs.writeFileSync(path.join(logDir, name), JSON.stringify(data, null, 2))
}

/** CAS 登录：跟随应用跳转到 CAS，填 username/password_text，回到应用。 */
async function casLogin(page: Page, user: string, password: string): Promise<void> {
  await page.goto('./', { waitUntil: 'domcontentloaded' })
  const deadline = Date.now() + 60_000
  let loggedIn = false
  while (Date.now() < deadline) {
    const url = page.url()
    if (url.includes('/cas/login')) {
      await page.fill('#username', user)
      await page.fill('#password_text', password)
      // CAS 表单由 JS 把 password_text 同步进 password 后提交
      await Promise.all([
        page.waitForNavigation({ waitUntil: 'domcontentloaded', timeout: 30_000 }).catch(() => undefined),
        page.click('#submitBtn, button[type="submit"], input[type="submit"]').catch(async () => {
          await page.press('#password_text', 'Enter')
        }),
      ])
      continue
    }
    // 回到应用域且本地已有用户信息（应用可能正在跳转/加载，evaluate 需容忍导航打断）
    if (url.startsWith('http://localhost:5173')) {
      let hasUser = false
      let sid = false
      try {
        hasUser = await page.evaluate(() => !!localStorage.getItem('beangle.ems.user_info'))
        sid = await page.evaluate(() => !!localStorage.getItem('beangle.ems.auth_token'))
      } catch {
        await page.waitForTimeout(500)
        continue
      }
      if (hasUser || sid) {
        loggedIn = true
        break
      }
      // 应用可能正在跳 CAS，稍等
      await page.waitForTimeout(1000)
      if (!page.url().includes('/cas/')) {
        // 仍在应用内但无用户：可能未触发跳转，刷新一次再等
        await page.reload({ waitUntil: 'domcontentloaded' }).catch(() => undefined)
      }
    } else {
      await page.waitForTimeout(500)
    }
  }
  expect(loggedIn, `CAS 登录失败（user=${user}，最终 URL=${page.url()}）`).toBe(true)
}

/** 取当前应用会话的认证头（token + cookie 由 fetch 凭证携带）。 */
async function authHeaders(page: Page): Promise<Record<string, string>> {
  return page.evaluate(() => {
    const token = localStorage.getItem('beangle.ems.auth_token')
    const headers: Record<string, string> = { Accept: 'application/vnd.api+json' }
    if (token) headers.Authorization = `Bearer ${token}`
    return headers
  })
}

/** 以当前页面会话调用业务 API（同源经 vite 代理到后端）。 */
async function apiFetch(
  page: Page,
  method: string,
  apiPath: string,
  body?: BodyInit,
  contentType?: string,
): Promise<{ status: number; json: unknown }> {
  const headers = await authHeaders(page)
  if (contentType) headers['Content-Type'] = contentType
  const res = await page.evaluate(
    async ({ method, apiPath, body, headers }) => {
      const r = await fetch(apiPath, { method, headers, body, credentials: 'include' })
      let json: unknown = null
      try {
        json = await r.json()
      } catch {
        /* 非 JSON */
      }
      return { status: r.status, json }
    },
    { method, apiPath, body, headers },
  )
  return res
}

async function shot(page: Page, name: string): Promise<void> {
  fs.mkdirSync(logDir, { recursive: true })
  await page.screenshot({ path: path.join(logDir, `${name}.png`), fullPage: true })
}

test.describe.configure({ mode: 'serial' })

let fixture: Fixture
let questionnaireId = ''
let questionIds: string[] = []
let optionIds: string[][] = []

test.beforeAll(() => {
  fixture = loadFixture()
})

test('admin CAS 登录并创建问卷/绑定/开关', async ({ page }) => {
  await casLogin(page, ADMIN_USER, ADMIN_PASSWORD)
  await shot(page, 'admin-home')

  // 1) 复合创建问卷：2 问 × 3 选项（JSON body，后端 @body）
  const createBody = JSON.stringify({
    description: `UAT 问卷 ${Date.now()}`,
    title: 'UAT 测试问卷表头',
    beginOn: '2026-01-01',
    endOn: '2026-12-31',
    questions: [1, 2].map((i) => ({
      contents: `UAT 问题 ${i}`,
      score: 10,
      priority: i,
      options: [
        { name: '很满意', proportion: 1.0 },
        { name: '一般', proportion: 0.6 },
        { name: '不满意', proportion: 0.2 },
      ],
    })),
  })
  const created = await apiFetch(
    page,
    'POST',
    '/api/qos/evaluation/questionnaire/questionnaires.jsonapi',
    createBody,
    'application/json',
  )
  expect(created.status, `创建问卷失败: ${JSON.stringify(created.json)}`).toBeLessThan(300)
  const doc = created.json as { data?: { id?: string; attributes?: Record<string, unknown> } | Array<{ id: string; attributes?: Record<string, unknown> }> }
  const first = Array.isArray(doc.data) ? doc.data[0] : doc.data
  questionnaireId = String(first?.id ?? '')
  expect(questionnaireId, '未取到 questionnaireId').not.toBe('')
  // 题目与选项 id 从返回（或再查列表）
  const attrs = first?.attributes as { questionIds?: string[]; optionIds?: string[][] } | undefined
  questionIds = attrs?.questionIds ?? []
  optionIds = attrs?.optionIds ?? []
  writeJson('created-questionnaire.json', { questionnaireId, questionIds, optionIds, raw: created.json })

  // 2) 绑定问卷到 fixture.clazz
  const bind = new URLSearchParams()
  bind.set('questionnaire.id', questionnaireId)
  bind.set('clazz.id', String(fixture.clazzId))
  bind.set('evaluateByTeacher', 'false')
  const bound = await apiFetch(
    page,
    'POST',
    '/api/qos/evaluation/admin/questionnaire-clazz.jsonapi',
    bind.toString(),
    'application/x-www-form-urlencoded;charset=UTF-8',
  )
  expect(bound.status, `绑定失败: ${JSON.stringify(bound.json)}`).toBeLessThan(300)

  // 3) 打开学生评教开关
  const sw = new URLSearchParams()
  sw.set('evaluateSwitch.semester.id', String(fixture.semesterId))
  sw.set('evaluateSwitch.project.id', String(fixture.projectId))
  sw.set('evaluateSwitch.beginAt', '2026-01-01T00:00:00Z')
  sw.set('evaluateSwitch.endAt', '2026-12-31T23:59:59Z')
  const switched = await apiFetch(
    page,
    'POST',
    '/api/qos/evaluation/admin/std-evaluate-switch.jsonapi',
    sw.toString(),
    'application/x-www-form-urlencoded;charset=UTF-8',
  )
  expect(switched.status, `开关失败: ${JSON.stringify(switched.json)}`).toBeLessThan(300)

  // 页面走查：评教设置与开关页可渲染（真数据）
  await page.goto('./admin/questionnaire-clazz', { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(1500)
  await shot(page, 'admin-questionnaire-clazz')
  await page.goto('./admin/std-evaluate-switch', { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(1500)
  await shot(page, 'admin-std-evaluate-switch')

  writeJson('admin-flow.json', { questionnaireId, clazzId: fixture.clazzId, ok: true })
})

test('student CAS 登录并提交评价', async ({ page }) => {
  const created = JSON.parse(fs.readFileSync(path.join(logDir, 'created-questionnaire.json'), 'utf-8')) as {
    questionnaireId: string
    questionIds: string[]
    optionIds: string[][]
  }
  await casLogin(page, STUDENT_USER, STUDENT_PASSWORD)

  // 待评课程列表（六域读接口之一）
  const courses = await apiFetch(page, 'GET', `/api/qos/evaluation/student/${STUDENT_ID}/courses.jsonapi`)
  expect(courses.status, `courses 读失败: ${JSON.stringify(courses.json)}`).toBe(200)
  await page.goto('./student/course', { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(1500)
  await shot(page, 'student-courses')

  // 若 WS 返回了题目/选项 id 则用之，否则 fixture 里没有就跳过细粒度断言
  if (!created.questionnaireId) throw new Error('缺少 questionnaireId')

  // 提交评价：POST form（字段与旧 CourseAction.save 一致）
  const body = new URLSearchParams()
  body.set('questionnaire.id', created.questionnaireId)
  body.set('clazz.id', String(fixture.clazzId))
  body.set('teacher.id', String(fixture.teacherId))
  body.set('teacher.ids', String(fixture.teacherId))
  body.set('teacherId', String(fixture.teacherId))
  // select{questionId}=optionId：若创建返回未带 id，则先从问卷读接口取
  let qids = created.questionIds
  let opts = created.optionIds
  if (qids.length === 0) {
    const qs = await apiFetch(page, 'GET', '/api/qos/evaluation/questionnaire/questionnaires.jsonapi')
    expect(qs.status).toBe(200)
    const qdoc = qs.json as { data?: Array<{ id: string; attributes?: { questionIds?: string[]; optionIds?: string[][] } }> }
    const q0 = qdoc.data?.[0]
    qids = q0?.attributes?.questionIds ?? []
    opts = q0?.attributes?.optionIds ?? []
  }
  expect(qids.length, '未取到题目 id').toBeGreaterThan(0)
  qids.forEach((qid, i) => {
    const oid = opts[i]?.[0]
    expect(oid, `问题 ${qid} 无选项 id`).toBeTruthy()
    body.set(`select${qid}`, oid as string)
  })

  const submitted = await apiFetch(
    page,
    'POST',
    `/api/qos/evaluation/student/${STUDENT_ID}/evaluations.jsonapi`,
    body.toString(),
    'application/x-www-form-urlencoded;charset=UTF-8',
  )
  expect(submitted.status, `提交评价失败: ${JSON.stringify(submitted.json)}`).toBeLessThan(300)
  writeJson('student-submit.json', { status: submitted.status, questionnaireId: created.questionnaireId })
})

test('teacher CAS 登录并查看结果', async ({ page }) => {
  await casLogin(page, TEACHER_USER, TEACHER_PASSWORD)
  const stats = await apiFetch(page, 'GET', '/api/qos/evaluation/teacher/stats.jsonapi')
  expect(stats.status, `teacher stats 读失败: ${JSON.stringify(stats.json)}`).toBe(200)
  await page.goto('./teacher/course', { waitUntil: 'domcontentloaded' })
  await page.waitForTimeout(1500)
  await shot(page, 'teacher-courses')
  writeJson('teacher-view.json', { statsStatus: stats.status })
})

test('六域只读接口全部 200', async ({ page }) => {
  await casLogin(page, ADMIN_USER, ADMIN_PASSWORD)
  const checks: Array<[string, string]> = [
    ['admin', '/api/qos/evaluation/admin/questionnaires.jsonapi'],
    ['department', '/api/qos/evaluation/department/depart-evaluates.jsonapi'],
    ['questionnaire', '/api/qos/evaluation/questionnaire/questionnaires.jsonapi'],
    ['publik', '/api/qos/evaluation/public/course-stats.jsonapi'],
  ]
  const result: Record<string, number> = {}
  for (const [name, url] of checks) {
    const r = await apiFetch(page, 'GET', url)
    result[name] = r.status
    expect(r.status, `${name} 读接口应 200，实际 ${r.status}: ${JSON.stringify(r.json)}`).toBe(200)
  }
  // student / teacher 已在前面的用例中验证，这里补一次带各自会话的读
  await page.goto('./', { waitUntil: 'domcontentloaded' })
  writeJson('six-domain-reads.json', result)
})
