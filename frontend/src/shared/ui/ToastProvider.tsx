import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { ToastContext, type ToastKind } from './useToast'
import './Toast.css'

type Toast = { kind: ToastKind; message: string; host: Element }

export default function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<Toast | null>(null)
  const notify = useCallback((kind: ToastKind, message: string) => {
    // A modal dialog sits above the rest of the page, including fixed elements.
    const host = document.querySelector('dialog[open]') ?? document.body
    setToast({ kind, message, host })
  }, [])

  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(null), toast.kind === 'success' ? 3500 : 6000)
    return () => clearTimeout(timer)
  }, [toast])

  return (
    <ToastContext.Provider value={notify}>
      {children}
      {toast && createPortal(
        <div className={`app-toast ${toast.kind}`}>
          <svg aria-hidden="true" width="22" height="22" viewBox="0 0 24 24" fill="none"
            stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <circle cx="12" cy="12" r="9" />
            <path d={toast.kind === 'success' ? 'M8 12l3 3 5-6' : 'M12 7v6m0 3v.2'} />
          </svg>
          <span role={toast.kind === 'success' ? 'status' : 'alert'}>{toast.message}</span>
          <button type="button" className="toast-close" aria-label="Tutup notifikasi" onClick={() => setToast(null)}>
            <svg aria-hidden="true" width="16" height="16" viewBox="0 0 16 16" stroke="currentColor" strokeWidth="1.6">
              <path d="m3 3 10 10M13 3 3 13" />
            </svg>
          </button>
        </div>, toast.host,
      )}
    </ToastContext.Provider>
  )
}
