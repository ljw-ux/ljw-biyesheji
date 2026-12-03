/**
 * SSE 流式请求工具：fetch POST + ReadableStream 按帧解析
 * 帧格式：event: xxx\ndata: {...}\n\n（与主后端 SseEmitter 输出一致）
 */
export type SseHandler = (event: string, data: string) => void

export async function streamSSE(
  url: string,
  body: Record<string, unknown>,
  onEvent: SseHandler,
): Promise<void> {
  const token = localStorage.getItem('token') || ''
  const resp = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify(body),
  })
  if (!resp.ok || !resp.body) {
    throw new Error(`流式请求失败：HTTP ${resp.status}`)
  }
  const reader = resp.body.getReader()
  const decoder = new TextDecoder()
  let buf = ''
  let event = 'message'
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buf += decoder.decode(value, { stream: true })
    const lines = buf.split('\n')
    buf = lines.pop() || ''
    for (const line of lines) {
      if (line.startsWith('event:')) {
        event = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        const data = line.slice(5).trim()
        if (data) onEvent(event, data)
        event = 'message'
      }
    }
  }
}
