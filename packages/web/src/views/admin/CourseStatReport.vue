<template>
  <section class="page">
    <section class="data-panel">
      <header class="data-header">
        <div class="data-title">
          <h2>课程评教结果分析报告</h2>
        </div>
        <div class="data-header-tools">
          <t-button variant="outline" @click="router.back()">返回</t-button>
        </div>
      </header>
      <main class="data-region report-body">
      <div class="legacy-title" style="text-align: center; font-size: 16pt; line-height: 1.6">
        {{ pick(detail, 'semester', 'schoolYear') }}学年 {{ pick(detail, 'semester', 'name') }}学期<br />
        {{ pick(detail, 'course', 'project', 'school', 'name') }}课程评教结果分析报告
      </div>

      <p style="line-height: 1.8; padding: 0 10px">
        尊敬的{{ pick(detail, 'teacher', 'name') }}老师，您好：<br />
        本学期您所授的《{{ pick(detail, 'course', 'name') }}》(课程序号:{{
          pick(detail, 'crn')
        }})共有 {{ pick(detail, 'tickets') }} 名学生对课程进行了评价，通过统计与分析，课程的教学质量评价报告已经生成，如下内容供您参考。
      </p>

      <div class="legacy-title" style="text-align: center">◇ &nbsp;评价指标及排名&nbsp; ◇</div>

      <div v-for="(row, i) in indicatorRows" :key="i" style="padding: 6px 10px; line-height: 1.8">
        <div><strong>{{ text(row['indicatorName']) }}表现</strong> | 通过评教统计指标分析：</div>
        <div>
          {{ text(row['indicatorDescription']) }} —— 得分：<strong>{{ text(row['score']) }}</strong>
          排名：<strong>{{ text(row['categoryRank']) }}</strong>
          {{ text(row['gradeDescription']) }}
        </div>
      </div>

      <div v-if="error" class="empty-tip">{{ error }}</div>
      <div v-else-if="!loading && rows.length === 0" class="empty-tip">暂无数据</div>

      <template v-if="rows.length > 0">
        <div class="legacy-title" style="text-align: center">◇ &nbsp;综合档次评价&nbsp; ◇</div>
        <div style="padding: 6px 10px; line-height: 1.8">
          根据上述指标，您在同类课程中的综合评价档次为【{{ pick(detail, 'grade', 'name') }}】<br />
          课程在开课院系的排名：<strong>{{ pick(detail, 'departRank') }}</strong><br />
          课程在所属{{ pick(detail, 'category', 'name') }}中的排名：<strong>{{ pick(detail, 'categoryRank') }}</strong>
        </div>
      </template>
      </main>
    </section>
  </section>
</template>

<style scoped>
.report-body {
  padding: 18px 20px;
}
</style>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useListPath } from '@/composables/useList'

const router = useRouter()
const route = useRoute()
// data[0] 是概要，其后为指标行
const { rows, loading, error, reload } = useListPath('/admin/course-stat/report.jsonapi', {
  id: String(route.query.id ?? ''),
})

const detail = computed(() => rows.value[0] ?? {})
const indicatorRows = computed(() => rows.value.slice(1))

function pick(source: unknown, ...keys: string[]): string {
  let current: unknown = source
  for (const key of keys) {
    if (current == null || typeof current !== 'object') return '-'
    current = (current as Record<string, unknown>)[key]
  }
  return current == null || current === '' ? '-' : String(current)
}

function text(value: unknown): string {
  return value == null ? '' : String(value)
}

onMounted(() => void reload())
</script>
