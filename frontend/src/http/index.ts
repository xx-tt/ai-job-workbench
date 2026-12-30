import axios from 'axios'
import { ElMessage } from 'element-plus'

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
    return config
  },
  (error) => Promise.reject(error),
)

http.interceptors.response.use(
  (response) => {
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
    const msg =
      error?.response?.data?.msg ||
      error?.response?.data?.message ||
      (error?.code === 'ECONNABORTED' ? '请求超时，AI 工作流执行较慢，请稍后重试' : '') ||
      error?.message ||
      '网络异常'
    ElMessage.error(msg)
    return Promise.reject(error)
  },
)

export default http
