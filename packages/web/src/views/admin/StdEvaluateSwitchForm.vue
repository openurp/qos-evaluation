<template>
  <section class="page">
    <header class="page-head">
      <div><h2>学生问卷评教开关信息</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="140px"
      required-mark-position="left"
      @submit="submit"
    >
      <div class="bui-form-grid bui-form-grid--2 bui-form-grid--compact" style="--bui-form-columns: 2">
        <t-form-item label="学年学期" required-mark>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable />
        </t-form-item>
        <t-form-item label="开放状态" required-mark>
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

const API = '/admin/std-evaluate-switch/form.jsonapi'

const route = useRoute()
const router = useRouter()

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  projectId: '',
  semesterId: '',
  opened: '1',
  beginAt: '',
  endAt: '',
})

const openedOptions = [
  { label: '开放', value: '1' },
  { label: '关闭', value: '0' },
]

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.semesterId = text(data.semester?.id ?? data.semesterId) || form.semesterId
    form.projectId = text(data.project?.id ?? data.projectId) || form.projectId
    if (data.opened !== undefined && data.opened !== null) {
      form.opened = data.opened === true || String(data.opened) === 'true' ? '1' : String(data.opened)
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
    if (form.id) body.set('stdEvaluateSwitch.id', form.id)
    body.set('stdEvaluateSwitch.semester.id', form.semesterId)
    if (form.projectId) body.set('stdEvaluateSwitch.project.id', form.projectId)
    body.set('stdEvaluateSwitch.opened', form.opened)
    body.set('stdEvaluateSwitch.beginAt', form.beginAt)
    body.set('stdEvaluateSwitch.endAt', form.endAt)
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

onMounted(() => void load())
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
