<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">初始有效结果</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <table class="legacy-info-table" style="margin-bottom: 16px">
        <thead>
          <tr>
            <th colspan="2" style="text-align: center">初始化评教结果</th>
          </tr>
        </thead>
      </table>
      <t-form :data="form" layout="vertical" style="max-width: 480px" @submit="onSubmit">
        <t-form-item label="有效值" name="percent">
          <t-input v-model="form.percent" placeholder="有效值" clearable style="width: 220px" />
          <div style="color: #e34d59; font-size: 11px; margin-top: 4px">前后各舍去百分比。(1~50之间)</div>
        </t-form-item>
        <t-form-item label="学年学期" name="semesterId">
          <t-input v-model="form.semesterId" placeholder="学年学期" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item>
          <t-button theme="primary" type="submit" :loading="submitting">开始初始化</t-button>
        </t-form-item>
      </t-form>
      <div v-if="submitError" class="empty-tip">{{ submitError }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

const router = useRouter()
const API = '/admin/course-eval-stat/init-valid-home.jsonapi'

const form = reactive({ percent: '', semesterId: '' })
const submitting = ref(false)
const submitError = ref('')

async function onSubmit(): Promise<void> {
  if (submitting.value) return
  if (form.percent === '') {
    submitError.value = '请输入百分比!'
    return
  }
  submitting.value = true
  submitError.value = ''
  try {
    // beangle 后端只解析 query/form 参数，扁平参数名取自 FTL 表单 name
    const body = new URLSearchParams()
    body.set('percent', form.percent)
    body.set('semester.id', form.semesterId)
    await apiClient.postForm(API, body)
    router.back()
  } catch (e) {
    submitError.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}
</script>
