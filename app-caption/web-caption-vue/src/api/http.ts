/** 统一请求封装：自动带认证头、统一错误处理（401 跳登录）。 */
import type { ApiResult } from '@/types/agent'

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api'
const TOKEN_KEY = 'caption_token'

export class ApiError extends Error {
  readonly code: number
  readonly status: number

  constructor(code: number, status: number, message: string) {
    super(message)
    this.code = code
    this.status = status
  }
}

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) ?? ''
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY)
}

export function authHeaders(): Record<string, string> {
  const token = getToken()
  return token ? { Authorization: `Bearer ${token}` } : {}
}

export function apiUrl(path: string): string {
  return `${BASE_URL}${path}`
}

async function handleResponse<T>(response: Response): Promise<T> {
  if (response.status === 401) {
    clearToken()
    window.location.hash = '#/login'
    throw new ApiError(40100, 401, '登录已失效，请重新登录')
  }
  let body: ApiResult<T>
  try {
    body = (await response.json()) as ApiResult<T>
  } catch {
    throw new ApiError(50000, response.status, '响应格式不正确')
  }
  if (!response.ok || body.code !== 0) {
    throw new ApiError(body.code, response.status, body.message || '请求失败')
  }
  return body.data
}

export async function httpGet<T>(path: string): Promise<T> {
  const response = await fetch(apiUrl(path), { headers: authHeaders() })
  return handleResponse<T>(response)
}

export async function httpPost<T>(path: string, body: unknown): Promise<T> {
  const response = await fetch(apiUrl(path), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...authHeaders() },
    body: JSON.stringify(body),
  })
  return handleResponse<T>(response)
}

export async function httpPut<T>(path: string, body: unknown): Promise<T> {
  const response = await fetch(apiUrl(path), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json', ...authHeaders() },
    body: JSON.stringify(body),
  })
  return handleResponse<T>(response)
}

export async function httpDelete<T>(path: string): Promise<T> {
  const response = await fetch(apiUrl(path), {
    method: 'DELETE',
    headers: authHeaders(),
  })
  return handleResponse<T>(response)
}

export async function httpUpload<T>(path: string, form: FormData): Promise<T> {
  const response = await fetch(apiUrl(path), {
    method: 'POST',
    headers: authHeaders(),
    body: form,
  })
  return handleResponse<T>(response)
}

/** 以原生 fetch 流式读取文本，适合导出 Markdown 等非 JSON 响应。 */
export async function httpText(path: string): Promise<string> {
  const response = await fetch(apiUrl(path), { headers: authHeaders() })
  if (!response.ok) throw new ApiError(50000, response.status, '导出失败')
  return response.text()
}
