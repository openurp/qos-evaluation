<template>
  <section class="page">
    <header class="page-head">
      <div><h2>更改教师</h2></div>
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
        <t-form-item label="现有教师:">
          <span>{{ currentTeacher || '—' }}</span>
        </t-form-item>
        <t-form-item label="修改教师:" required-mark>
          <div class="input-with-action">
            <t-input v-model="form.teacherCode" placeholder="输入教师工号查询" clearable />
            <t-button variant="outline" @click="searchTeacher">查询</t-button>
          </div>
        </t-form-item>
        <t-form-item label="教师信息:">
          <span>{{ teacherInfo || '请先查询教师' }}</span>
        </t-form-item>

        <div v-if="message" class="bui-form-field-wide submit-message" :class="messageType">
          {{ message }}
        </div>

        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">提交</t-button>
        </div>
      </div>
    </t-form>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

const API = '/admin/questionnaire-stat/modify-teacher.jsonapi'

const route = useRoute()
const router = useRouter()

const id = String(route.query.id ?? '')
const currentTeacher = ref('')
const teacherInfo = ref('')
const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  teacherCode: '',
  teacherId: '',
})

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function load(): Promise<void> {
  if (!id) return
  try {
    const doc = await apiClient.get(API, { query: { id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (data) {
      currentTeacher.value = text(data.teacher?.name ?? data.teacherName)
    }
  } catch {
    // 详情拿不到时保持空白。
  }
}

async function searchTeacher(): Promise<void> {
  message.value = ''
  if (!form.teacherCode) {
    messageType.value = 'fail'
    message.value = '请输入教师工号'
    return
  }
  try {
    const doc = await apiClient.get(API, {
      query: { teacherCode: form.teacherCode, method: 'searchTeacher' },
    })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (data) {
      form.teacherId = text(data.teacherId ?? data.id)
      teacherInfo.value = text(data.teacherInfo ?? data.name) || '查无此人!'
    } else {
      teacherInfo.value = '查无此人!'
    }
  } catch {
    teacherInfo.value = '查无此人!'
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.teacherId) {
    messageType.value = 'fail'
    message.value = '请先查询并选择教师'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (id) body.set('id', id)
    body.set('teacher.id', form.teacherId)
    body.set('teacherCode', form.teacherCode)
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

void load()
</script>

<style scoped>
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
