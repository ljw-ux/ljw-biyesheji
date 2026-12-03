import request from '../utils/request'
import { streamSSE, type SseHandler } from '../utils/sse'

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

/** 开场简报当日数据卡（某类授权关闭或无数据时为 null） */
export interface BriefingData {
  schedule: { count: number; nextTime?: string; nextTitle?: string } | null
  todo: { open: number; total: number } | null
  expense: { today: number; month: number } | null
  health: { checked: boolean; sleepHours?: number; mood?: number; exerciseMinutes?: number } | null
}

export interface ButlerBriefing {
  greeting: string
  data: BriefingData
}

export function getBriefing() {
  return request.get<never, ButlerBriefing>('/butler/briefing')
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

/** 手动触发一次管家巡检，返回生成的提示文本 */
export function patrolNow() {
  return request.post<never, string>('/butler/patrol')
}

/** 管家流式对话（SSE）：事件 tool/delta/saved/error，经 streamSSE 回调分发 */
export function chatStream(
  sessionId: number,
  question: string,
  onEvent: SseHandler,
): Promise<void> {
  return streamSSE('/api/butler/chat/stream', { sessionId, question }, onEvent)
}

export function listReports() {
  return request.get<never, WeeklyReport[]>('/butler/reports')
}
