<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>评教开关信息</h2>
        </div>
        <div class="data-header-tools">
          <t-button variant="outline" @click="goBack">返回</t-button>
        </div>
      </header>
      <main class="data-region report-body">
      <t-descriptions :column="2" size="small" bordered>
        <t-descriptions-item label="学年学期">{{ info.semesterId || '—' }}</t-descriptions-item>
        <t-descriptions-item label="是否开放">{{ info.openedText || '—' }}</t-descriptions-item>
        <t-descriptions-item label="开始时间">{{ info.beginAt || '—' }}</t-descriptions-item>
        <t-descriptions-item label="结束时间">{{ info.endAt || '—' }}</t-descriptions-item>
      </t-descriptions>
      <div v-if="error" class="empty-tip">{{ error }}</div>
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { apiClient } from '@/api/client'

const API = '/admin/std-evaluate-switch/info.jsonapi'

const route = useRoute()
const router = useRouter()

const error = ref('')
const info = reactive({
  semesterId: '',
  openedText: '',
  beginAt: '',
  endAt: '',
})

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

async function load(): Promise<void> {
  const id = String(route.query.id ?? '')
  if (!id) return
  try {
    const doc = await apiClient.get(API, { query: { id } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) return
    info.semesterId = text(data.semester?.code ?? data.semester?.id ?? data.semesterId)
    if (data.opened !== undefined && data.opened !== null) {
      const opened = data.opened === true || String(data.opened) === 'true' || String(data.opened) === '1'
      info.openedText = opened ? '开放' : '关闭'
    }
    info.beginAt = text(data.beginAt)
    info.endAt = text(data.endAt)
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  }
}

function goBack(): void {
  void router.back()
}

void load()
</script>

<style scoped>
.report-body {
  padding: 16px 18px;
}
</style>
