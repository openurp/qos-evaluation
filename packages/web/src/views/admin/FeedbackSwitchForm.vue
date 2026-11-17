<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">文字评教开关设置</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-form label-width="200px" @submit="submit">
        <t-form-item label="学年学期:" required>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="教学项目:">
          <t-select
            v-model="form.projectId"
            :options="projectOptions"
            placeholder="..."
            clearable
            style="width: 240px"
          />
        </t-form-item>
        <t-form-item label="教师查询:" required>
          <t-select v-model="form.openedTeacher" :options="switchOptions" style="width: 220px" />
        </t-form-item>
        <t-form-item label="不限时开放学生文字评教:" required>
          <t-select v-model="form.textEvaluateOpened" :options="switchOptions" style="width: 220px" />
        </t-form-item>
        <t-form-item label="开始结束时间:" required>
          <t-date-picker
            v-model="form.beginAt"
            enable-time
            format="YYYY-MM-DD HH:mm"
            placeholder="开始时间"
            style="width: 190px"
            clearable
          />
          <span class="date-sep">~</span>
          <t-date-picker
            v-model="form.endAt"
            enable-time
            format="YYYY-MM-DD HH:mm"
            placeholder="结束时间"
            style="width: 190px"
            clearable
          />
        </t-form-item>

        <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>

        <div class="form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">提交</t-button>
          <t-button variant="outline" @click="reset">重置</t-button>
        </div>
      </t-form>
    </div>
  </div>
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
    message.value = '请填写学年学期与开始结束时间'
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

function reset(): void {
  form.semesterId = ''
  form.projectId = ''
  form.openedTeacher = '1'
  form.textEvaluateOpened = '1'
  form.beginAt = ''
  form.endAt = ''
  message.value = ''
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
