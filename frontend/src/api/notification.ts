import request from '../utils/request'

export interface NotificationItem {
  id: number
  userId: number
  type: string
  title: string
  content?: string
  source: string
  isRead: boolean
  createdAt: string
}

export function listNotifications(page = 1) {
  return request.get<never, { list: NotificationItem[]; unread: number; hasMore?: boolean }>('/notifications', { params: { page } })
}

export function unreadCount() {
  return request.get<never, number>('/notifications/unread')
}

export function markRead(id: number) {
  return request.post(`/notifications/${id}/read`)
}

export function markAllRead() {
  return request.post('/notifications/read-all')
}
