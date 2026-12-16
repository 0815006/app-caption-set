/** 登录 / 当前用户接口。 */
import { clearToken, httpGet, httpPost, setToken } from '@/api/http'
import type { LoginData, UserInfo } from '@/types/agent'

export async function login(username: string, password: string): Promise<LoginData> {
  const data = await httpPost<LoginData>('/auth/login', { username, password })
  setToken(data.token)
  return data
}

export async function fetchCurrentUser(): Promise<UserInfo> {
  return httpGet<UserInfo>('/auth/me')
}

export function logout(): void {
  clearToken()
}
