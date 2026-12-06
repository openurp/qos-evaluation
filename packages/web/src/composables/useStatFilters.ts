import { useRoute } from 'vue-router'

const STAT_KEYS = ['semester.id', 'department.id', 'questionnaire.id', 'courseType'] as const

/** 统计页公共筛选：从路由 query 读取上一层传下来的学期/院系/问卷/课程类型。 */
export function useStatFilters() {
  const route = useRoute()

  function textQuery(key: string): string | undefined {
    const value = route.query[key]
    return typeof value === 'string' && value ? value : undefined
  }

  function statQuery(): Record<string, string | undefined> {
    const query: Record<string, string | undefined> = {}
    for (const key of STAT_KEYS) {
      const value = textQuery(key)
      if (value) query[key] = value
    }
    return query
  }

  return { route, textQuery, statQuery }
}
