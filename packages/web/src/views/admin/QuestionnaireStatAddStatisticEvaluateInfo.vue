<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">添加评价结果</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-form label-width="140px" @submit="submit">
        <t-form-item label="学年度学期:" required>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="开课院系:">
          <t-input v-model="form.openPartId" placeholder="院系编号" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="选择课程:" required>
          <t-input v-model="form.taskId" placeholder="教学任务编号" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="选择教师:" required>
          <t-input v-model="form.teacherId" placeholder="教师编号" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="有效票数:" required>
          <t-input v-model="form.validTicket" placeholder="有效票数" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item label="百分制总评:" required>
          <t-input v-model="form.totleEvaluate" placeholder="总评分（不大于100）" clearable style="width: 220px" />
        </t-form-item>

        <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>

        <div class="form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">添加</t-button>
        </div>
      </t-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

const API = '/admin/questionnaire-stat/add-statistic-evaluate-info.jsonapi'

const router = useRouter()
const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  semesterId: '',
  openPartId: '',
  taskId: '',
  teacherId: '',
  validTicket: '0',
  totleEvaluate: '',
})

async function submit(): Promise<void> {
  message.value = ''
  if (!form.semesterId || !form.taskId || !form.teacherId || !form.validTicket || !form.totleEvaluate) {
    messageType.value = 'fail'
    message.value = '请填写必填项'
    return
  }
  const mark = Number(form.totleEvaluate)
  if (Number.isNaN(mark) || mark > 100) {
    messageType.value = 'fail'
    message.value = '百分制不能大于100分'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    body.set('semesterId', form.semesterId)
    if (form.openPartId) body.set('questionnaireStatistic.openPart.id', form.openPartId)
    body.set('taskId', form.taskId)
    body.set('teacherId', form.teacherId)
    body.set('validTicket', form.validTicket)
    body.set('totleEvaluate', form.totleEvaluate)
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
