import request from '../utils/request'

export interface ChatSource {
  doc_id?: number
  chunk_id?: string
  filename?: string
  score?: number
}

export interface ChatResult {
  answer: string
  sources: ChatSource[]
}

export function aiChat(question: string) {
  return request.post<never, ChatResult>('/ai/chat', { question })
}
