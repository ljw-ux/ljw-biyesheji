import request from '../utils/request'

export interface ReminderRule {
  id: number
  type: 'budget' | 'health' | 'custom'
  /** custom 类型为 {"time":"22:00","text":"写日记"} 的 JSON 字符串 */
  config: string
  enabled: boolean
  createdAt?: string
}

export interface CustomRuleInput {
  time: string
  text: string
}

export function listRules() {
  return request.get<never, ReminderRule[]>('/reminder/rules')
}

export function createRule(type: string, config: CustomRuleInput, enabled = true) {
  return request.post<never, { id: number }>('/reminder/rules', { type, config, enabled })
}

export function updateRule(id: number, type: string, config: CustomRuleInput, enabled: boolean) {
  return request.put<never, void>(`/reminder/rules/${id}`, { type, config, enabled })
}

export function deleteRule(id: number) {
  return request.delete<never, void>(`/reminder/rules/${id}`)
}
