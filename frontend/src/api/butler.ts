import request from '../utils/request'

export interface ButlerSession {
  id: number
  title: string
  createdAt?: string
}

export interface ToolTraceItem {
  tool: string
  args: Record<string, unknown>
}

export interface ButlerMessage {
  id?: number
  role: 'user' | 'assistant'
  content: string
  citations?: ToolTraceItem[]
  createdAt?: string
}

export interface ButlerChatResult {
  sessionId: number
  answer: string
  toolTrace: ToolTraceItem[]
}

export interface WeeklyReport {
  id: number
  weekStart: string
  content: string
  createdAt?: string
}

export function createSession() {
  return request.post<never, ButlerSession>('/butler/sessions')
}

export function listSessions() {
  return request.get<never, ButlerSession[]>('/butler/sessions')
}

export function deleteSession(id: number) {
  return request.delete<never, void>(`/butler/sessions/${id}`)
}

export function listMessages(id: number) {
  return request.get<never, ButlerMessage[]>(`/butler/sessions/${id}/messages`)
}

export function chat(sessionId: number, question: string) {
  return request.post<never, ButlerChatResult>('/butler/chat', { sessionId, question })
}

export function listDynamics() {
  return request.get<never, ButlerMessage[]>('/butler/dynamics')
}

export function listReports() {
  return request.get<never, WeeklyReport[]>('/butler/reports')
}
