<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">统计评教结果</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-form :data="form" layout="vertical" style="max-width: 480px" @submit="onSubmit">
        <t-form-item label="学年学期" name="semesterId">
          <t-input v-model="form.semesterId" placeholder="学年学期" clearable style="width: 220px" />
        </t-form-item>
        <t-form-item>
          <t-button theme="primary" type="submit" :loading="submitting">统计评教结果</t-button>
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
const API = '/admin/course-eval-stat/stat-home.jsonapi'

const form = reactive({ semesterId: '' })
const submitting = ref(false)
const submitError = ref('')

async function onSubmit(): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  submitError.value = ''
  try {
    // beangle 后端只解析 query/form 参数，扁平参数名取自 FTL 表单 name
    const body = new URLSearchParams()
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
