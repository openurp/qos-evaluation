<template>
  <section class="page">
    <header class="page-head">
      <div><h2>统计评教结果</h2></div>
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
      <div class="bui-form-grid bui-form-grid--3 bui-form-grid--compact" style="--bui-form-columns: 3">
        <t-form-item label="学年学期" name="semesterId">
          <t-input v-model="form.semesterId" placeholder="学年学期" clearable />
        </t-form-item>
        <t-form-item label="培养层次" name="educations">
          <t-select v-model="form.educations" multiple placeholder="请选择培养层次" :options="educationOptions" />
        </t-form-item>
        <t-form-item label="所在院系" name="departments">
          <t-select v-model="form.departments" multiple placeholder="请选择所在院系" :options="departmentOptions" />
        </t-form-item>
        <div v-if="submitError" class="bui-form-field-wide empty-tip">{{ submitError }}</div>
        <div class="bui-form-field-wide bui-form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">统计评教结果</t-button>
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
const API = '/admin/depart-eval-stat/stat-home.jsonapi'

const form = reactive({ semesterId: '', educations: [] as string[], departments: [] as string[] })
const educationOptions = ref<{ label: string; value: string }[]>([])
const departmentOptions = ref<{ label: string; value: string }[]>([])
const submitting = ref(false)
const submitError = ref('')

async function loadOptions(): Promise<void> {
  try {
    const doc = await apiClient.get(API)
    const data: any = Array.isArray(doc.data) ? undefined : doc.data
    educationOptions.value = (data?.educations ?? []).map((e: any) => ({
      label: String(e.name ?? e.label ?? e.id),
      value: String(e.id),
    }))
    departmentOptions.value = (data?.departments ?? []).map((d: any) => ({
      label: String(d.name ?? d.label ?? d.id),
      value: String(d.id),
    }))
    if (data?.currentSemesterId && !form.semesterId) {
      form.semesterId = String(data.currentSemesterId)
    }
  } catch {
    // 选项拿不到时保持空白，提交仍可手填学期
  }
}

async function onSubmit(): Promise<void> {
  if (submitting.value) return
  if (form.educations.length === 0) {
    submitError.value = '请选择培养层次'
    return
  }
  if (form.departments.length === 0) {
    submitError.value = '请选择部门'
    return
  }
  submitting.value = true
  submitError.value = ''
  try {
    // beangle 后端只解析 query/form 参数，扁平参数名取自 FTL 表单（departIds/educationIds 隐藏域）
    const body = new URLSearchParams()
    body.set('semester.id', form.semesterId)
    body.set('departIds', form.departments.join(','))
    body.set('educationIds', form.educations.join(','))
    // FTL 脚本向表单追加了拼写为 educatIds 的输入，后端按该名取值，一并带上
    body.set('educatIds', form.educations.join(','))
    await apiClient.postForm(API, body)
    router.back()
  } catch (e) {
    submitError.value = e instanceof Error ? e.message : String(e)
  } finally {
    submitting.value = false
  }
}

void loadOptions()
</script>
