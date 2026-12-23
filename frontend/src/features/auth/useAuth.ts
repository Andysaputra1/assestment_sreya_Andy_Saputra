import { useEffect, useState } from 'react'
import { AuthError, getCurrentUser, login, logout } from './api'
import type { CurrentUser, LoginRequest } from './types'

const tokenKey = 'manajemen-aset.token'

export function useAuth() {
  const [token, setToken] = useState(() => sessionStorage.getItem(tokenKey))
  const [user, setUser] = useState<CurrentUser | null>(null)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  function clearSession() {
    sessionStorage.removeItem(tokenKey)
    setToken(null)
    setUser(null)
  }

  useEffect(() => {
    if (!token) return
    let active = true

    getCurrentUser(token).then(profile => {
      if (active) setUser(profile)
    }).catch(reason => {
      if (!active) return
      clearSession()
      setError(reason instanceof AuthError && reason.status === 401
        ? 'Sesi berakhir. Silakan login kembali.'
        : 'Profil gagal dimuat. Silakan login kembali.')
    })

    return () => { active = false }
  }, [token])

  async function signIn(credentials: LoginRequest) {
    setPending(true)
    setError('')
    try {
      const result = await login(credentials)
      sessionStorage.setItem(tokenKey, result.token)
      setToken(result.token)
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Login gagal. Coba lagi.')
    } finally {
      setPending(false)
    }
  }

  async function signOut() {
    if (!token) return
    setPending(true)
    setError('')
    try {
      await logout(token)
      clearSession()
    } catch (reason) {
      if (reason instanceof AuthError && reason.status === 401) clearSession()
      else setError('Logout gagal. Silakan coba lagi.')
    } finally {
      setPending(false)
    }
  }

  return { user, pending, checking: Boolean(token && !user), error, signIn, signOut }
}
