import { ElNotification } from 'element-plus'
import { ref } from 'vue'

/**
 * 通知 WebSocket：携带 JWT 连接 /ws/notification，断线自动重连
 */
let ws: WebSocket | null = null
let retryTimer: number | null = null
const connected = ref(false)
// 连续重连失败计数：超过上限停止重连，避免 token 失效后的无限重连风暴
let failCount = 0

export function connectWs(token: string, onNotify: (msg: any) => void) {
  closeWs()
  if (!token) return
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  ws = new WebSocket(`${protocol}://${location.host}/ws/notification?token=${encodeURIComponent(token)}`)

  ws.onopen = () => {
    connected.value = true
    failCount = 0
  }
  ws.onmessage = (e) => {
    try {
      const msg = JSON.parse(e.data)
      if (msg.type === 'notify') {
        ElNotification({
          title: msg.source === 'butler' ? '生活管家' : '通知',
          message: `${msg.title}${msg.content ? '：' + msg.content : ''}`,
          type: 'info',
          duration: 4000,
        })
        onNotify(msg)
      } else if (msg.type === 'unread') {
        onNotify(msg)
      }
    } catch {
      /* 忽略非 JSON 消息 */
    }
  }
  ws.onclose = () => {
    connected.value = false
    if (retryTimer) window.clearTimeout(retryTimer)
    // 已登出（本地无 token）或连续失败 5 次则停止重连；重连时取最新 token
    const latest = localStorage.getItem('token')
    if (!latest || failCount >= 5) return
    failCount++
    retryTimer = window.setTimeout(() => connectWs(latest, onNotify), 5000)
  }
  ws.onerror = () => {
    connected.value = false
  }
}

export function closeWs() {
  if (retryTimer) {
    window.clearTimeout(retryTimer)
    retryTimer = null
  }
  if (ws) {
    ws.onclose = null
    ws.close()
    ws = null
  }
  connected.value = false
}

export function isWsConnected() {
  return connected
}
