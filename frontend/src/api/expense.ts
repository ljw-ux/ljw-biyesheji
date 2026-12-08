import request from '../utils/request'

export interface ExpenseCategory {
  id: number
  userId: number
  name: string
  sort: number
}

export interface ExpenseRecord {
  id: number
  userId: number
  /** 1收入 2支出 */
  type: number
  amount: number
  categoryId?: number
  note?: string
  recordDate: string
  createdAt: string
}

export interface Budget {
  id?: number
  userId: number
  month: string
  totalAmount: number
  categoryJson?: string
}

export interface CategorySummary {
  categoryId: number
  name: string
  spent: number
  budget: number
}

export interface MonthlySummary {
  month: string
  income: number
  expense: number
  totalBudget: number
  remaining: number
  overTotal: boolean
  categories: CategorySummary[]
}

export function listCategories() {
  return request.get<never, ExpenseCategory[]>('/expense/categories')
}

export function createCategory(name: string) {
  return request.post<never, ExpenseCategory>('/expense/categories', { name })
}

export function deleteCategory(id: number) {
  return request.delete(`/expense/categories/${id}`)
}

export function updateCategory(id: number, name: string) {
  return request.put(`/expense/categories/${id}`, { name })
}

export function listRecords(params: { month?: string; type?: number; categoryId?: number; keyword?: string; minAmount?: number; maxAmount?: number; page?: number }) {
  return request.get<never, { list: ExpenseRecord[]; total: number; hasMore: boolean }>(
    '/expense/records', { params },
  )
}

export function createRecord(data: {
  type: number
  amount: number
  categoryId?: number
  note?: string
  recordDate?: string
}) {
  return request.post<never, ExpenseRecord>('/expense/records', data)
}

export function deleteRecord(id: number) {
  return request.delete(`/expense/records/${id}`)
}

export function getBudget(month?: string) {
  return request.get<never, Budget>('/expense/budget', { params: { month } })
}

export function saveBudget(data: { total: number; categories: Record<string, number> }) {
  return request.put('/expense/budget', data)
}

export function getSummary(month?: string) {
  return request.get<never, MonthlySummary>('/expense/summary', { params: { month } })
}

export interface ButlerAdvice {
  month: string
  expense: string
  totalBudget: string
  overAmount: string
  percent: number
  overspent: { name: string; spent: string; budget: string; over: string }[]
  advice: string
}

/** 管家超支建议（无超支返回 null） */
export function getButlerAdvice() {
  return request.get<never, ButlerAdvice | null>('/expense/butler-advice')
}
