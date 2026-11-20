<template>
  <div class="qos-home">
    <h2>教学质量评价</h2>
    <p>请从左侧菜单选择功能。</p>
    <ul v-if="links.length">
      <li v-for="l in links" :key="l.path">
        <router-link :to="l.path">{{ l.title }}</router-link>
      </li>
    </ul>
    <p v-else class="hint">当前账号暂无可用功能授权，请联系管理员。</p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { canRoute } from '@/permissions'
import { shellMenus } from '@/menus'

/** 首页只展示已授权的分组入口，避免空壳死循环。 */
const links = computed(() => shellMenus.filter((m) => canRoute(m.path)))
</script>

<style scoped>
.qos-home {
  padding: 24px;
}
.hint {
  color: var(--td-text-color-placeholder, #999);
}
</style>
