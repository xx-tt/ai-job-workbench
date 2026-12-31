import axios from 'axios'
import { ElMessage } from 'element-plus'
import { applyGuestQuotaHeader, clearSession, getToken } from '@/utils/auth'
import router from '@/router'

/**
 * 统一 axios 实例
 * baseURL = /api，由 vite.config.ts 代理到 http://localhost:8081 并去掉 /api 前缀
 */
const http = axios.create({
  baseURL: '/api',
  // 扣子工作流单次执行可能要几十秒，模拟面试逐题评分更久，统一放到 300s
  timeout: 300000,
})

http.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

http.interceptors.response.use(
  (response) => {
    // 访客调用 AI 体验接口后，后端通过响应头回传剩余次数，侧栏就地刷新
    applyGuestQuotaHeader(response.headers?.['x-guest-quota-remaining'])
    const body = response.data
    // 后端统一返回 {code,msg,data}
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 0) {
        ElMessage.error(body.msg || '请求失败')
      }
      return body
    }
    return body
  },
  (error) => {
    const status = error?.response?.status
    const url: string = error?.config?.url || ''
    const isAuthEntry =
      url.startsWith('/auth/login') ||
      url.startsWith('/auth/register') ||
      url.startsWith('/auth/demo') ||
      url.startsWith('/auth/email-code') ||
      url.startsWith('/auth/email-login')
    const msg =
      error?.response?.data?.msg ||
      error?.response?.data?.message ||
      (error?.code === 'ECONNABORTED' ? '请求超时，AI 工作流执行较慢，请稍后重试' : '') ||
      error?.message ||
      '网络异常'

    // 未登录 / 令牌过期：清会话并回到登录页（登录页自身发起的登录、注册、一键体验不跳转）
    if (status === 401 && !isAuthEntry) {
      clearSession()
      ElMessage.error('登录已过期，请重新登录')
      const current = router.currentRoute.value
      if (current.name !== 'login') {
        router.replace({ name: 'login', query: { redirect: current.fullPath } })
      }
      return Promise.reject(error)
    }
    ElMessage.error(msg)
    return Promise.reject(error)
  },
)

export default http
