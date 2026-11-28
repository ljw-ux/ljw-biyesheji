import request from '../utils/request'

export interface Todo {
  id: number
  userId: number
  title: string
  /** 0低 1中 2高 */
  priority: number
  dueDate?: string
  /** 0未完成 1完成 */
  status: number
  sortOrder: number
  createdAt: string
}

export interface TodoRequest {
  title: string
  priority?: number
  dueDate?: string
  sortOrder?: number
}

export interface TodoStats {
  total: number
  done: number
  undone: number
  rate: number
}

export function listTodos(status?: number) {
  return request.get<never, Todo[]>('/todos', { params: { status } })
}

export function todoStats() {
  return request.get<never, TodoStats>('/todos/stats')
}

export function createTodo(data: TodoRequest) {
  return request.post<never, Todo>('/todos', data)
}

export function updateTodo(id: number, data: TodoRequest) {
  return request.put<never, Todo>(`/todos/${id}`, data)
}

export function toggleTodo(id: number) {
  return request.put<never, Todo>(`/todos/${id}/toggle`)
}

export function deleteTodo(id: number) {
  return request.delete(`/todos/${id}`)
}
