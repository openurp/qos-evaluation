<template>
  <section class="page">
    <header class="page-head">
      <div><h2>{{ title }}</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="120px"
      required-mark-position="left"
      @submit="submit"
    >
      <div class="bui-form-grid bui-form-grid--3 bui-form-grid--compact" style="--bui-form-columns: 3">
        <t-form-item label="课程名称:">
          <span>{{ courseName || '—' }}</span>
        </t-form-item>
        <t-form-item label="教师姓名:">
          <span>{{ teacherName || '—' }}</span>
        </t-form-item>
        <t-form-item label="评价对象:" required-mark>
          <t-radio-group
            v-model="evaluateByTeacher"
            class="bui-form-radio"
            :options="targetOptions"
            theme="button"
            variant="outline"
            size="small"
          />
        </t-form-item>
        <t-form-item class="bui-form-field-wide" label="授课意见(200字):" required-mark>
          <t-textarea
            v-model="opinion"
            :maxlength="200"
            :autosize="{ minRows: 4, maxRows: 6 }"
            placeholder="请填写授课意见，不超过200字"
          />
        </t-form-item>

        <t-form-item v-if="histories.length > 0" class="bui-form-field-wide" label="历史意见:">
          <ul class="history-list">
            <li v-for="(item, index) in histories" :key="index">
              {{ item.content }}
              <small class="history-time">{{ item.evaluateAt }}</small>
            </li>
          </ul>
        </t-form-item>

        <div v-if="message" class="bui-form-field-wide submit-message" :class="messageType">
          {{ message }}
        </div>

        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">保存</t-button>
        </div>
      </div>
    </t-form>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'
import { studentApi } from '@/api/student'

type Row = Record<string, any>

const route = useRoute()
const router = useRouter()

const state = computed(() => String(route.query.state ?? 'evaluate'))
const title = computed(() => `${state.value === 'update' ? '修改' : '添加'}文字评估`)

const courseName = ref(String(route.query.courseName ?? ''))
const teacherName = ref(String(route.query.teacherName ?? ''))
const evaluateByTeacher = ref<'1' | '0'>('1')
const opinion = ref('')
const histories = ref<{ content: string; evaluateAt: string }[]>([])
const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const targetOptions = [
  { label: '教师', value: '1' },
  { label: '课程', value: '0' },
]

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

/** 从路由 evaluateId（clazzId,teacherId）拆出提交需要的两个 id。 */
const clazzId = computed(() => String(route.query.evaluateId ?? '').split(',')[0] ?? '')
const teacherId = computed(() => String(route.query.evaluateId ?? '').split(',')[1] ?? '')

async function load(): Promise<void> {
  try {
    const path = await studentApi('/feedbacks/load-text-evaluate.jsonapi')
    const doc = await apiClient.get(path, { query: { evaluateId: String(route.query.evaluateId ?? '') } })
    const data: any = doc.data
    const source: Row = Array.isArray(data) ? (data[0] ?? {}) : (data ?? {})
    if (!courseName.value) courseName.value = text(source.clazz?.course?.name ?? source.courseName)
    if (!teacherName.value) teacherName.value = text(source.teacher?.user?.name ?? source.teacher?.name ?? source.teacherName)
    if (source.evaluateByTeacher !== undefined && source.evaluateByTeacher !== null) {
      evaluateByTeacher.value = source.evaluateByTeacher === true || String(source.evaluateByTeacher) === '1' ? '1' : '0'
    }
    const list = source.textEvaluations ?? source.histories ?? []
    if (Array.isArray(list)) {
      histories.value = list.map((item: any) => ({
        content: text(item?.content ?? item?.contents),
        evaluateAt: text(item?.evaluateAt ?? item?.createdAt),
      }))
    }
  } catch {
    // 详情接口不可用时保持空态，不阻断填写。
    histories.value = []
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!opinion.value.trim()) {
    messageType.value = 'fail'
    message.value = '你的意见还没有填写!'
    return
  }
  if (opinion.value.length > 200) {
    messageType.value = 'fail'
    message.value = '你的意见部分字数过多,请缩减后提交!'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    body.set('evaluateByTeacher', evaluateByTeacher.value)
    body.set('textOpinion', opinion.value)
    if (clazzId.value) body.set('clazz.id', clazzId.value)
    if (teacherId.value) body.set('teacherId', teacherId.value)
    const path = await studentApi('/feedbacks/load-text-evaluate.jsonapi')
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

function goBack(): void {
  void router.push('/student/feedback')
}

onMounted(() => void load())
</script>

<style scoped>
.history-list {
  margin: 0;
  padding-left: 18px;
}
.history-list li {
  line-height: 22px;
}
.history-time {
  color: var(--td-text-color-placeholder, #8a919f);
  margin-left: 8px;
}
.submit-message {
  margin: 0 0 12px;
  font-size: 13px;
}
.submit-message.ok {
  color: var(--td-success-color, #2ba471);
}
.submit-message.fail {
  color: var(--td-error-color, #d54941);
}
</style>
