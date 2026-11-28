import request from '../utils/request'

export function uploadFile(file: File, biz: 'avatar' | 'diary' | 'kb') {
  const form = new FormData()
  form.append('file', file)
  form.append('biz', biz)
  return request.post<never, { id: number; filename: string; size: number; bizType: string }>(
    '/file/upload',
    form,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  )
}

export function fileUrl(id: number): string {
  return `/api/file/${id}`
}

export function fetchFileBlob(id: number): Promise<Blob> {
  return request.get(`/api/file/${id}`, { responseType: 'blob' }) as unknown as Promise<Blob>
}
