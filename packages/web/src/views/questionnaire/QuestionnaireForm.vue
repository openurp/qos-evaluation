<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">添加/修改评教问卷</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="addQuestion">添加问题</t-button>
        <t-button variant="outline" @click="goSearch">选择已有问题</t-button>
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-form label-width="90px" @submit="submit">
        <t-form-item label="问卷描述:" required>
          <t-input
            v-model="form.description"
            :maxlength="80"
            placeholder="问卷描述"
            clearable
            style="width: 420px"
          />
        </t-form-item>
        <t-form-item label="问卷表头:" required>
          <t-textarea
            v-model="form.title"
            :maxlength="300"
            :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="评教时显示在问卷上方，可用回车换行"
            style="width: 500px"
          />
        </t-form-item>
        <t-form-item label="备注:">
          <t-textarea
            v-model="form.remark"
            :maxlength="300"
            :autosize="{ minRows: 2, maxRows: 4 }"
            style="width: 500px"
          />
        </t-form-item>
        <t-form-item label="生效日期:" required>
          <t-date-picker v-model="form.beginOn" placeholder="生效日期" clearable style="width: 170px" />
        </t-form-item>
        <t-form-item label="失效日期:">
          <t-date-picker v-model="form.endOn" placeholder="失效日期" clearable style="width: 170px" />
        </t-form-item>

        <t-form-item label="问题列表:">
          <div class="question-panel">
            <table class="question-table">
              <thead>
                <tr>
                  <th style="width: 6%">序号</th>
                  <th style="width: 14%">问题类型</th>
                  <th style="width: 34%">问题内容</th>
                  <th style="width: 9%">分值</th>
                  <th style="width: 9%">优先级</th>
                  <th style="width: 24%">选项（名称/比重）</th>
                  <th style="width: 8%">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-if="questions.length === 0">
                  <td colspan="7" class="empty-tip">暂无问题，请点击右上角“添加问题”</td>
                </tr>
                <tr v-for="(question, index) in questions" :key="index">
                  <td>{{ index + 1 }}</td>
                  <td>
                    <t-input v-model="question.typeName" :maxlength="20" placeholder="类别" />
                  </td>
                  <td>
                    <t-input v-model="question.contents" :maxlength="200" placeholder="问题内容" />
                  </td>
                  <td>
                    <t-input-number
                      v-model="question.score"
                      :min="0"
                      :max="100"
                      :step="1"
                      style="width: 84px"
                    />
                  </td>
                  <td>
                    <t-input-number
                      v-model="question.priority"
                      :min="1"
                      :max="999"
                      :step="1"
                      style="width: 84px"
                    />
                  </td>
                  <td>
                    <div
                      v-for="(option, optionIndex) in question.options"
                      :key="optionIndex"
                      class="option-line"
                    >
                      <t-input v-model="option.name" :maxlength="20" placeholder="选项名" style="width: 40%" />
                      <t-input
                        v-model="option.proportion"
                        :maxlength="10"
                        placeholder="比重"
                        style="width: 28%; margin-left: 4px"
                      />
                      <t-button
                        variant="text"
                        theme="danger"
                        size="small"
                        @click="removeOption(question, optionIndex)"
                      >
                        删
                      </t-button>
                    </div>
                    <t-button variant="text" size="small" @click="addOption(question)">+ 选项</t-button>
                  </td>
                  <td>
                    <t-button variant="text" theme="danger" size="small" @click="removeQuestion(index)">
                      删除
                    </t-button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </t-form-item>

        <t-form-item label="注意:">
          <span class="notice">
            1.操作完毕，请注意保存<br />
            2.可以不填写问卷表头，问卷表头主要是在学生评教的时候显示在问卷上面给学生看
          </span>
        </t-form-item>

        <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>

        <div class="form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">保存</t-button>
          <t-button variant="outline" @click="reset">重置</t-button>
        </div>
      </t-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getApiUrl } from '@/config'
import { sessionService } from '@/auth'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/questionnaire/questionnaires/form.jsonapi'
/** 复合创建端点：后端用 @body 接收嵌套 questions/options，只能直发 JSON。 */
const SUBMIT_URL = '/api/qos/evaluation/questionnaire/questionnaires.jsonapi'
const PICKED_KEY = 'qos.questionnaire.pickedQuestions'

const route = useRoute()
const router = useRouter()

interface OptionEntry {
  name: string
  proportion: string
}

interface QuestionEntry {
  typeName: string
  contents: string
  score: number
  priority: number
  options: OptionEntry[]
}

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  description: '',
  title: '',
  remark: '',
  beginOn: '',
  endOn: '',
})

const questions = reactive<QuestionEntry[]>([])

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function emptyQuestion(): QuestionEntry {
  return { typeName: '', contents: '', score: 10, priority: questions.length + 1, options: [{ name: '', proportion: '' }] }
}

