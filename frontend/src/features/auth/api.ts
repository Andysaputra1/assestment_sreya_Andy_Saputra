import type { ApiError } from '../../shared/api/types'
import type { CurrentUser, LoginRequest, LoginResponse } from './types'

export class AuthError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

async function request(path: string, options: RequestInit) {
  const response = await fetch('/api/auth/' + path, {
    ...options,
    signal: AbortSignal.timeout(35000),
  }).catch(() => {
    throw new Error('Server tidak dapat dihubungi. Coba lagi.')
  })

  if (!response.ok) {
    const error: ApiError | null = await response.json().catch(() => null)
    throw new AuthError(error?.message || 'Permintaan gagal. Coba lagi.', response.status)
  }

  return response
}

export async function login(credentials: LoginRequest): Promise<LoginResponse> {
  const response = await request('login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(credentials),
  })
  return response.json()
}

export async function getCurrentUser(token: string): Promise<CurrentUser> {
  const response = await request('me', {
    headers: { Authorization: `Bearer ${token}` },
  })
  return response.json()
}

export async function logout(token: string) {
  await request('logout', {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` },
  })
}
