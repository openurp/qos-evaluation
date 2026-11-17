<template>
  <div class="page-container">
    <div class="page-toolbar">
      <h2 class="page-title">问卷配置</h2>
    </div>

    <div class="grid-card">
      <t-tabs v-model="activeTab" @change="onTabChange">
        <t-tab-panel v-for="tab in tabs" :key="tab.value" :value="tab.value" :label="tab.label" />
      </t-tabs>
      <div class="config-hint">
        选择上方页签进入对应配置：问卷信息 / 问题信息 / 问题类别 / 选项组 / 评价标准。
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()

const tabs = [
  { label: '问卷信息', value: 'questionnaire', path: '/questionnaire/questionnaire/list' },
  { label: '问题信息', value: 'question', path: '/questionnaire/question/list' },
  { label: '问题类别', value: 'indicator', path: '/questionnaire/indicator/list' },
  { label: '选项组', value: 'optionGroup', path: '/questionnaire/option-group/list' },
  { label: '评价标准', value: 'assessCriteria', path: '/questionnaire/assess-criteria/list' },
]

const activeTab = ref('questionnaire')

function onTabChange(value: string | number): void {
  const hit = tabs.find((tab) => tab.value === value)
  if (hit) void router.push(hit.path)
}
</script>

<style scoped>
.config-hint {
  padding: 16px 4px;
  color: var(--td-text-color-placeholder, #8a919f);
  font-size: 13px;
}
</style>
