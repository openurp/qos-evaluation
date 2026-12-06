<template>
  <section class="page">
    <header class="page-head">
      <div><h2>文字评教开关设置</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="160px"
      required-mark-position="left"
      @submit="submit"
    >
      <div class="bui-form-grid bui-form-grid--3 bui-form-grid--compact" style="--bui-form-columns: 3">
        <t-form-item label="学年学期" required-mark>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable />
        </t-form-item>
        <t-form-item label="教学项目">
          <t-select v-model="form.projectId" :options="projectOptions" placeholder="全部" clearable />
        </t-form-item>
        <t-form-item label="教师查询" required-mark>
          <t-radio-group
            v-model="form.openedTeacher"
            class="bui-form-radio"
            :options="switchOptions"
            theme="button"
            variant="outline"
            size="small"
          />
        </t-form-item>
        <t-form-item label="不限时学生文字评教" required-mark>
          <t-radio-group
            v-model="form.textEvaluateOpened"
            class="bui-form-radio"
            :options="switchOptions"
            theme="button"
            variant="outline"
            size="small"
          />
        </t-form-item>
        <t-form-item class="bui-form-field-wide" label="开放时间" required-mark>
          <div class="date-range">
            <t-date-picker
              v-model="form.beginAt"
              enable-time
              format="YYYY-MM-DD HH:mm"
              placeholder="开始时间"
              clearable
            />
            <span class="date-sep">~</span>
            <t-date-picker
              v-model="form.endAt"
              enable-time
              format="YYYY-MM-DD HH:mm"
              placeholder="结束时间"
              clearable
            />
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
import { apiClient } from '@/api/client'

const API = '/admin/feedback-switch/form.jsonapi'

const route = useRoute()
const router = useRouter()

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  semesterId: '',
  projectId: '',
  openedTeacher: '1',
  textEvaluateOpened: '1',
  beginAt: '',
  endAt: '',
})

const switchOptions = [
  { label: '开放', value: '1' },
  { label: '关闭', value: '0' },
]
const projectOptions = ref<{ label: string; value: string }[]>([])

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function loadProjects(): Promise<void> {
  try {
    const doc = await apiClient.get(API, { pageSize: 200 })
    const data: any = doc.data
    const list: any[] = Array.isArray(data)
      ? data
      : Array.isArray((doc as any).projects)
        ? ((doc as any).projects as any[])
        : []
    projectOptions.value = list.map((item) => ({
      label: text(item.name ?? item.title ?? item.id),
      value: text(item.id),
    }))
  } catch {
    projectOptions.value = []
  }
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.semesterId = text(data.semester?.id ?? data.semesterId) || form.semesterId
    form.projectId = text(data.project?.id ?? data.projectId) || form.projectId
    if (data.openedTeacher !== undefined && data.openedTeacher !== null) {
      form.openedTeacher = data.openedTeacher === true || String(data.openedTeacher) === 'true' ? '1' : String(data.openedTeacher)
    }
    if (data.textEvaluateOpened !== undefined && data.textEvaluateOpened !== null) {
      form.textEvaluateOpened =
        data.textEvaluateOpened === true || String(data.textEvaluateOpened) === 'true'
          ? '1'
          : String(data.textEvaluateOpened)
    }
    form.beginAt = text(data.beginAt) || form.beginAt
    form.endAt = text(data.endAt) || form.endAt
  } catch {
    // 详情拿不到时保持空白，可直接填写提交。
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.semesterId || !form.beginAt || !form.endAt) {
    messageType.value = 'fail'
    message.value = '请填写学年学期与开放时间'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (form.id) body.set('feedbackSwitch.id', form.id)
    body.set('feedbackSwitch.semester.id', form.semesterId)
    if (form.projectId) body.set('feedbackSwitch.project.id', form.projectId)
    body.set('feedbackSwitch.openedTeacher', form.openedTeacher)
    body.set('feedbackSwitch.textEvaluateOpened', form.textEvaluateOpened)
    body.set('feedbackSwitch.beginAt', form.beginAt)
    body.set('feedbackSwitch.endAt', form.endAt)
    await apiClient.postForm(API, body)
    messageType.value = 'ok'
    message.value = '提交成功'
    router.back()
  } catch (e) {
    messageType.value = 'fail'
    message.value = e instanceof Error ? e.message : String(e)
    submitting.value = false
  }
}

function goBack(): void {
  void router.back()
}

onMounted(() => {
  void loadProjects()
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
