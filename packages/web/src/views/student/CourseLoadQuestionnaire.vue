<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">{{ title }}</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <div class="questionnaire-head">
        <pre v-if="questionnaireTitle" class="questionnaire-title">{{ questionnaireTitle }}</pre>
        <div class="questionnaire-meta">
          课程名称：{{ courseName }}&nbsp;&nbsp;&nbsp;&nbsp;教师姓名：{{ teacherNames }}
        </div>
      </div>

      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && questions.length === 0" class="empty-tip">暂无数据</div>

      <table v-else class="question-table">
        <thead>
          <tr>
            <th style="width: 15%">问题类别</th>
            <th style="width: 50%">问题内容</th>
            <th style="width: 35%">选项</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(question, index) in questions" :key="String(question.id ?? index)">
            <td>{{ typeName(question) }}</td>
            <td class="question-content">{{ index + 1 }}:{{ contentsOf(question) }}</td>
            <td>
              <t-radio-group
                v-model="answers[questionKey(question)]"
                :options="optionsOf(question)"
                :disabled="submitting"
              />
            </td>
          </tr>
        </tbody>
      </table>

      <div class="remark-block">
        <label class="remark-label">文字评教</label>
        <t-textarea v-model="remark" :maxlength="300" :autosize="{ minRows: 3, maxRows: 6 }" placeholder="选填" />
      </div>

      <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>

      <div class="form-actions">
        <t-button theme="primary" :loading="submitting" @click="submit">保存</t-button>
        <t-button variant="outline" @click="reset">重置</t-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'
import { studentApi } from '@/api/student'

type Row = Record<string, any>

const route = useRoute()
const router = useRouter()

const clazzId = computed(() => String(route.query.clazzId ?? ''))
const teacherId = computed(() => String(route.query.teacherId ?? ''))
const state = computed(() => String(route.query.state ?? 'evaluate'))
const title = computed(() => `${state.value === 'update' ? '修改' : '添加'}课程评估`)

const loading = ref(false)
const error = ref('')
const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const courseName = ref('')
const teacherNames = ref('')
const questionnaireTitle = ref('')
const questions = ref<Row[]>([])
const answers = reactive<Record<string, string>>({})
const remark = ref('')

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function questionKey(question: Row): string {
  return text(question.id ?? question.questionId)
}

function typeName(question: Row): string {
  const type = question.questionType ?? question.indicator ?? question.category
  return text(type?.name ?? question.typeName ?? '')
}

function contentsOf(question: Row): string {
  return text(question.contents ?? question.content ?? question.title)
}

function optionsOf(question: Row): { label: string; value: string }[] {
  const group = question.optionGroup ?? question.options
  const list = Array.isArray(group) ? group : Array.isArray(group?.options) ? group.options : []
  return list.map((option: any) => ({
    label: text(option?.name ?? option?.label),
    value: text(option?.id ?? option?.value),
  }))
}

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const path = await studentApi('/evaluations.jsonapi')
    const doc = await apiClient.get(path, { query: { 'clazz.id': clazzId.value } })
    const data: any = doc.data
    let list: Row[] = []
    let source: Row | null = null
    if (Array.isArray(data)) {
      if (data.length === 1 && Array.isArray(data[0]?.questions)) {
        source = data[0]
        list = data[0].questions
      } else {
        list = data
      }
    } else if (data && Array.isArray(data.questions)) {
      source = data
      list = data.questions
    }
    questions.value = list.map((item) => unwrap(item))
    if (source) {
      courseName.value = text(source.clazz?.course?.name ?? source.courseName ?? courseName.value)
      teacherNames.value = text(source.teacherName ?? source.teachers?.map((t: any) => t?.user?.name ?? t?.name).join('、') ?? teacherNames.value)
      questionnaireTitle.value = text(source.questionnaire?.title ?? source.title ?? '')
    }
    if (questions.value.length > 0) {
      courseName.value =
        courseName.value || text(questions.value[0]?.clazz?.course?.name ?? questions.value[0]?.courseName ?? '')
      questionnaireTitle.value =
        questionnaireTitle.value || text(questions.value[0]?.questionnaire?.title ?? '')
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
    questions.value = []
  } finally {
    loading.value = false
  }
}

/** JSON:API 资源 → 扁平行；已扁平的原样返回。 */
function unwrap(resource: Row): Row {
  if (resource && resource.attributes) {
    return { id: resource.id, ...(resource.attributes ?? {}) } as Row
  }
  return resource
}

function goBack(): void {
  void router.push('/student/course')
}

function reset(): void {
  for (const key of Object.keys(answers)) delete answers[key]
  remark.value = ''
  message.value = ''
}

async function submit(): Promise<void> {
  message.value = ''
  const missing = questions.value
    .map((question, index) => ({ question, index }))
    .filter(({ question }) => !answers[questionKey(question)])
  if (missing.length > 0) {
    messageType.value = 'fail'
    message.value = `你第${missing.map(({ index }) => index + 1).join('、')}题没有选择答案,请全部选择以后再提交!`
    return
  }
  submitting.value = true
  try {
    const path = await studentApi('/evaluations.jsonapi')
    const body = new URLSearchParams()
    if (clazzId.value) body.set('clazz.id', clazzId.value)
    if (teacherId.value) body.set('teacher.ids', teacherId.value)
    for (const question of questions.value) {
      const key = questionKey(question)
      if (key) body.set(`select${key}`, answers[key])
    }
    if (remark.value) body.set('evaluateResult.remark', remark.value)
    await apiClient.postForm(path, body)
    messageType.value = 'ok'
    message.value = '提交成功'
  } catch (e) {
    messageType.value = 'fail'
    message.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  courseName.value = String(route.query.courseName ?? '')
  teacherNames.value = String(route.query.teacherName ?? '')
  void load()
})
</script>

<style scoped>
.questionnaire-head {
  margin-bottom: 12px;
}
.questionnaire-title {
  margin: 0 0 8px;
  text-align: center;
  font-weight: 600;
  white-space: pre-wrap;
}
.questionnaire-meta {
  color: var(--td-text-color-secondary, #646a73);
  margin-bottom: 8px;
}
.question-table {
  width: 90%;
  margin: 0 auto;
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
.question-content {
  text-align: left;
  padding-left: 8px;
}
.remark-block {
  width: 90%;
  margin: 16px auto 0;
}
.remark-label {
  display: block;
  margin-bottom: 4px;
  font-weight: 600;
}
.submit-message {
  width: 90%;
  margin: 12px auto 0;
  font-size: 13px;
}
.submit-message.ok {
  color: var(--td-success-color, #2ba471);
}
.submit-message.fail {
  color: var(--td-error-color, #d54941);
}
</style>
