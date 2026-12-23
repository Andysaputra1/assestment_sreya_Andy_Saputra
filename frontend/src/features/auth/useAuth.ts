import { useCallback, useEffect, useRef, useState } from 'react'
import { useToast } from '../../shared/ui/useToast'
import { HttpError, request } from '../../shared/api/client'
import { getCurrentUser, login, logout } from './api'
import type { CurrentUser, LoginRequest } from './types'

const tokenKey = 'manajemen-aset.token'

export function useAuth() {
  const [token, setToken] = useState(() => sessionStorage.getItem(tokenKey))
  const [user, setUser] = useState<CurrentUser | null>(null)
  const [pending, setPending] = useState(false)
  const notify = useToast()
  const loggingIn = useRef(false)

  const clearSession = useCallback(() => {
    sessionStorage.removeItem(tokenKey)
    setToken(null)
    setUser(null)
  }, [])

  const authorized = useCallback(async (path: string, options: RequestInit) => {
    if (!token) throw new Error('Silakan login kembali.')
    try {
      return await request(path, { ...options, token })
    } catch (reason) {
      if (!options.signal?.aborted && reason instanceof HttpError && reason.status === 401) {
        clearSession()
        notify('error', 'Sesi berakhir. Silakan login kembali.')
      }
      throw reason
    }
  }, [token, clearSession, notify])

  const get = useCallback(async function get<T>(path: string, signal: AbortSignal): Promise<T> {
    const response = await authorized(path, { signal })
    return response.json()
  }, [authorized])

  async function sendJson(method: 'POST' | 'PATCH' | 'PUT', path: string, body: object) {
    return authorized(path, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
  }

  const post = (path: string, body: object) => sendJson('POST', path, body)
  const patch = (path: string, body: object) => sendJson('PATCH', path, body)
  const put = (path: string, body: object) => sendJson('PUT', path, body)
  const remove = (path: string) => authorized(path, { method: 'DELETE' })

  useEffect(() => {
    if (!token) return
    let active = true

    getCurrentUser(token).then(profile => {
      if (!active) return
      setUser(profile)
      if (loggingIn.current) notify('success', 'Login berhasil.')
      loggingIn.current = false
    }).catch(reason => {
      if (!active) return
      clearSession()
      loggingIn.current = false
      notify('error', reason instanceof HttpError && reason.status === 401
        ? 'Sesi berakhir. Silakan login kembali.'
        : 'Profil gagal dimuat. Silakan login kembali.')
    })

    return () => { active = false }
  }, [token, clearSession, notify])

  async function signIn(credentials: LoginRequest) {
    setPending(true)
    try {
      const result = await login(credentials)
      sessionStorage.setItem(tokenKey, result.token)
      loggingIn.current = true
      setToken(result.token)
    } catch (reason) {
      notify('error', reason instanceof Error ? reason.message : 'Login gagal. Coba lagi.')
    } finally {
      setPending(false)
    }
  }

  async function signOut() {
    if (!token) return
    setPending(true)
    try {
      await logout(token)
      clearSession()
      notify('success', 'Logout berhasil.')
    } catch (reason) {
      if (reason instanceof HttpError && reason.status === 401) {
        clearSession()
        notify('error', 'Sesi berakhir. Silakan login kembali.')
      } else notify('error', 'Logout gagal. Silakan coba lagi.')
    } finally {
      setPending(false)
    }
  }

  return { user, pending, checking: Boolean(token && !user), signIn, signOut, get, post, patch, put, remove }
}

export type Auth = ReturnType<typeof useAuth>
