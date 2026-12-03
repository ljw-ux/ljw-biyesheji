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

/** Excel 导出：axios 拉 blob（自动带 JWT），由调用方触发浏览器保存，可跟踪成功/失败 */
export function exportExcel(start: string, end: string) {
  return request.get<never, Blob>('/statistics/export', {
    params: { start, end },
    responseType: 'blob',
  })
}
