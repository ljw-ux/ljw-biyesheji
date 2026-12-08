import request from '../utils/request'

export interface Schedule {
  id: number
  userId: number
  title: string
  description?: string
  startTime: string
  endTime?: string
  remindMinutes: number
  /** 0待开始 1进行中 2完成 3取消 */
  status: number
  createdAt: string
}

export interface ScheduleRequest {
  title: string
  description?: string
  startTime: string
  endTime?: string
  remindMinutes?: number
}

export function listMonth(month: string) {
  return request.get<never, Schedule[]>('/schedule/month', { params: { month } })
}

export function listDay(date: string) {
  return request.get<never, Schedule[]>('/schedule/day', { params: { date } })
}

/** 区间查询（周视图）：含 start 不含 end */
export function listRange(start: string, end: string) {
  return request.get<never, Schedule[]>('/schedule/range', { params: { start, end } })
}

export function createSchedule(data: ScheduleRequest) {
  return request.post<never, Schedule>('/schedule', data)
}

export function updateSchedule(id: number, data: ScheduleRequest) {
  return request.put<never, Schedule>(`/schedule/${id}`, data)
}

export function updateScheduleStatus(id: number, status: number) {
  return request.put(`/schedule/${id}/status`, { status })
}

export function deleteSchedule(id: number) {
  return request.delete(`/schedule/${id}`)
}
