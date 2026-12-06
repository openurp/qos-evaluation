<template>
  <section class="page">
    <header class="page-head">
      <div><h2>统计评教结果</h2></div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="104px"
      required-mark-position="left"
      @submit="stat"
    >
      <div class="bui-form-grid bui-form-grid--3 bui-form-grid--compact" style="--bui-form-columns: 3">
        <t-form-item label="学年学期:" required-mark>
          <t-input v-model="form.semesterId" placeholder="学期编号" clearable />
        </t-form-item>
        <t-form-item label="培养层次:">
          <t-input v-model="form.educationType" placeholder="培养层次" clearable />
        </t-form-item>
        <t-form-item label="所在院系:">
          <t-input v-model="form.departmentId" placeholder="院系编号" clearable />
        </t-form-item>

        <div v-if="message" class="bui-form-field-wide submit-message" :class="messageType">
          {{ message }}
        </div>

        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">统计</t-button>
        </div>
      </div>
    </t-form>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { apiClient } from '@/api/client'

const API = '/admin/final-teacher-score/stat-home.jsonapi'

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  semesterId: '',
  educationType: '',
  departmentId: '',
})

async function stat(): Promise<void> {
  message.value = ''
  if (!form.semesterId) {
    messageType.value = 'fail'
    message.value = '请填写学年学期'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    body.set('semester.id', form.semesterId)
    if (form.educationType) body.set('educationType.id', form.educationType)
    if (form.departmentId) body.set('department.id', form.departmentId)
    await apiClient.postForm(API, body)
    messageType.value = 'ok'
    message.value = '统计完成'
  } catch (e) {
    messageType.value = 'fail'
    message.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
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
