import request from '../utils/request'

/** 运动明细项 */
export interface ExerciseItem {
  name: string
  minutes: number
}

/** 饮食三餐映射 */
export interface DietMap {
  breakfast: string[]
  lunch: string[]
  dinner: string[]
  snack: string[]
}

export interface HealthRecord {
  id?: number
  userId?: number
  recordDate: string
  exerciseMinutes?: number
  sleepHours?: number
  /** 心情 1-5（5 最好） */
  moodLevel?: number
  dietNote?: string
  /** 运动明细：后端存 JSON 字符串，前端解析为数组 */
  exercises?: string | ExerciseItem[]
  /** 饮食三餐：后端存 JSON 字符串，前端解析为对象 */
  diet?: string | DietMap
  /** 心情标签（开心/平静/疲惫/焦虑/低落等） */
  moodTag?: string
  /** 心情备注 */
  moodNote?: string
  /** 就寝时间 "23:30:00" */
  bedTime?: string
  /** 起床时间 "07:00:00" */
  wakeTime?: string
  createdAt?: string
  updatedAt?: string
}

/** 解析后端返回的 exercises JSON 字符串（兼容旧数据 null） */
export function parseExercises(raw?: string | ExerciseItem[] | null): ExerciseItem[] {
  if (!raw) return []
  if (Array.isArray(raw)) return raw
  try {
    const arr = JSON.parse(raw)
    return Array.isArray(arr) ? arr : []
  } catch {
    return []
  }
}

/** 解析后端返回的 diet JSON 字符串（兼容旧数据 null） */
export function parseDiet(raw?: string | DietMap | null): DietMap {
  const empty: DietMap = { breakfast: [], lunch: [], dinner: [], snack: [] }
  if (!raw) return empty
  if (typeof raw === 'object') return { ...empty, ...(raw as DietMap) }
  try {
    const obj = JSON.parse(raw)
    return obj && typeof obj === 'object' ? { ...empty, ...obj } : empty
  } catch {
    return empty
  }
}

/** 运动摘要文本："跑步 30min + 力量训练 40min" */
export function exerciseSummary(raw?: string | ExerciseItem[] | null): string {
  const list = parseExercises(raw)
  if (list.length === 0) return ''
  return list.map((e) => `${e.name} ${e.minutes}min`).join(' + ')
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
