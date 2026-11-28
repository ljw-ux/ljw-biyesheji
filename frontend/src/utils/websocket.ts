import { ElNotification } from 'element-plus'
import { ref } from 'vue'

/**
 * 通知 WebSocket：携带 JWT 连接 /ws/notification，断线自动重连
 */
let ws: WebSocket | null = null
let retryTimer: number | null = null
const connected = ref(false)

export function connectWs(token: string, onNotify: (msg: any) => void) {
  closeWs()
  if (!token) return
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  ws = new WebSocket(`${protocol}://${location.host}/ws/notification?token=${encodeURIComponent(token)}`)

  ws.onopen = () => {
    connected.value = true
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
    // 断线重连：5 秒后
    if (retryTimer) window.clearTimeout(retryTimer)
    retryTimer = window.setTimeout(() => connectWs(token, onNotify), 5000)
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
