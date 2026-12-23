import { useEffect, useState } from 'react'
import './ConnectionPage.css'

const messages = {
  checking: 'Memeriksa koneksi…',
  online: 'Terhubung ke backend',
  offline: 'Backend tidak terhubung',
}

export default function ConnectionPage() {
  const [status, setStatus] = useState<keyof typeof messages>('checking')
  const [attempt, setAttempt] = useState(0)
  const [checkedAt, setCheckedAt] = useState('')

  useEffect(() => {
    const controller = new AbortController()

    async function checkConnection() {
      try {
        const response = await fetch('/actuator/health', {
          signal: AbortSignal.any([controller.signal, AbortSignal.timeout(5000)]),
          cache: 'no-store',
        })
        const healthy = response.ok && (await response.json()).status === 'UP'
        if (!controller.signal.aborted) setStatus(healthy ? 'online' : 'offline')
      } catch {
        if (!controller.signal.aborted) setStatus('offline')
      } finally {
        if (!controller.signal.aborted) {
          setCheckedAt(new Date().toLocaleTimeString('id-ID'))
        }
      }
    }

    void checkConnection()
    return () => controller.abort()
  }, [attempt])

  return (
    <main className="connection-page">
      <img src="/favicon.svg" width="72" height="72" alt="" />
      <h1>Manajemen Aset</h1>
      <p>Sistem peminjaman aset kantor</p>

      <section aria-label="Koneksi aplikasi">
        <div role="status" className={status}>
          <strong>{messages[status]}</strong>
          <small>{status === 'checking' ? 'Mohon tunggu' : `Diperiksa pukul ${checkedAt}`}</small>
        </div>
        <button
          disabled={status === 'checking'}
          onClick={() => {
            setStatus('checking')
            setAttempt((count) => count + 1)
          }}
        >
          Cek ulang
        </button>
      </section>
    </main>
  )
}
