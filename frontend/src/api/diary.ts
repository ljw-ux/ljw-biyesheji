import request from '../utils/request'

export interface Diary {
  id: number
  userId: number
  title: string
  contentHtml?: string
  contentText?: string
  createdAt: string
  updatedAt: string
}

export function listDiaries(keyword?: string) {
  return request.get<never, Diary[]>('/diaries', { params: { keyword } })
}

export function getDiary(id: number) {
  return request.get<never, Diary>(`/diaries/${id}`)
}

export function createDiary(data: { title: string; contentHtml: string }) {
  return request.post<never, Diary>('/diaries', data)
}

export function updateDiary(id: number, data: { title: string; contentHtml: string }) {
  return request.put<never, Diary>(`/diaries/${id}`, data)
}

export function deleteDiary(id: number) {
  return request.delete(`/diaries/${id}`)
}
