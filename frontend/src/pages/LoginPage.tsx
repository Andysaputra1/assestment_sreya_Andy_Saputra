import LoginForm from '../features/auth/components/LoginForm'
import type { Auth } from '../features/auth/useAuth'
import './LoginPage.css'

export default function LoginPage({ auth }: { auth: Auth }) {
  const { pending, signIn } = auth

  return (
    <main className="login-page">
      <section className="login-card" aria-labelledby="app-name">
        <h1 className="login-brand" id="app-name">
          <img src="/app-management-aset.svg" width="341" height="30" alt="APP | MANAGEMENT ASET" />
        </h1>

        <LoginForm onLogin={signIn} pending={pending} />

        <img className="login-ornament" src="/login-ornament.svg" alt="" width="480" height="68" />
      </section>
    </main>
  )
}
