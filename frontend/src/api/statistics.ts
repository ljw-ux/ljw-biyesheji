import request from '../utils/request'

export interface OverviewStats {
  income: number
  expense: number
  checkinDays: number
  diaryCount: number
  scheduleCount: number
  todoTotal: number
  todoDone: number
}

export interface TrendPoint {
  month: string
  income: number
  expense: number
}

export interface CategoryPoint {
  name: string
  total: number
}

export interface SlotPoint {
  slot: string
  count: number
}

export interface CheckinRatePoint {
  month: string
  days: number
  totalDays: number
  rate: number
}

export interface StatisticsSummary {
  overview: OverviewStats
  expenseTrend: TrendPoint[]
  category: CategoryPoint[]
  scheduleDist: SlotPoint[]
  checkinRate: CheckinRatePoint[]
}

export function getSummary(start: string, end: string) {
  return request.get<never, StatisticsSummary>('/statistics/summary', { params: { start, end } })
}

/** Excel 导出：浏览器直下，走 query token 兜底鉴权 */
export function exportUrl(start: string, end: string, token: string) {
  return `/api/statistics/export?token=${encodeURIComponent(token)}&start=${start}&end=${end}`
}
