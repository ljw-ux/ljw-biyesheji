import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useNotificationStore } from '../stores/notification'
import { useUserStore } from '../stores/user'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 60000,
})

// 并发 401 去重：2 秒窗口内只执行一次登出清理与跳转
let loggingOut = false

function handleUnauthorized(msg: string) {
  if (loggingOut) return
  loggingOut = true
  setTimeout(() => (loggingOut = false), 2000)
  // 同步清理 store / WebSocket / 本地 token，避免路由守卫因残留 token 弹回首页
  try {
    useNotificationStore().resetWs()
  } catch {
    /* store 尚未初始化时忽略 */
  }
  try {
    useUserStore().logout()
  } catch {
    /* store 尚未初始化时忽略 */
  }
  ElMessage.error(msg)
  if (router.currentRoute.value.path !== '/login') {
    router.push('/login')
  }
}

// 请求拦截：自动携带 JWT
request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截：统一解包 Result，401 清理登录态并跳转
request.interceptors.response.use(
  (resp) => {
    const body = resp.data
    // Blob（文件下载）：非 JSON 错误时直接返回二进制，JSON 错误体解析后提示
    if (body instanceof Blob) {
      if (body.type.includes('application/json')) {
        return body.text().then((t) => {
          const msg = (() => {
            try {
              return JSON.parse(t)?.msg || '文件下载失败'
            } catch {
              return '文件下载失败'
            }
          })()
          ElMessage.error(msg)
          return Promise.reject(new Error(msg))
        })
      }
      return body
    }
    if (body && body.code !== 0) {
      if (body.code === 401) {
        handleUnauthorized(body.msg || '登录已过期，请重新登录')
        return Promise.reject(new Error(body.msg || '登录已过期'))
      }
      ElMessage.error(body.msg || '请求失败')
      return Promise.reject(new Error(body.msg))
    }
    return body.data
  },
  (err) => {
    if (err.response?.status === 401) {
      handleUnauthorized('登录已过期，请重新登录')
    } else {
      ElMessage.error(err.response?.data?.msg || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default request
