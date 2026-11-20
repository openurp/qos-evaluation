import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import Components from 'unplugin-vue-components/vite'
import { TDesignResolver } from 'unplugin-vue-components/resolvers'

export default defineConfig(({ mode }) => {
  const repoRoot = fileURLToPath(new URL('../..', import.meta.url))
  const rootEnv = loadEnv(mode, repoRoot, '')
  const localEnv = loadEnv(mode, process.cwd(), '')
  const env = { ...rootEnv, ...localEnv }
  const proxyTarget = env.VITE_API_PROXY_TARGET || 'http://127.0.0.1:8081'
  // 后端若带 context（如 --path=/api/qos/evaluation，8180），须保留完整 /api/... 前缀；
  // 旧 8081 无 context 时仍默认剥前缀。
  const keepApiPath =
    env.VITE_PROXY_KEEP_PATH === '1' || /\/api\/qos\/evaluation\/?$/.test(proxyTarget)

  return {
    plugins: [
      vue(),
      // TDesign 组件按需引入（模板里的 <t-*> 自动解析），JS 产物只含实际用到的组件。
      Components({
        resolvers: [TDesignResolver({ library: 'vue-next' })],
      }),
    ],
    envDir: repoRoot,
    base: env.VITE_APP_BASE || '/qos/evaluation/',
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
      // sdk-vue 自带一份 vue/tdesign 依赖，去重到本包避免出现两份运行时
      dedupe: ['vue', 'vue-router', 'tdesign-vue-next', 'tdesign-icons-vue-next'],
    },
    server: {
      proxy: {
        '/api': {
          target: proxyTarget,
          changeOrigin: true,
          ...(keepApiPath
            ? {}
            : { rewrite: (path: string) => path.replace(/^\/api\/qos\/evaluation/, '') }),
          configure: (proxy) => {
            proxy.on('proxyReq', (proxyReq) => {
              proxyReq.removeHeader('origin')
            })
          },
        },
        '/cas': {
          // CAS 在平台侧（ems_base），不跟业务后端 context
          target: env.VITE_CAS_PROXY_TARGET || 'http://localhost',
          changeOrigin: true,
        },
      },
    },
    build: {
      chunkSizeWarningLimit: 1400,
    },
  }
})
