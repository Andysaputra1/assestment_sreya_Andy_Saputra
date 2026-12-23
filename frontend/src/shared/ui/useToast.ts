import { createContext, useContext } from 'react'

export type ToastKind = 'success' | 'error'
export const ToastContext = createContext<((kind: ToastKind, message: string) => void) | null>(null)

export function useToast() {
  const notify = useContext(ToastContext)
  if (!notify) throw new Error('ToastProvider belum dipasang.')
  return notify
}
