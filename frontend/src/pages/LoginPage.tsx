import LoginForm from '../features/auth/components/LoginForm'
import type { Auth } from '../features/auth/useAuth'
import './LoginPage.css'

export default function LoginPage({ auth }: { auth: Auth }) {
  const { user, pending, signIn, signOut } = auth

  return (
    <main className="login-page">
      <section className="login-card" aria-labelledby="app-name">
        <h1 className="login-brand" id="app-name">
          <img src="/app-management-aset.svg" width="341" height="30" alt="APP | MANAGEMENT ASET" />
        </h1>

        {user ? (
          <div className="login-profile">
            <p role="status">Login berhasil sebagai <strong>{user.username}</strong> ({user.role}).</p>
            <button className="login-action" type="button" onClick={signOut} disabled={pending}>
              {pending ? 'Memproses…' : 'Logout'}
            </button>
          </div>
        ) : (
          <LoginForm onLogin={signIn} pending={pending} />
        )}

        <img className="login-ornament" src="/login-ornament.svg" alt="" width="480" height="68" />
      </section>
    </main>
  )
}
