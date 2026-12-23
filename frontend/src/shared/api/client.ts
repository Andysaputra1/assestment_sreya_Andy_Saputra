import type { ApiError } from './types'

export class HttpError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

export async function request(path: string, { token, signal, ...options }: RequestInit & { token?: string }) {
  const headers = new Headers(options.headers)
  if (token) headers.set('Authorization', `Bearer ${token}`)
  const timeout = AbortSignal.timeout(35000)
  const response = await fetch('/api' + path, {
    ...options,
    headers,
    signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
  }).catch(() => {
    throw new Error('Server tidak dapat dihubungi. Coba lagi.')
  })

  if (!response.ok) {
    const error: ApiError | null = await response.json().catch(() => null)
    throw new HttpError(error?.message || 'Permintaan gagal. Coba lagi.', response.status)
  }
  return response
}
