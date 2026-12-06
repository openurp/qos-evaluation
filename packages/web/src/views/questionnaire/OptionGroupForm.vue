<template>
  <section class="page">
    <header class="page-head">
      <div><h2>添加/修改选项组</h2></div>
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
          <t-input v-model="form.name" :maxlength="30" placeholder="选项组名称" clearable />
        </t-form-item>

        <t-form-item class="bui-form-field-wide" label="选项:">
          <table class="option-table">
            <thead>
              <tr>
                <th style="width: 6%"></th>
                <th style="width: 47%">选项名</th>
                <th style="width: 47%">所占比重</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(item, index) in options" :key="index">
                <td>
                  <t-checkbox v-model="item.checked" />
                </td>
                <td><t-input v-model="item.name" :maxlength="20" /></td>
                <td><t-input v-model="item.proportion" :maxlength="10" placeholder="0~1 之间的小数" /></td>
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

const API = '/questionnaire/option-group/form.jsonapi'

const route = useRoute()
const router = useRouter()

interface OptionRow {
  id: string
  checked: boolean
  name: string
  proportion: string
}

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({ id: String(route.query.id ?? ''), name: '' })
const options = reactive<OptionRow[]>([emptyRow()])

function emptyRow(): OptionRow {
  return { id: '', checked: false, name: '', proportion: '' }
}

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function addRow(): void {
  options.push(emptyRow())
}

function deleteRow(): void {
  const kept = options.filter((item) => !item.checked)
  if (kept.length === options.length) {
    messageType.value = 'fail'
    message.value = '请选择一条'
    return
  }
  options.splice(0, options.length, ...kept)
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.name = text(data.name) || form.name
    const list: Row[] = Array.isArray(data.options) ? data.options : []
    if (list.length > 0) {
      options.splice(
        0,
        options.length,
        ...list.map((item) => ({
          id: text(item.id),
          checked: false,
          name: text(item.name),
          proportion: text(item.proportion),
        })),
      )
    }
  } catch {
    // 详情不可用时保持空白表单。
  }
}

function validate(): string {
  let error = ''
  options.forEach((item, index) => {
    if (!item.name.trim()) error += `第${index + 1}行 选项名称没有填写\n`
    if (!/^\d+\.?\d*$/.test(item.proportion)) error += `第${index + 1}行 比重格式不对\n`
    else if (Number(item.proportion) > 1) error += `第${index + 1}行 比重太大,不能大于1\n`
  })
  return error
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.name.trim()) {
    messageType.value = 'fail'
    message.value = '请填写名称'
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
    body.set('optionGroup.name', form.name)
    body.set('optionCount', String(options.length))
    options.forEach((item, index) => {
      if (item.id) body.set(`option${index}.id`, item.id)
      body.set(`option${index}.name`, item.name)
      body.set(`option${index}.proportion`, item.proportion)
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
  void router.push('/questionnaire/option-group/list')
}

onMounted(() => void load())
</script>

<style scoped>
.option-table {
  width: 100%;
  border-collapse: collapse;
}
.option-table th,
.option-table td {
  border: 1px solid var(--td-component-border, #e7eaef);
  padding: 4px 6px;
  text-align: center;
}
.option-table th {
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
