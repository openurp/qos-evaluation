import { execSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { expect, test, type Page } from '@playwright/test'

/**
 * 造数：2 维度（Indicator）× 各 1 题 × score=50 → 满分 100；
 * 3 名学生提交得 100 / 80 / 60。
 * 路径：API 建问卷 + SQL 拆 Indicator + API 绑定/开关 + 三名学生 CAS 提交。
 */

// 与 uat.spec 同类坑：import.meta.url 相对解析会落到 $REPO/../tasks；默认钉死绝对路径，可用 env 覆盖
const logDir =
  process.env.E2E_SEED_DIR ||
  '/home/chaostone/workspace/tasks/T-002-qos-evaluation-pc-web/logs/seed-eval'
const fixtureFile =
  process.env.E2E_FIXTURE_FILE ||
  '/home/chaostone/workspace/tasks/T-002-qos-evaluation-pc-web/logs/A10-uat/fixture.json'

const ADMIN_USER = process.env.E2E_ADMIN_USER || '0005'
// A = UAT 学生；B/C 为本脚本扩进班级的两名学生（密码=学号）
const STUDENTS = [
  { user: process.env.E2E_STUDENT_USER || '241440337', id: process.env.E2E_STUDENT_ID || '422605', name: 'A' },
  { user: process.env.SEED_STUDENT_B_USER || '241210102', id: process.env.SEED_STUDENT_B_ID || '421136', name: 'B' },
  { user: process.env.SEED_STUDENT_C_USER || '241210103', id: process.env.SEED_STUDENT_C_ID || '426068', name: 'C' },
]

interface Fixture {
  clazzId: number
  teacherId: number
  semesterId: number
  projectId: number
}

function psql(sql: string): string {
  // 压成单行：JSON.stringify 会把换行转成 \n，psql -c 不认
  const oneLine = sql.replace(/\s+/g, ' ').trim()
  const cmd = `PGPASSWORD=openurp psql -h localhost -U openurp -d openurp_lixin -At -F'|' -c ${JSON.stringify(oneLine)}`
  return execSync(cmd, { encoding: 'utf-8', stdio: ['ignore', 'pipe', 'pipe'] }).trim()
}

function writeJson(name: string, data: unknown): void {
  fs.mkdirSync(logDir, { recursive: true })
  fs.writeFileSync(path.join(logDir, name), JSON.stringify(data, null, 2))
}

async function casLogin(page: Page, user: string, password: string): Promise<void> {
  await page.goto('./', { waitUntil: 'domcontentloaded' })
  const deadline = Date.now() + 60_000
  let loggedIn = false
  while (Date.now() < deadline) {
    const url = page.url()
    if (url.includes('/cas/login')) {
      await page.fill('#username', user)
      await page.fill('#password_text', password)
      await Promise.all([
        page.waitForNavigation({ waitUntil: 'domcontentloaded', timeout: 30_000 }).catch(() => undefined),
        page.click('#submitBtn, button[type="submit"], input[type="submit"]').catch(async () => {
          await page.press('#password_text', 'Enter')
        }),
      ])
      continue
    }
    if (url.startsWith('http://localhost:5173')) {
      let hasUser = false
      try {
        hasUser = await page.evaluate(() => !!localStorage.getItem('beangle.ems.user_info'))
      } catch {
        await page.waitForTimeout(500)
        continue
      }
      if (hasUser) {
        loggedIn = true
        break
      }
      await page.waitForTimeout(1000)
      if (!page.url().includes('/cas/')) {
        await page.reload({ waitUntil: 'domcontentloaded' }).catch(() => undefined)
      }
    } else {
      await page.waitForTimeout(500)
    }
  }
  expect(loggedIn, `CAS 登录失败（user=${user}，最终 URL=${page.url()}）`).toBe(true)
}

async function authHeaders(page: Page): Promise<Record<string, string>> {
  return page.evaluate(() => {
    const token = localStorage.getItem('beangle.ems.auth_token')
    const headers: Record<string, string> = { Accept: 'application/vnd.api+json' }
    if (token) headers.Authorization = `Bearer ${token}`
    return headers
  })
}

async function apiFetch(
  page: Page,
  method: string,
  apiPath: string,
  body?: BodyInit,
  contentType?: string,
): Promise<{ status: number; json: unknown }> {
  const headers = await authHeaders(page)
  if (contentType) headers['Content-Type'] = contentType
  return page.evaluate(
    async ({ method, apiPath, body, headers }) => {
      const r = await fetch(apiPath, { method, headers, body, credentials: 'include' })
      let json: unknown = null
      try {
        json = await r.json()
      } catch {
        /* non-json */
      }
      return { status: r.status, json }
    },
    { method, apiPath, body, headers },
  )
}

test.describe.configure({ mode: 'serial' })

let fixture: Fixture
let questionnaireId = ''
let questionIds: string[] = []
/** optionIds[q][0..2] = 很满意/一般/不满意（创建时 JSON 顺序） */
let optionIds: string[][] = []
let dimAttId = ''
let dimEffId = ''

test.beforeAll(() => {
  fixture = JSON.parse(fs.readFileSync(fixtureFile, 'utf-8')) as Fixture
  fs.mkdirSync(logDir, { recursive: true })
})

test('0 准备：为班级追加两名 taker', () => {
  const tpl = psql(
    `SELECT course_id, course_type_id, take_type_id, election_mode_id, semester_id
     FROM edu.course_takers WHERE clazz_id=${fixture.clazzId} AND std_id=422605`,
  )
  const [courseId, courseTypeId, takeTypeId, electionModeId, semesterId] = tpl.split('|')
  for (const s of STUDENTS.slice(1)) {
    const exists = psql(
      `SELECT count(*) FROM edu.course_takers WHERE clazz_id=${fixture.clazzId} AND std_id=${s.id}`,
    )
    if (exists === '0') {
      psql(
        `INSERT INTO edu.course_takers
         (id, course_id, course_type_id, clazz_id, std_id, alternative, take_type_id,
          free_listening, semester_id, election_mode_id, updated_at)
         VALUES (datetime_id(), ${courseId}, ${courseTypeId}, ${fixture.clazzId}, ${s.id},
                 false, ${takeTypeId}, false, ${semesterId}, ${electionModeId}, now())`,
      )
    }
  }
  const takers = psql(
    `SELECT ct.std_id, u.code FROM edu.course_takers ct
     JOIN base.students s ON s.id=ct.std_id
     JOIN base.users u ON u.id=s.user_id
     WHERE ct.clazz_id=${fixture.clazzId} ORDER BY ct.std_id`,
  )
  writeJson('takers.txt', takers)
  expect(takers.split('\n').filter(Boolean).length).toBeGreaterThanOrEqual(3)

  // 清掉该班旧评教：否则 update 路径对旧 questionResults 走 remove 时
  // 会因 result=null 触发 PropertyValueException（见 EvaluationsWS.save ~131）
  const studentsCsv = STUDENTS.map((s) => s.id).join(',')
  psql(
    `DELETE FROM qos.question_results WHERE result_id IN (
       SELECT id FROM qos.evaluate_results
       WHERE clazz_id=${fixture.clazzId} AND student_id IN (${studentsCsv}))`,
  )
  psql(
    `DELETE FROM qos.evaluate_results
     WHERE clazz_id=${fixture.clazzId} AND student_id IN (${studentsCsv})`,
  )
})

test('1 admin 建 2×50 分问卷 + 拆两 Indicator + 绑定', async ({ page }) => {
  // 幂等：若上次已建过「维度测评」问卷则复用（bigint id 不能经 Number()）
  const existing = psql(
    `SELECT id FROM qos.questionnaires WHERE title='维度测评-两维百分制' ORDER BY id DESC LIMIT 1`,
  )
  if (existing) {
    questionnaireId = existing
    questionIds = psql(
      `SELECT q.id FROM qos.questions q
       JOIN qos.questionnaires_questions qq ON qq.question_id = q.id
       WHERE qq.questionnaire_id = ${questionnaireId} ORDER BY q.priority`,
    ).split('\n').filter(Boolean)
    optionIds = questionIds.map((qid) =>
      psql(`SELECT id FROM qos.options WHERE group_id =
        (SELECT option_group_id FROM qos.questions WHERE id = ${qid}) ORDER BY id`).split('\n').filter(Boolean),
    )
  } else {
    await casLogin(page, ADMIN_USER, ADMIN_USER)
    const createBody = JSON.stringify({
      description: `测试造数 2维×1题 满分100 ${Date.now()}`,
      title: '维度测评-两维百分制',
      beginOn: '2026-01-01',
      endOn: '2026-12-31',
      questions: [
        {
          contents: '维度1：教学态度（本题满分50）',
          score: 50,
          priority: 1,
          options: [
            { name: '很满意', proportion: 1.0 },
            { name: '一般', proportion: 0.6 },
            { name: '不满意', proportion: 0.2 },
          ],
        },
        {
          contents: '维度2：教学效果（本题满分50）',
          score: 50,
          priority: 2,
          options: [
            { name: '很满意', proportion: 1.0 },
            { name: '一般', proportion: 0.6 },
            { name: '不满意', proportion: 0.2 },
          ],
        },
      ],
    })
    const created = await apiFetch(
      page,
      'POST',
      '/api/qos/evaluation/questionnaire/questionnaires.jsonapi',
      createBody,
      'application/json',
    )
    expect(created.status, `创建问卷失败: ${JSON.stringify(created.json)}`).toBeLessThan(300)
    const doc = created.json as {
      data?: { id?: string; attributes?: Record<string, unknown> } | Array<{ id: string; attributes?: Record<string, unknown> }>
    }
    const first = Array.isArray(doc.data) ? doc.data[0] : doc.data
    questionnaireId = String(first?.id ?? '')
    expect(questionnaireId).not.toBe('')
    const attrs = first?.attributes as { questionIds?: string[]; optionIds?: string[][] } | undefined
    questionIds = attrs?.questionIds ?? []
    optionIds = attrs?.optionIds ?? []
  }
  expect(questionIds.length, '应有 2 道题').toBe(2)
  expect(optionIds.length).toBe(2)
  expect(optionIds[0].length).toBe(3)

  // SQL：第二维度 + 按题拆 indicator（id 保持字符串，避免 JS 精度丢失）
  const defIndicator = psql(`SELECT indicator_id FROM qos.questions WHERE id = ${questionIds[0]}`)
  expect(defIndicator, 'q1 indicator 为空').not.toBe('')
  dimAttId = defIndicator
  let effId = psql(
    `SELECT id FROM qos.indicators WHERE code='DIM_EFF' AND project_id=${fixture.projectId} LIMIT 1`,
  )
  if (!effId) {
    effId = psql(`SELECT datetime_id()`)
    psql(
      `INSERT INTO qos.indicators (id, code, name, project_id, begin_on, updated_at)
       VALUES (${effId}, 'DIM_EFF', '教学效果', ${fixture.projectId}, CURRENT_DATE, now())`,
    )
  }
  psql(
    `UPDATE qos.indicators SET code='DIM_ATT', name='教学态度'
     WHERE id = ${dimAttId} AND (name IS DISTINCT FROM '教学态度')`,
  )
  psql(`UPDATE qos.questions SET indicator_id = ${dimAttId} WHERE id = ${questionIds[0]}`)
  psql(`UPDATE qos.questions SET indicator_id = ${effId} WHERE id = ${questionIds[1]}`)
  dimEffId = effId

  const split = psql(
    `SELECT id, score, indicator_id, left(contents, 20) FROM qos.questions
     WHERE id IN (${questionIds[0]}, ${questionIds[1]}) ORDER BY priority`,
  )
  writeJson('questions-split.txt', split)
  const inds = split.split('\n').map((r) => r.split('|')[2])
  expect(new Set(inds).size, '两题必须挂在不同 indicator').toBe(2)

  // 绑定 + 开关（复用路径也需 admin 会话）
  await casLogin(page, ADMIN_USER, ADMIN_USER)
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

  writeJson('seed-config.json', {
    questionnaireId,
    questionIds,
    optionIds,
    dimAttId,
    dimEffId,
    clazzId: fixture.clazzId,
    teacherId: fixture.teacherId,
    students: STUDENTS,
  })
})

/**
 * 三名学生提交：
 * A 满意+满意 → 100；B 满意+一般 → 80；C 满意+不满意 → 60
 */
for (const [idx, student] of STUDENTS.entries()) {
  const combo: [number, number] =
    idx === 0 ? [0, 0] : idx === 1 ? [0, 1] : [0, 2] // option index per question
  const expected = [100, 80, 60][idx]

  test(`2 学生${student.name} 提交评价（期望 ${expected} 分）`, async ({ page }) => {
    const cfg = JSON.parse(fs.readFileSync(path.join(logDir, 'seed-config.json'), 'utf-8')) as {
      questionnaireId: string
      questionIds: string[]
      optionIds: string[][]
    }
    await casLogin(page, student.user, student.user)

    const body = new URLSearchParams()
    body.set('questionnaire.id', cfg.questionnaireId)
    body.set('clazz.id', String(fixture.clazzId))
    body.set('teacher.id', String(fixture.teacherId))
    body.set('teacher.ids', String(fixture.teacherId))
    body.set('teacherId', String(fixture.teacherId))
    cfg.questionIds.forEach((qid, qi) => {
      const oid = cfg.optionIds[qi][combo[qi]]
      expect(oid, `q${qi} option missing`).toBeTruthy()
      body.set(`select${qid}`, oid)
    })

    const submitted = await apiFetch(
      page,
      'POST',
      `/api/qos/evaluation/student/${student.id}/evaluations.jsonapi`,
      body.toString(),
      'application/x-www-form-urlencoded;charset=UTF-8',
    )
    expect(submitted.status, `提交失败: ${JSON.stringify(submitted.json)}`).toBeLessThan(300)
    const msg = (submitted.json as { meta?: { message?: string } })?.meta?.message
    expect(msg, `提交响应异常: ${JSON.stringify(submitted.json)}`).toBe('保存成功')

    // 立刻读库断言分数
    const score = psql(
      `SELECT er.score FROM qos.evaluate_results er
       WHERE er.clazz_id=${fixture.clazzId} AND er.student_id=${student.id}
         AND er.teacher_id=${fixture.teacherId}
         AND er.questionnaire_id=${cfg.questionnaireId}
       ORDER BY er.updated_at DESC LIMIT 1`,
    )
    expect(score, `学生${student.name} 未写入 evaluate_results`).not.toBe('')
    expect(Number(score), `学生${student.name} 总分应为 ${expected}，实际 ${score}`).toBeCloseTo(expected, 2)
    writeJson(`submit-${student.name}.json`, {
      user: student.user,
      id: student.id,
      expected,
      score: Number(score),
      status: submitted.status,
    })
  })
}

test('3 汇总校验：两维 + 三档分数', () => {
  const cfg = JSON.parse(fs.readFileSync(path.join(logDir, 'seed-config.json'), 'utf-8')) as {
    questionnaireId: string
  }
  const rows = psql(
    `SELECT er.student_id, er.score,
            qr.score, ind.name, q.contents
     FROM qos.evaluate_results er
     JOIN qos.question_results qr ON qr.result_id = er.id
     JOIN qos.indicators ind ON ind.id = qr.indicator_id
     JOIN qos.questions q ON q.id = qr.question_id
     WHERE er.questionnaire_id = ${cfg.questionnaireId}
     ORDER BY er.score DESC, er.student_id, q.priority`,
  )
  writeJson('verify-rows.txt', rows)

  const totals = psql(
    `SELECT string_agg(DISTINCT er.score::text, ',' ORDER BY er.score::text)
     FROM qos.evaluate_results er
     WHERE er.questionnaire_id = ${cfg.questionnaireId}`,
  )
  // 期望出现 100,80,60
  expect(totals).toContain('100')
  expect(totals).toContain('80')
  expect(totals).toContain('60')

  const maxTotal = psql(
    `SELECT sum(score) FROM qos.questions q
     JOIN qos.questionnaires_questions qq ON qq.question_id = q.id
     WHERE qq.questionnaire_id = ${cfg.questionnaireId}`,
  )
  expect(Number(maxTotal)).toBe(100)

  const dimCount = psql(
    `SELECT count(DISTINCT indicator_id) FROM qos.questions q
     JOIN qos.questionnaires_questions qq ON qq.question_id = q.id
     WHERE qq.questionnaire_id = ${cfg.questionnaireId}`,
  )
  expect(Number(dimCount)).toBe(2)

  writeJson('seed-report.json', {
    ok: true,
    questionnaireId: cfg.questionnaireId,
    questionnaireMax: Number(maxTotal),
    dimensions: Number(dimCount),
    totals: totals.split(','),
    logDir,
  })
})
