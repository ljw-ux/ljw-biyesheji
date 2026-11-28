import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUserInfo, login as loginApi, register as registerApi, type UserInfo } from '../api/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('token') || '')
  const userInfo = ref<UserInfo | null>(null)

  async function login(username: string, password: string) {
    const data: any = await loginApi({ username, password })
    token.value = data.token
    userInfo.value = data.user
    localStorage.setItem('token', data.token)
  }

  async function register(username: string, password: string, nickname?: string) {
    await registerApi({ username, password, nickname })
  }

  async function fetchUserInfo() {
    userInfo.value = await getUserInfo()
  }

  function logout() {
    token.value = ''
    userInfo.value = null
    localStorage.removeItem('token')
  }

  return { token, userInfo, login, register, fetchUserInfo, logout }
})
