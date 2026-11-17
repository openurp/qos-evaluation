<template>
  <AppShell
    title="教学质量评价"
    subtitle="QoS Evaluation"
    brand-mark="QE"
    nav-section="评教管理"
    :menus="shellMenus"
    :active-path="activePath"
    :user-name="currentUser?.name || ''"
    login-label="登录"
    logout-label="退出登录"
    @login="handleLogin"
    @logout="handleLogout"
  >
    <router-view :key="route.path" />
  </AppShell>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { AppShell } from '@beangle/ems-app/pc'
import { useAuth } from '@/auth'
import { canRoute } from '@/permissions'
import { shellMenus as menuConfig } from '@/menus'

const route = useRoute()
const { currentUser, handleLogin, handleLogout } = useAuth()

/** 按权限过滤可见菜单（权限未加载/加载失败时 fail-open，全部显示）。 */
const shellMenus = computed(() =>
  menuConfig.filter((item) => canRoute(item.path)),
)

const activePath = computed(() => {
  const path = route.path
  // 子路由回退到所属分组菜单（如 /admin/course-eval-stat/xxx → /admin/course-eval-stat）
  const hit = [...shellMenus.value]
    .sort((a, b) => b.path.length - a.path.length)
    .find((m) => path === m.path || path.startsWith(`${m.path}/`))
  return hit?.path || path
})
</script>
