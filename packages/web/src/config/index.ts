import { createEmsRuntimeConfig, loadEmsRuntimeConfigs } from '@beangle/ems-app'

/** 应用部署前缀（Vite `base`）。 */
export const APP_BASE_PATH = import.meta.env.VITE_APP_BASE || import.meta.env.BASE_URL

/** 业务 API 前缀（SPEC Q2：/api/qos/evaluation，Vite 代理重写到后端根）。 */
export const API_BASE_PATH = '/api/qos/evaluation'

/** 运行时配置接口路径（`openurp-starter-web` 的 `ConfigWS`，plur-seo 路由为 `configs.json`）。 */
export const RUNTIME_CONFIG_PATH = `${API_BASE_PATH}/configs.json`

/**
 * 运行时配置：`configs.json` 的 `ems_base` 会驱动 CAS 地址推导
 * （`createEmsRuntimeConfig` 由 `ems_base` 拼 `/cas`），因此应用侧不再下发 `cas_*`。
 */
export const runtimeConfig = createEmsRuntimeConfig({
  appBasePath: APP_BASE_PATH,
  apiBaseUrl: import.meta.env.VITE_API_BASE || '',
  casBaseUrl: import.meta.env.DEV ? import.meta.env.VITE_CAS_BASE || '' : '',
  casAuthLoginUrl: import.meta.env.VITE_CAS_AUTH_LOGIN_URL || '',
  casLoginUrl: import.meta.env.VITE_CAS_LOGIN_URL || '',
  casLogoutUrl: import.meta.env.VITE_CAS_LOGOUT_URL || '',
})

export async function loadRuntimeConfig(): Promise<void> {
  const configs = await loadEmsRuntimeConfigs({
    appConfigPath: RUNTIME_CONFIG_PATH,
    // 主题由 Wujie 宿主或独立部署自行处理，当前不加载平台主题。
    themeConfigPath: null,
  })
  if (configs.appConfig) runtimeConfig.applyConfig(configs.appConfig)
}

export const getApiUrl = (path: string, urpSid?: string | null): string => runtimeConfig.getApiUrl(path, urpSid)
export const isCrossOriginUrl = (url: string): boolean => runtimeConfig.isCrossOriginUrl(url)
export const getCasAuthLoginUrl = (): string => runtimeConfig.getCasAuthLoginUrl()
export const getCasLoginUrl = (): string => runtimeConfig.getCasLoginUrl()
export const getCasLogoutUrl = (): string => runtimeConfig.getCasLogoutUrl()
