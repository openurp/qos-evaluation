<template>
  <section class="page">
    <header class="page-head">
      <div><h2>初始有效结果</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="router.back()">返回</t-button>
      </div>
    </header>

    <t-form
      class="bui-form-panel bui-form-panel--compact"
      label-align="right"
      label-width="104px"
      required-mark-position="left"
      :data="form"
      @submit="onSubmit"
    >
      <div class="bui-form-grid bui-form-grid--2 bui-form-grid--compact" style="--bui-form-columns: 2">
        <div class="bui-form-section">初始化评教结果</div>
        <t-form-item label="有效值" name="percent" tips="前后各舍去百分比。(1~50之间)">
          <t-input v-model="form.percent" placeholder="有效值" clearable />
        </t-form-item>
        <t-form-item label="学年学期" name="semesterId">
          <t-input v-model="form.semesterId" placeholder="学年学期" clearable />
        </t-form-item>
        <div v-if="submitError" class="bui-form-field-wide empty-tip">{{ submitError }}</div>
        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">开始初始化</t-button>
        </div>
      </div>
    </t-form>
  </section>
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
