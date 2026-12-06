<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>添加督导组评教</h2>
        </div>
        <div class="data-header-tools">
          <t-button theme="primary" :loading="submitting" @click="submit">提交</t-button>
          <t-button variant="outline" @click="goBack">返回</t-button>
        </div>
      </header>
      <main class="data-region report-body">
      <t-descriptions :column="5" size="small" bordered>
        <t-descriptions-item label="教师工号">{{ header.staffCode }}</t-descriptions-item>
        <t-descriptions-item label="教师姓名">{{ header.teacherName }}</t-descriptions-item>
        <t-descriptions-item label="所在院系">{{ header.department }}</t-descriptions-item>
        <t-descriptions-item label="开课院系">{{ header.teachDepartment }}</t-descriptions-item>
        <t-descriptions-item label="评教总分">
          <span class="total-score">{{ header.totalScore }}</span>
        </t-descriptions-item>
      </t-descriptions>

      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && questions.length === 0" class="empty-tip">暂无数据</div>

      <table v-else class="question-table">
        <thead>
          <tr>
            <th style="width: 15%">问题类型</th>
            <th style="width: 45%">问题内容</th>
            <th style="width: 20%">分值({{ questionnaireScore }})</th>
            <th style="width: 20%">得分</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="question in questions" :key="question.id">
            <td>{{ question.typeName }}</td>
            <td class="left">{{ question.contents }}</td>
            <td>{{ question.score }}</td>
            <td>
              <t-input-number
                v-model="scores[question.id]"
                :min="0"
                :max="Number(question.score) || 100"
                :step="1"
                style="width: 120px"
              />
            </td>
          </tr>
        </tbody>
      </table>

      <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/department/supervisior-evaluate/form.jsonapi'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const error = ref('')
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const header = reactive({
  staffCode: '',
  teacherName: '',
  department: '',
  teachDepartment: '',
  totalScore: '',
})
const questionnaireScore = ref('')
const evaluateId = ref(String(route.query.id ?? ''))
const semesterId = ref('')
const questions = ref<{ id: string; typeName: string; contents: string; score: string }[]>([])
const scores = reactive<Record<string, number | undefined>>({})

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function pick(row: Row, ...paths: string[]): unknown {
  for (const path of paths) {
    let current: any = row
    for (const key of path.split('.')) {
      current = current === undefined || current === null ? undefined : current[key]
    }
    if (current !== undefined && current !== null && current !== '') return current
  }
  return undefined
}

function extractQuestions(data: any): Row[] {
  if (!data) return []
  if (Array.isArray(data)) return data
  if (Array.isArray(data.questions)) return data.questions
  if (data.questionTree && typeof data.questionTree === 'object') {
    const list: Row[] = []
    for (const [key, value] of Object.entries<any>(data.questionTree)) {
      const typeName = text((key as any)?.name ?? key)
      for (const item of Array.isArray(value) ? value : []) {
        list.push({ ...item, typeName: text(item.typeName ?? item.indicator?.name ?? typeName) })
      }
    }
    return list
  }
  return []
}

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const doc = await apiClient.get(API, { query: { id: evaluateId.value } })
    const data: any = Array.isArray(doc.data) ? (doc.data[0] ?? null) : doc.data
    const source: Row = data ?? {}
    const teacher = source.teacher ?? source.supervisiorEvaluate?.teacher ?? {}
    header.staffCode = text(pick(teacher, 'staff.code') ?? source.staffCode)
    header.teacherName = text(teacher.name ?? source.teacherName)
    header.department = text(pick(teacher, 'department.name') ?? source.departmentName)
    header.teachDepartment = text(pick(source, 'department.name') ?? source.teachDepartment)
    header.totalScore = text(source.totalScore ?? source.supervisiorEvaluate?.totalScore)
    questionnaireScore.value = text(source.questionnaire?.totalScore) || questionnaireScore.value
    evaluateId.value = text(source.id) || evaluateId.value
    semesterId.value = text(pick(source, 'semester.id') ?? pick(source, 'supervisiorEvaluate.semester.id'))
    questions.value = extractQuestions(source).map((item) => ({
      id: text(item.id ?? item.questionId),
      typeName: text(item.typeName ?? item.indicator?.name ?? item.questionType?.name),
      contents: text(item.contents ?? item.content),
      score: text(item.score ?? item.maxScore ?? '0'),
    }))
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
    questions.value = []
  } finally {
    loading.value = false
  }
})

async function submit(): Promise<void> {
  message.value = ''
  const body = new URLSearchParams()
  if (evaluateId.value) body.set('id', evaluateId.value)
  if (semesterId.value) body.set('semester.id', semesterId.value)
  for (const question of questions.value) {
    const value = scores[question.id]
    const max = Number(question.score)
    if (value === undefined || value === null || Number.isNaN(Number(value))) {
      messageType.value = 'fail'
      message.value = `请输入0-${max}之间的数字（${question.contents.slice(0, 12)}…）`
      return
    }
    if (Number(value) < 0 || Number(value) > max) {
      messageType.value = 'fail'
      message.value = `请输入0-${max}之间的数字`
      return
    }
    body.set(`${question.id}_score`, String(value))
  }
  submitting.value = true
  try {
    await apiClient.postForm(API, body)
    messageType.value = 'ok'
    message.value = '提交成功'
  } catch (e) {
    messageType.value = 'fail'
    message.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}

function goBack(): void {
  void router.push('/department/supervisior-evaluate')
}
</script>

<style scoped>
.report-body {
  padding: 16px 18px;
}
.total-score {
  color: #d54941;
  font-weight: 700;
}
.question-table {
  width: 100%;
  margin-top: 12px;
  border-collapse: collapse;
}
.question-table th,
.question-table td {
  border: 1px solid var(--td-component-border, #e7eaef);
  padding: 8px;
  text-align: center;
}
.question-table th {
  background: var(--td-bg-color-container-hover, #f3f4f6);
}
.question-table td.left {
  text-align: left;
}
.submit-message {
  margin-top: 12px;
  font-size: 13px;
}
.submit-message.ok {
  color: var(--td-success-color, #2ba471);
}
.submit-message.fail {
  color: var(--td-error-color, #d54941);
}
</style>
