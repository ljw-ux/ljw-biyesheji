import request from '../utils/request'

export interface HealthRecord {
  id?: number
  userId?: number
  recordDate: string
  exerciseMinutes?: number
  sleepHours?: number
  /** 心情 1-5（5 最好） */
  moodLevel?: number
  dietNote?: string
  createdAt?: string
  updatedAt?: string
}

export function checkIn(data: HealthRecord) {
  return request.post<never, HealthRecord>('/health/checkin', data)
}

export function getToday() {
  return request.get<never, { checked: boolean; record: HealthRecord | null }>('/health/today')
}

export function listMonth(month: string) {
  return request.get<never, HealthRecord[]>('/health/month', { params: { month } })
}

export function listRecent(days = 7) {
  return request.get<never, HealthRecord[]>('/health/recent', { params: { days } })
}
