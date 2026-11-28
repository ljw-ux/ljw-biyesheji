import { defineStore } from 'pinia'
import { ref } from 'vue'
import { listNotifications, markAllRead, markRead, type NotificationItem } from '../api/notification'
import { connectWs, closeWs } from '../utils/websocket'

export const useNotificationStore = defineStore('notification', () => {
  const unread = ref(0)
  const list = ref<NotificationItem[]>([])

  async function fetchList() {
    const data = await listNotifications(1)
    list.value = data.list || []
    unread.value = data.unread || 0
  }

  async function initWs(token: string) {
    await fetchList()
    connectWs(token, () => {
      unread.value++
      fetchList().catch(() => {})
    })
  }

  function resetWs() {
    closeWs()
    unread.value = 0
    list.value = []
  }

  async function read(id: number) {
    await markRead(id)
    await fetchList()
  }

  async function readAll() {
    await markAllRead()
    await fetchList()
  }

  return { unread, list, fetchList, initWs, resetWs, read, readAll }
})