function addQuestion(): void {
  questions.push(emptyQuestion())
}

function removeQuestion(index: number): void {
  questions.splice(index, 1)
}

function addOption(question: QuestionEntry): void {
  question.options.push({ name: '', proportion: '' })
}

function removeOption(question: QuestionEntry, index: number): void {
  question.options.splice(index, 1)
}

/** 从问题列表页带回的已选问题（sessionStorage 传递，不引入全局 store）。 */
function consumePicked(): QuestionEntry[] {
  try {
    const raw = sessionStorage.getItem(PICKED_KEY)
    if (!raw) return []
    sessionStorage.removeItem(PICKED_KEY)
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function appendPicked(list: QuestionEntry[]): void {
  for (const item of list) {
    questions.push({
      typeName: text(item.typeName),
      contents: text(item.contents),
      score: Number(item.score) || 0,
      priority: Number(item.priority) || questions.length + 1,
      options: Array.isArray(item.options)
        ? item.options.map((option) => ({ name: text(option.name), proportion: text(option.proportion) }))
        : [],
    })
  }
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.description = text(data.description) || form.description
    form.title = text(data.title) || form.title
    form.remark = text(data.remark) || form.remark
    form.beginOn = text(data.beginOn) || form.beginOn
    form.endOn = text(data.endOn) || form.endOn
    const list: Row[] = Array.isArray(data.questions) ? data.questions : []
    appendPicked(
      list.map((item) => ({
        typeName: text(item.indicator?.name ?? item.typeName),
        contents: text(item.contents ?? item.content),
        score: Number(item.score) || 0,
        priority: Number(item.priority) || 1,
        options: Array.isArray(item.optionGroup?.options)
          ? item.optionGroup.options.map((option: any) => ({
              name: text(option.name),
              proportion: text(option.proportion),
            }))
          : [],
      })),
    )
  } catch {
    // 详情不可用时保持空白表单。
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.description.trim() || !form.title.trim() || !form.beginOn) {
    messageType.value = 'fail'
    message.value = '请填写问卷描述、问卷表头与生效日期'
    return
  }
  const usable = questions.filter((question) => question.contents.trim())
  if (usable.length === 0) {
    messageType.value = 'fail'
    message.value = '请选择一些问题'
    return
  }
  submitting.value = true
  try {
    const payload: Record<string, unknown> = {
      description: form.description,
      title: form.title,
      beginOn: form.beginOn,
      questions: usable.map((question) => ({
        contents: question.contents,
        score: Number(question.score) || 0,
        priority: Number(question.priority) || 1,
        options: question.options
          .filter((option) => option.name.trim())
          .map((option) => ({
            name: option.name,
            proportion: Number(option.proportion) || 0,
          })),
      })),
    }
    if (form.id) payload.id = form.id
    if (form.remark) payload.remark = form.remark
    if (form.endOn) payload.endOn = form.endOn

    const response = await fetch(getApiUrl(SUBMIT_URL), {
      method: 'POST',
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/vnd.api+json, application/json',
        ...sessionService.getAuthHeaders('application/json'),
      },
      body: JSON.stringify(payload),
    })
    if (!response.ok) {
      let detail = `HTTP ${response.status}`
      try {
        const body = await response.json()
        detail = body?.errors?.[0]?.detail || body?.message || detail
      } catch {
        // 非 JSON 错误体，保留状态码提示。
      }
      throw new Error(detail)
    }
    messageType.value = 'ok'
    message.value = '保存成功'
  } catch (e) {
    messageType.value = 'fail'
    message.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}

function reset(): void {
  form.description = ''
  form.title = ''
  form.remark = ''
  form.beginOn = ''
  form.endOn = ''
  questions.splice(0, questions.length)
  message.value = ''
}

function goSearch(): void {
  void router.push('/questionnaire/questionnaire/search-question')
}

function goBack(): void {
  void router.push('/questionnaire/questionnaire/list')
}

onMounted(() => {
  appendPicked(consumePicked())
  void load()
})
</script>

<style scoped>
.question-panel {
  width: 100%;
  overflow-x: auto;
}
.question-table {
  width: 100%;
  border-collapse: collapse;
}
.question-table th,
.question-table td {
  border: 1px solid var(--td-component-border, #e7eaef);
  padding: 6px;
  text-align: center;
  vertical-align: top;
}
.question-table th {
  background: #c7dbff;
}
.option-line {
  display: flex;
  align-items: center;
  margin-bottom: 4px;
}
.notice {
  color: var(--td-error-color, #d54941);
  line-height: 20px;
}
.submit-message {
  margin-bottom: 12px;
  font-size: 13px;
}
.submit-message.ok {
  color: var(--td-success-color, #2ba471);
}
.submit-message.fail {
  color: var(--td-error-color, #d54941);
}
</style>
