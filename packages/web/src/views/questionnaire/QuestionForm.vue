<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">添加/修改问题信息</h2>
      <div class="page-toolbar-actions">
        <t-button variant="outline" @click="goBack">返回</t-button>
      </div>
    </div>

    <div class="grid-card">
      <t-alert
        v-if="indicatorOptions.length === 0"
        theme="warning"
        message="没有可以使用的问题类别，请先前往问题类别菜单进行维护"
        style="margin-bottom: 12px"
      />

      <t-form label-width="110px" @submit="submit">
        <t-form-item label="内容:" required>
          <t-textarea
            v-model="form.contents"
            :maxlength="200"
            :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="勿包含回车等符号"
            style="width: 500px"
          />
        </t-form-item>
        <t-form-item label="问题类别:" required>
          <t-select
            v-model="form.indicatorId"
            :options="indicatorOptions"
            placeholder="请选择问题类别"
            style="width: 260px"
          />
        </t-form-item>
        <t-form-item label="分值:" required>
          <t-input v-model="form.score" :maxlength="4" placeholder="非负浮点数" style="width: 160px" />
        </t-form-item>
        <t-form-item label="选项组:" required>
          <t-select
            v-model="form.optionGroupId"
            :options="optionGroupOptions"
            placeholder="..."
            clearable
            style="width: 260px"
          />
        </t-form-item>
        <t-form-item label="问题优先级:" required>
          <t-input-number
            v-model="form.priority"
            :min="1"
            :max="999"
            :step="1"
            style="width: 160px"
          />
          <span class="field-comment">越高显示越靠前</span>
        </t-form-item>
        <t-form-item label="是否附加题:" required>
          <t-radio-group v-model="form.addition" :options="additionOptions" />
        </t-form-item>
        <t-form-item label="生效日期:" required>
          <t-date-picker v-model="form.beginOn" placeholder="开始日期" clearable style="width: 160px" />
          <span class="date-sep">~</span>
          <t-date-picker v-model="form.endOn" placeholder="结束日期" clearable style="width: 160px" />
        </t-form-item>
        <t-form-item label="备注:">
          <t-textarea
            v-model="form.remark"
            :maxlength="200"
            :autosize="{ minRows: 3, maxRows: 6 }"
            style="width: 500px"
          />
        </t-form-item>

        <div v-if="message" class="submit-message" :class="messageType">{{ message }}</div>

        <div class="form-actions">
          <t-button theme="primary" type="submit" :loading="submitting">提交</t-button>
          <t-button variant="outline" @click="reset">重置</t-button>
        </div>
      </t-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/questionnaire/question/form.jsonapi'

const route = useRoute()
const router = useRouter()

const submitting = ref(false)
const message = ref('')
const messageType = ref<'ok' | 'fail'>('ok')

const form = reactive({
  id: String(route.query.id ?? ''),
  contents: '',
  indicatorId: '',
  score: '',
  optionGroupId: '',
  priority: 1,
  addition: '1',
  beginOn: '',
  endOn: '',
  remark: '',
})

const additionOptions = [
  { label: '是', value: '1' },
  { label: '否', value: '0' },
]
const indicatorOptions = ref<{ label: string; value: string }[]>([])
const optionGroupOptions = ref<{ label: string; value: string }[]>([])

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function loadOptions(): Promise<void> {
  try {
    const doc = await apiClient.get('/questionnaire/indicator/list.jsonapi', { pageSize: 200 })
    const list: Row[] = Array.isArray(doc.data) ? doc.data : []
    indicatorOptions.value = list.map((item) => ({
      label: text(item.name ?? item.id),
      value: text(item.id),
    }))
  } catch {
    indicatorOptions.value = []
  }
  try {
    const doc = await apiClient.get('/questionnaire/option-group/list.jsonapi', { pageSize: 200 })
    const list: Row[] = Array.isArray(doc.data) ? doc.data : []
    optionGroupOptions.value = list.map((item) => ({
      label: text(item.name ?? item.id),
      value: text(item.id),
    }))
  } catch {
    optionGroupOptions.value = []
  }
}

async function load(): Promise<void> {
  if (!form.id) return
  try {
    const doc = await apiClient.get(API, { query: { id: form.id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    form.contents = text(data.contents ?? data.content) || form.contents
    form.indicatorId = text(data.indicator?.id ?? data.indicatorId) || form.indicatorId
    form.score = text(data.score) || form.score
    form.optionGroupId = text(data.optionGroup?.id ?? data.optionGroupId) || form.optionGroupId
    if (data.priority !== undefined && data.priority !== null) form.priority = Number(data.priority) || 1
    if (data.addition !== undefined && data.addition !== null) {
      form.addition = data.addition === true || String(data.addition) === '1' || String(data.addition) === 'true' ? '1' : '0'
    }
    form.beginOn = text(data.beginOn) || form.beginOn
    form.endOn = text(data.endOn) || form.endOn
    form.remark = text(data.remark) || form.remark
  } catch {
    // 详情不可用时保持空白表单。
  }
}

async function submit(): Promise<void> {
  message.value = ''
  if (!form.contents.trim() || !form.indicatorId || form.score === '' || !form.beginOn) {
    messageType.value = 'fail'
    message.value = '请填写内容、问题类别、分值与生效日期'
    return
  }
  if (!/^\d+(\.\d+)?$/.test(form.score)) {
    messageType.value = 'fail'
    message.value = '问题分值必须为非负浮点数'
    return
  }
  submitting.value = true
  try {
    const body = new URLSearchParams()
    if (form.id) body.set('id', form.id)
    body.set('question.contents', form.contents)
    body.set('question.indicator.id', form.indicatorId)
    body.set('question.score', form.score)
    if (form.optionGroupId) body.set('question.optionGroup.id', form.optionGroupId)
    body.set('question.priority', String(form.priority))
    body.set('question.addition', form.addition)
    body.set('question.beginOn', form.beginOn)
    if (form.endOn) body.set('question.endOn', form.endOn)
    if (form.remark) body.set('question.remark', form.remark)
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

function reset(): void {
  form.contents = ''
  form.indicatorId = ''
  form.score = ''
  form.optionGroupId = ''
  form.priority = 1
  form.addition = '1'
  form.beginOn = ''
  form.endOn = ''
  form.remark = ''
  message.value = ''
}

function goBack(): void {
  void router.push('/questionnaire/question/list')
}

onMounted(() => {
  void loadOptions()
  void load()
})
</script>

<style scoped>
.date-sep {
  margin: 0 8px;
}
.field-comment {
  margin-left: 8px;
  color: var(--td-error-color, #d54941);
  font-size: 13px;
}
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
