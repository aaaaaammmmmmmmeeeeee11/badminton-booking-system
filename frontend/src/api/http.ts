import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

export interface ApiResponse<T> {
  success: boolean
  code: string
  message: string
  data: T
}

export interface PageResponse<T> {
  current: number
  size: number
  total: number
  records: T[]
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 30000,
})

http.interceptors.request.use((config) => {
  const authStore = useAuthStore()
  authStore.restore()
  if (authStore.token) {
    config.headers.Authorization = `Bearer ${authStore.token}`
  }
  return config
})

http.interceptors.response.use(
  (response): any => {
    const body = response.data as ApiResponse<unknown>
    if (!body.success) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body.data
  },
  (error) => {
    if (error.response?.status === 401) {
      const authStore = useAuthStore()
      authStore.clear()
      window.location.href = '/login'
    }

    const message =
      error.response?.data?.message ||
      (error.code === 'ECONNABORTED' || String(error.message || '').includes('timeout')
        ? '请求超时，请稍后重试'
        : error.message) ||
      '网络请求失败'

    ElMessage.error(message)
    return Promise.reject(error)
  },
)

export default http
