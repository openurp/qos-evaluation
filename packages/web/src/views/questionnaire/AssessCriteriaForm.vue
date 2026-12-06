<template>
  <section class="page">
    <header class="page-head">
      <div><h2>添加/修改评价标准项</h2></div>
      <div class="page-head-actions">
        <t-button variant="outline" @click="addRow">添加</t-button>
        <t-button variant="outline" theme="danger" @click="deleteRow">删除</t-button>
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
      <div class="bui-form-grid bui-form-grid--2 bui-form-grid--compact" style="--bui-form-columns: 2">
        <t-form-item label="名称:" required-mark>
          <t-input v-model="form.name" :maxlength="30" placeholder="评价标准名称" clearable />
        </t-form-item>
        <t-form-item class="bui-form-field-span-2" label="有效期:" required-mark>
          <div class="date-range">
            <t-date-picker v-model="form.beginOn" placeholder="开始日期" clearable />
            <span class="date-sep">~</span>
            <t-date-picker v-model="form.endOn" placeholder="结束日期" clearable />
          </div>
        </t-form-item>

        <t-form-item class="bui-form-field-wide" label="明细:">
          <table class="grade-table">
            <thead>
              <tr>
                <th style="width: 4%"></th>
                <th style="width: 22%">评价名称</th>
                <th style="width: 10%">数值</th>
                <th style="width: 30%">详细说明</th>
                <th style="width: 17%">最小分数(包含)</th>
                <th style="width: 17%">最大分数(不包含)</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(item, index) in grades" :key="index">
                <td>
                  <t-checkbox v-model="item.checked" />
                </td>
                <td><t-input v-model="item.name" :maxlength="20" /></td>
                <td><t-input v-model="item.grade" :maxlength="20" /></td>
                <td><t-input v-model="item.description" :maxlength="200" /></td>
                <td><t-input v-model="item.minScore" :maxlength="5" :disabled="index === 0" /></td>
                <td><t-input v-model="item.maxScore" :maxlength="5" /></td>
              </tr>
            </tbody>
          </table>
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
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/questionnaire/assess-criteria/form.jsonapi'

const route = useRoute()
const router = useRouter()

interface GradeRow {
  id: string
  checked: boolean
  name: string
  grade: string
  description: string
  minScore: string
  maxScore: string
}

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  name: '',
  beginOn: '',
  endOn: '',
})

const grades = reactive<GradeRow[]>([emptyRow()])

function emptyRow(): GradeRow {
  return { id: '', checked: false, name: '', grade: '', description: '', minScore: '', maxScore: '' }
}

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function addRow(): void {
  grades.push(emptyRow())
}

function deleteRow(): void {
  const kept = grades.filter((item) => !item.checked)
  if (kept.length === grades.length) {
    messageType.value = 'fail'
    message.value = '请选择一条'
    return
  }
  grades.splice(0, grades.length, ...kept)
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.name = text(data.name) || form.name
    form.beginOn = text(data.beginOn) || form.beginOn
    form.endOn = text(data.endOn) || form.endOn
    const list: Row[] = Array.isArray(data.grades) ? data.grades : []
    if (list.length > 0) {
      grades.splice(
        0,
        grades.length,
        ...list.map((item) => ({
          id: text(item.id),
          checked: false,
          name: text(item.name),
          grade: text(item.grade),
          description: text(item.description),
          minScore: text(item.minScore),
          maxScore: text(item.maxScore),
        })),
      )
    }
  } catch {
    // 详情不可用时保持空白表单。
  }
}

function validate(): string {
  let error = ''
  grades.forEach((item, index) => {
    if (!item.name.trim()) error += `第${index + 1}行 选项名称没有填写\n`
    if (item.maxScore === '' || !/^\d+\.?\d*$/.test(item.maxScore)) error += `第${index + 1}行 最大值格式不对\n`
    if (item.minScore === '' || !/^\d+\.?\d*$/.test(item.minScore)) error += `第${index + 1}行 最小值格式不对\n`
    if (item.minScore && item.maxScore && Number(item.minScore) >= Number(item.maxScore)) {
      error += `第${index + 1}行的最小分数不能大于最大分数\n`
    }
  })
  for (let i = 1; i < grades.length; i += 1) {
    if (grades[i - 1].maxScore && grades[i].minScore && grades[i - 1].maxScore !== grades[i].minScore) {
      error += `第${i + 1}行的最小分数必须等于第${i}行的最大分数\n`
    }
  }
  return error
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.name.trim() || !form.beginOn) {
    messageType.value = 'fail'
    message.value = '请填写名称与生效日期'
    return
  }
  const error = validate()
  if (error) {
    messageType.value = 'fail'
    message.value = error.trim()
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (form.id) body.set('id', form.id)
    body.set('assessCriteria.name', form.name)
    body.set('assessCriteria.beginOn', form.beginOn)
    if (form.endOn) body.set('assessCriteria.endOn', form.endOn)
    body.set('criteriaItemCount', String(grades.length))
    grades.forEach((item, index) => {
      if (item.id) body.set(`criteriaItem${index}.id`, item.id)
      body.set(`criteriaItem${index}.name`, item.name)
      body.set(`criteriaItem${index}.grade`, item.grade)
      body.set(`criteriaItem${index}.description`, item.description)
      body.set(`criteriaItem${index}.minScore`, item.minScore)
      body.set(`criteriaItem${index}.maxScore`, item.maxScore)
    })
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

function goBack(): void {
  void router.push('/questionnaire/assess-criteria/list')
}

onMounted(() => void load())
</script>

<style scoped>
.date-sep {
  margin: 0 8px;
}
.grade-table {
  width: 100%;
  border-collapse: collapse;
}
.grade-table th,
.grade-table td {
  border: 1px solid var(--td-component-border, #e7eaef);
  padding: 4px 6px;
  text-align: center;
}
.grade-table th {
  background: var(--td-bg-color-container-hover, #f8fafc);
}
.submit-message {
  white-space: pre-line;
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
