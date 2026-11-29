import request from '../utils/request'

export interface UserInfo {
  id: number
  username: string
  nickname?: string
  email?: string
  avatar?: string
}

export function login(data: { username: string; password: string }) {
  return request.post('/auth/login', data)
}

export function register(data: { username: string; password: string; nickname?: string }) {
  return request.post('/auth/register', data)
}

export function getUserInfo() {
  return request.get<never, UserInfo>('/auth/me')
}

export function changePassword(data: { oldPassword: string; newPassword: string }) {
  return request.put<never, void>('/auth/password', data)
}
