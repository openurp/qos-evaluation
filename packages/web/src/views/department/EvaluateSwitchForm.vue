<template>
  <section class="page">
    <header class="page-head">
      <div><h2>评教问卷开关</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="104px"
      required-mark-position="left"
      @submit="submit"
    >
      <div class="bui-form-grid bui-form-grid--3 bui-form-grid--compact" style="--bui-form-columns: 3">
        <t-form-item label="学年学期" required-mark>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable />
        </t-form-item>
        <t-form-item label="问卷描述">
          <t-select
            v-model="form.questionnaireId"
            :options="questionnaireOptions"
            placeholder="请选择问卷"
            clearable
          />
        </t-form-item>
        <t-form-item label="开关状态">
          <t-radio-group
            v-model="form.opened"
            class="bui-form-radio"
            :options="openedOptions"
            theme="button"
            variant="outline"
            size="small"
          />
        </t-form-item>
        <t-form-item class="bui-form-field-wide" label="开放时间" required-mark>
          <div class="date-range">
            <t-date-picker v-model="form.beginOn" placeholder="开始日期" clearable />
            <span class="date-sep">~</span>
            <t-date-picker v-model="form.endOn" placeholder="结束日期" clearable />
          </div>
        </t-form-item>

        <div v-if="message" class="bui-form-field-wide submit-message" :class="messageType">{{ message }}</div>

        <div class="bui-form-field-wide form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">提交</t-button>
        </div>
      </div>
    </t-form>
  </section>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { unwrapMany } from '@beangle/ems-app'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/department/evaluate-switch/form.jsonapi'

const route = useRoute()
const router = useRouter()

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  semesterId: '',
  questionnaireId: '',
  opened: 'true',
  beginOn: '',
  endOn: '',
})

const openedOptions = [
  { label: '开启', value: 'true' },
  { label: '关闭', value: 'false' },
]
const questionnaireOptions = ref<{ label: string; value: string }[]>([])

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function loadQuestionnaires(): Promise<void> {
  try {
    const doc = await apiClient.get('/questionnaire/questionnaires/list.jsonapi', { pageSize: 200 })
    const list: Row[] = unwrapMany(doc.data ?? [])
    questionnaireOptions.value = list.map((item) => ({
      label: text(item.description ?? item.title ?? item.id),
      value: text(item.id),
    }))
  } catch {
    questionnaireOptions.value = []
  }
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.semesterId = text(data.semester?.id ?? data.semesterId) || form.semesterId
    form.questionnaireId = text(data.questionnaire?.id ?? data.questionnaireId) || form.questionnaireId
    if (data.opened !== undefined && data.opened !== null) {
      form.opened = data.opened === true || String(data.opened) === 'true' ? 'true' : 'false'
    }
    form.beginOn = text(data.beginOn) || form.beginOn
    form.endOn = text(data.endOn) || form.endOn
  } catch {
    // 表单详情拿不到时保持空白，可直接填写提交。
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.beginOn || !form.endOn) {
    messageType.value = 'fail'
    message.value = '请填写开始与结束时间'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (form.id) body.set('id', form.id)
    if (form.semesterId) body.set('evaluateSwitch.semester.id', form.semesterId)
    if (form.questionnaireId) body.set('evaluateSwitch.questionnaire.id', form.questionnaireId)
    body.set('evaluateSwitch.opened', form.opened)
    body.set('evaluateSwitch.beginOn', form.beginOn)
    body.set('evaluateSwitch.endOn', form.endOn)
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
  void router.push('/department/evaluate-switch')
}

onMounted(() => {
  void loadQuestionnaires()
  void load()
})
</script>

<style scoped>
.date-sep {
  margin: 0 8px;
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
