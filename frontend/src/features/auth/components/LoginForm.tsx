import { useState, type FormEvent } from 'react'
import type { LoginRequest } from '../types'

type LoginFormProps = {
  onLogin: (credentials: LoginRequest) => Promise<void>
  pending: boolean
  error: string
}

export default function LoginForm({ onLogin, pending, error }: LoginFormProps) {
  const [visible, setVisible] = useState(false)
  const [validation, setValidation] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) return
    const form = new FormData(event.currentTarget)
    const username = String(form.get('username')).trim()
    const password = String(form.get('password'))

    if (!username || !password.trim()) {
      setValidation('Username dan password wajib diisi.')
      return
    }
    if (new TextEncoder().encode(password).length > 72) {
      setValidation('Password maksimal 72 byte.')
      return
    }

    setValidation('')
    void onLogin({ username, password })
  }

  return (
    <form className="login-form" onSubmit={submit} aria-busy={pending}>
      <input
        type="text"
        name="username"
        aria-label="Username"
        placeholder="Username"
        autoComplete="username"
        autoCapitalize="none"
        spellCheck={false}
        maxLength={255}
        readOnly={pending}
      />
      <div className="password-field">
        <input
          type={visible ? 'text' : 'password'}
          name="password"
          aria-label="Password"
          placeholder="Password"
          autoComplete="current-password"
          readOnly={pending}
        />
        <button
          type="button"
          className="password-toggle"
          aria-label={visible ? 'Sembunyikan password' : 'Tampilkan password'}
          onClick={() => setVisible(!visible)}
        >
          <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor"
               strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            {visible ? (
              <path d="M3 3l18 18M9.8 5.3A11 11 0 0 1 12 5c5 0 8.5 4.4 10 7a17 17 0 0 1-3.1 4M6 6.8A18 18 0 0 0 2 12c1.5 2.6 5 7 10 7 1.7 0 3.2-.5 4.5-1.1M10 10a3 3 0 0 0 4 4" />
            ) : (
              <>
                <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" />
                <circle cx="12" cy="12" r="3.25" />
              </>
            )}
          </svg>
        </button>
      </div>
      {(validation || error) && <p role="alert">{validation || error}</p>}
      <button className="login-action" type="submit" disabled={pending}>
        {pending ? 'Memproses…' : 'Login'}
      </button>
    </form>
  )
}
