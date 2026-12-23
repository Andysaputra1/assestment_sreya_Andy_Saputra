import { request } from '../../shared/api/client'
import type { CurrentUser, LoginRequest, LoginResponse } from './types'

export async function login(credentials: LoginRequest): Promise<LoginResponse> {
  const response = await request('/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(credentials),
  })
  return response.json()
}

export async function getCurrentUser(token: string): Promise<CurrentUser> {
  const response = await request('/auth/me', { token })
  return response.json()
}

export async function logout(token: string) {
  await request('/auth/logout', { method: 'POST', token })
}
