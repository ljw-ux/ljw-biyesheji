import request from '../utils/request'
import { streamSSE, type SseHandler } from '../utils/sse'

export interface ChatSource {
  doc_id?: number
  chunk_id?: string
  filename?: string
  score?: number
}

export interface ChatSession {
  id: number
  title: string
  createdAt?: string
}

export interface ChatMessage {
  id?: number
  role: 'user' | 'assistant'
  content: string
  citations?: ChatSource[]
  createdAt?: string
}

export interface KnowledgeDoc {
  id: number
  filename: string
  chunkCount: number
  status: 'processing' | 'ready' | 'failed'
  createdAt?: string
}

export interface ChatResult {
  sessionId: number
  answer: string
  sources: ChatSource[]
}

export function createSession() {
  return request.post<never, ChatSession>('/ai/sessions')
}

export function listSessions() {
  return request.get<never, ChatSession[]>('/ai/sessions')
}

export function deleteSession(id: number) {
  return request.delete<never, void>(`/ai/sessions/${id}`)
}

export function listMessages(id: number) {
  return request.get<never, ChatMessage[]>(`/ai/sessions/${id}/messages`)
}

export function chat(sessionId: number, question: string) {
  return request.post<never, ChatResult>('/ai/chat', { sessionId, question })
}

/** 学习助手流式问答（SSE）：事件 sources/delta/saved/error */
export function chatStream(
  sessionId: number,
  question: string,
  onEvent: SseHandler,
): Promise<void> {
  return streamSSE('/api/ai/chat/stream', { sessionId, question }, onEvent)
}

export function listDocuments() {
  return request.get<never, KnowledgeDoc[]>('/ai/knowledge')
}

export function uploadDocument(file: File) {
  const fd = new FormData()
  fd.append('file', file)
  return request.post<never, KnowledgeDoc>('/ai/knowledge/upload', fd, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

export function deleteDocument(id: number) {
  return request.delete<never, void>(`/ai/knowledge/${id}`)
}
