import { defineStore } from 'pinia'
import { ref } from 'vue'
import { listNotifications, markAllRead, markRead, type NotificationItem } from '../api/notification'
import { connectWs, closeWs } from '../utils/websocket'

export const useNotificationStore = defineStore('notification', () => {
  const unread = ref(0)
  const list = ref<NotificationItem[]>([])
  const page = ref(1)
  const hasMore = ref(false)
  const loadingMore = ref(false)

  async function fetchList() {
    const data = await listNotifications(1)
    list.value = data.list || []
    unread.value = data.unread || 0
    page.value = 1
    hasMore.value = !!data.hasMore
  }

  /** 加载下一页并追加到列表 */
  async function loadMore() {
    if (!hasMore.value || loadingMore.value) return
    loadingMore.value = true
    try {
      const next = page.value + 1
      const data = await listNotifications(next)
      list.value.push(...(data.list || []))
      unread.value = data.unread || unread.value
      page.value = next
      hasMore.value = !!data.hasMore
    } finally {
      loadingMore.value = false
    }
  }

  async function initWs(token: string) {
    await fetchList()
    connectWs(token, (msg: any) => {
      if (msg.type === 'unread') {
        // 已读操作后服务器推送的最新未读数，直接覆盖
        unread.value = msg.unread ?? 0
        return
      }
      // 新通知：未读数 +1，插入列表头部（不打断分页）
      unread.value = msg.unread ?? unread.value + 1
      const now = new Date()
      const pad = (x: number) => String(x).padStart(2, '0')
      list.value.unshift({
        id: msg.id,
        userId: 0,
        type: '',
        title: msg.title || '',
        content: msg.content || '',
        source: msg.source || 'system',
        isRead: false,
        createdAt: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`,
      })
    })
  }

  function resetWs() {
    closeWs()
    unread.value = 0
    list.value = []
    page.value = 1
    hasMore.value = false
  }

  /** 标记单条已读：本地更新，避免重置分页 */
  async function read(id: number) {
    await markRead(id)
    const item = list.value.find((n) => n.id === id)
    if (item) item.isRead = true
    unread.value = Math.max(0, unread.value - 1)
  }

  /** 全部已读：本地更新，避免重置分页 */
  async function readAll() {
    await markAllRead()
    list.value.forEach((n) => (n.isRead = true))
    unread.value = 0
  }

  return { unread, list, page, hasMore, loadingMore, fetchList, loadMore, initWs, resetWs, read, readAll }
})
