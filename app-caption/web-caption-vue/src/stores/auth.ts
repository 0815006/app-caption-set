import { defineStore } from 'pinia'
import { ref } from 'vue'
import { fetchCurrentUser, login as apiLogin, logout as apiLogout } from '@/api/auth'
import { getToken } from '@/api/http'
import type { UserInfo } from '@/types/agent'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<UserInfo | null>(null)
  const loading = ref(false)

  async function login(username: string, password: string): Promise<void> {
    loading.value = true
    try {
      const data = await apiLogin(username, password)
      user.value = {
        userId: data.userId,
        username: data.username,
        displayName: data.displayName,
        tenantId: data.tenantId,
        role: data.role,
      }
    } finally {
      loading.value = false
    }
  }

  async function loadUser(): Promise<void> {
    if (!getToken()) return
    user.value = await fetchCurrentUser()
  }

  function logout(): void {
    apiLogout()
    user.value = null
    window.location.hash = '#/login'
  }

  return { user, loading, login, loadUser, logout }
})
