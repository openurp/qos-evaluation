<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">添加/修改列表</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-form label-width="110px" @submit="submit">
        <t-form-item label="编码:" required>
          <t-input v-model="form.code" :maxlength="5" placeholder="问题类别编码" style="width: 220px" />
        </t-form-item>
        <t-form-item label="名称:" required>
          <t-input v-model="form.name" :maxlength="50" placeholder="问题类别名称" clearable style="width: 320px" />
        </t-form-item>
        <t-form-item label="英文名:">
          <t-input v-model="form.enName" :maxlength="40" clearable style="width: 320px" />
        </t-form-item>
        <t-form-item label="生效日期:" required>
          <t-date-picker v-model="form.beginOn" placeholder="开始日期" clearable style="width: 160px" />
          <span class="date-sep">~</span>
          <t-date-picker v-model="form.endOn" placeholder="结束日期" clearable style="width: 160px" />
        </t-form-item>
        <t-form-item label="备注:">
          <t-textarea
            v-model="form.remark"
            :maxlength="200"
            :autosize="{ minRows: 3, maxRows: 6 }"
            style="width: 500px"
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

const API = '/questionnaire/indicator/form.jsonapi'

const route = useRoute()
const router = useRouter()

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  code: '',
  name: '',
  enName: '',
  beginOn: '',
  endOn: '',
  remark: '',
})

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.code = text(data.code) || form.code
    form.name = text(data.name) || form.name
    form.enName = text(data.enName) || form.enName
    form.beginOn = text(data.beginOn) || form.beginOn
    form.endOn = text(data.endOn) || form.endOn
    form.remark = text(data.remark) || form.remark
  } catch {
    // 详情不可用时保持空白表单。
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.code.trim() || !form.name.trim() || !form.beginOn) {
    messageType.value = 'fail'
    message.value = '请填写编码、名称与生效日期'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (form.id) body.set('id', form.id)
    body.set('indicator.code', form.code)
    body.set('indicator.name', form.name)
    if (form.enName) body.set('indicator.enName', form.enName)
    body.set('indicator.beginOn', form.beginOn)
    if (form.endOn) body.set('indicator.endOn', form.endOn)
    if (form.remark) body.set('indicator.remark', form.remark)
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

function reset(): void {
  form.code = ''
  form.name = ''
  form.enName = ''
  form.beginOn = ''
  form.endOn = ''
  form.remark = ''
  message.value = ''
}

function goBack(): void {
  void router.push('/questionnaire/indicator/list')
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
