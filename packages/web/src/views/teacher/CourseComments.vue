<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>学生反馈</h2>
        </div>
      </header>
      <main class="data-region report-body">
        <div class="comment-head">
          <strong>{{ crn }}</strong>&nbsp; {{ courseName }}&nbsp; {{ teacherName }}
        </div>
        <div v-if="error" class="empty-tip">{{ error }}</div>
        <div v-else-if="!loading && comments.length === 0" class="empty-tip">暂无数据</div>
        <ul v-else class="comment-list">
          <li v-for="(comment, index) in comments" :key="String(comment.id ?? index)">
            <span class="comment-index">{{ index + 1 }}</span>
            <span class="comment-content">{{ contentOf(comment) }}</span>
            <small class="comment-time">{{ timeOf(comment) }}</small>
          </li>
        </ul>
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/teacher/course/comments.jsonapi'

const route = useRoute()
const crn = ref(String(route.query.crn ?? ''))
const courseName = ref(String(route.query.courseName ?? ''))
const teacherName = ref(String(route.query.teacherName ?? ''))
const comments = ref<Row[]>([])
const loading = ref(false)
const error = ref('')

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function contentOf(comment: Row): string {
  return text(comment.contents ?? comment.content ?? comment.comment)
}

function timeOf(comment: Row): string {
  return text(comment.updatedAt ?? comment.createdAt ?? comment.evaluateAt)
}

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const doc = await apiClient.get(API, {
      query: { id: String(route.query.id ?? route.query.statId ?? ''), statId: String(route.query.statId ?? route.query.id ?? '') },
    })
    const data: any = doc.data
    if (Array.isArray(data)) {
      if (data.length === 1 && Array.isArray(data[0]?.comments)) {
        const source = data[0]
        comments.value = source.comments
        crn.value = crn.value || text(source.crn ?? source.stat?.crn)
        courseName.value = courseName.value || text(source.course?.name ?? source.stat?.course?.name)
        teacherName.value = teacherName.value || text(source.teacher?.name ?? source.stat?.teacher?.name)
      } else {
        comments.value = data
      }
    } else if (data && Array.isArray(data.comments)) {
      comments.value = data.comments
      crn.value = crn.value || text(data.crn)
      courseName.value = courseName.value || text(data.course?.name)
      teacherName.value = teacherName.value || text(data.teacher?.name)
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
    comments.value = []
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.comment-head {
  margin-bottom: 12px;
  font-size: 15px;
}
.report-body {
  padding: 16px 18px;
}
.comment-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.comment-list li {
  display: flex;
  gap: 10px;
  align-items: baseline;
  padding: 8px 4px;
  border-bottom: 1px dashed var(--td-component-border, #e7eaef);
}
.comment-index {
  color: var(--td-text-color-placeholder, #8a919f);
  min-width: 24px;
}
.comment-content {
  flex: 1;
}
.comment-time {
  color: var(--td-text-color-placeholder, #8a919f);
}
</style>
