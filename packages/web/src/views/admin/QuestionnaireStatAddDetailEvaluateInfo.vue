<template>
  <section class="page">
    <header class="page-head">
      <div><h2>添加评价结果</h2></div>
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
        <t-form-item label="学年度学期:" required-mark>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable />
        </t-form-item>
        <t-form-item label="开课院系:">
          <t-input v-model="form.departmentId" placeholder="院系编号" clearable />
        </t-form-item>
        <t-form-item label="选择课程:" required-mark>
          <t-input v-model="form.taskId" placeholder="教学任务编号" clearable />
        </t-form-item>
        <t-form-item label="选择教师:" required-mark>
          <t-input v-model="form.teacherId" placeholder="教师编号" clearable />
        </t-form-item>
        <t-form-item label="选择问题:" required-mark>
          <t-input v-model="form.questionId" placeholder="问题编号" clearable />
        </t-form-item>
        <t-form-item label="问题分值:" required-mark>
          <t-input v-model="form.score" placeholder="得分" clearable />
        </t-form-item>

        <div v-if="message" class="bui-form-field-wide submit-message" :class="messageType">
          {{ message }}
        </div>

        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">添加</t-button>
        </div>
      </div>
    </t-form>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

const API = '/admin/questionnaire-stat/add-detail-evaluate-info.jsonapi'

const router = useRouter()
const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  semesterId: '',
  departmentId: '',
  taskId: '',
  teacherId: '',
  questionId: '',
  score: '',
})

async function submit(): Promise<void> {
  message.value = ''
  if (!form.semesterId || !form.taskId || !form.teacherId || !form.questionId || !form.score) {
    messageType.value = 'fail'
    message.value = '请填写必填项'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    body.set('semesterId', form.semesterId)
    if (form.departmentId) body.set('evaluateResults.department.id', form.departmentId)
    body.set('taskId', form.taskId)
    body.set('teacherId', form.teacherId)
    body.set('questionId', form.questionId)
    body.set('evaluateResults.score', form.score)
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
