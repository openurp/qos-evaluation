<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>课程评教结果分析报告</h2>
        </div>
      </header>
      <main class="data-region report-body">
        <div class="report-card">
      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && !loaded" class="empty-tip">暂无数据</div>
      <template v-else>
        <div class="report-header">
          <div class="report-semester">{{ semesterText }}</div>
          <div class="report-title">{{ schoolName }}课程评教结果分析报告</div>
        </div>

        <p class="report-intro">
          尊敬的{{ stat.teacherName }}老师，您好：<br />
          本学期您所授的《{{ stat.courseName }}》(课程序号:{{ stat.crn }})共有 {{ stat.tickets }} 名学生对课程进行了评价，
          通过统计与分析，课程的教学质量评价报告已经生成，如下内容供您参考。
        </p>

        <div class="report-section-title">◇ &nbsp;评价指标及排名&nbsp; ◇</div>
        <div v-if="indicators.length === 0" class="empty-tip">暂无指标数据</div>
        <div v-for="item in indicators" :key="String(item.id)" class="indicator-block">
          <div class="indicator-name">{{ item.name }}表现 | 通过评教统计指标分析：</div>
          <div class="indicator-bar">
            <div class="indicator-bar-track">
              <div class="indicator-bar-fill" :style="{ width: `${item.percent}%` }" />
            </div>
            <span class="indicator-score">{{ item.score.toFixed(2) }}</span>
          </div>
          <div class="indicator-analysis">
            排名：<b>{{ item.rank || '—' }}</b>
            <span v-if="item.grade" class="indicator-grade">{{ item.grade }}</span>
          </div>
        </div>

        <div class="report-section-title">◇ &nbsp;综合档次评价&nbsp; ◇</div>
        <div class="grade-summary">
          根据上述指标，您在同类课程中的综合评价档次为<b>【{{ stat.gradeName || '—' }}】</b><br />
          课程在开课院系的排名：<b>{{ stat.departRank || '—' }}</b><br />
          课程在所属分类中的排名：<b>{{ stat.categoryRank || '—' }}</b>
        </div>
      </template>
        </div>
      </main>
    </section>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { apiClient } from '@/api/client'

type Row = Record<string, any>

const API = '/teacher/course/report.jsonapi'
const route = useRoute()

const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const stat = ref<Row>({})
const indicators = ref<
  { id: string; name: string; score: number; percent: number; rank: string; grade: string }[]
>([])

const text = (value: unknown): string => (value === undefined || value === null ? '' : String(value))

function pick(row: Row, ...paths: string[]): unknown {
  for (const path of paths) {
    let current: any = row
    for (const key of path.split('.')) {
      current = current === undefined || current === null ? undefined : current[key]
    }
    if (current !== undefined && current !== null && current !== '') return current
  }
  return undefined
}

const semesterText = computed(() => {
  const semester = stat.value.semester ?? {}
  const schoolYear = text(semester.schoolYear)
  const name = text(semester.name)
  if (!schoolYear && !name) return ''
  return `${schoolYear}学年 ${name}学期`
})

const schoolName = computed(() => text(pick(stat.value, 'course.project.school.name', 'schoolName')) || '学校')

onMounted(async () => {
  loading.value = true
  error.value = ''
  try {
    const doc = await apiClient.get(API, { query: { id: String(route.query.id ?? '') } })
    const data: any = Array.isArray(doc.data) ? doc.data[0] : doc.data
    if (!data) {
      loaded.value = true
      return
    }
    stat.value = data
    const list: Row[] = data.indicatorStats ?? data.indicators ?? []
    indicators.value = list.map((item: Row) => {
      const score = Number(pick(item, 'score') ?? 0)
      return {
        id: text(item.id ?? pick(item, 'indicator.id')),
        name: text(pick(item, 'indicator.name')) || '指标',
        score: Number.isFinite(score) ? score : 0,
        percent: Math.max(0, Math.min(100, Number.isFinite(score) ? score : 0)),
        rank: text(pick(item, 'categoryRank', 'rank')),
        grade: text(pick(item, 'grade.description', 'grade.name')),
      }
    })
    loaded.value = true
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.report-card {
  max-width: 900px;
  margin: 0 auto;
}
.report-body {
  padding: 18px 20px;
}
.report-header {
  text-align: center;
  margin-bottom: 16px;
}
.report-semester {
  color: var(--td-text-color-secondary, #646a73);
}
.report-title {
  font-size: 18px;
  font-weight: 600;
  margin-top: 4px;
}
.report-intro {
  line-height: 22px;
}
.report-section-title {
  text-align: center;
  font-weight: 600;
  margin: 20px 0 12px;
  color: var(--td-brand-color, #0052d9);
}
.indicator-block {
  border: 1px solid var(--td-component-border, #e7eaef);
  border-radius: 4px;
  padding: 10px 12px;
  margin-bottom: 10px;
}
.indicator-name {
  font-weight: 600;
  margin-bottom: 8px;
}
.indicator-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}
.indicator-bar-track {
  flex: 1;
  height: 14px;
  background: var(--td-bg-color-container-hover, #f3f4f6);
  border-radius: 7px;
  overflow: hidden;
}
.indicator-bar-fill {
  height: 100%;
  background: var(--td-brand-color, #0052d9);
}
.indicator-score {
  min-width: 48px;
  text-align: right;
}
.indicator-analysis {
  margin-top: 6px;
  font-size: 13px;
  color: var(--td-text-color-secondary, #646a73);
}
.indicator-grade {
  margin-left: 10px;
  color: var(--td-success-color, #2ba471);
}
.grade-summary {
  text-align: center;
  line-height: 24px;
}
</style>
