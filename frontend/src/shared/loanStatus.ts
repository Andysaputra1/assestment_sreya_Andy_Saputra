import type { Loan } from '../features/admin/types'
import { today } from './loanDates'

export const loanStatuses = {
  PENDING: 'Diajukan',
  SCHEDULED: 'Terjadwal',
  AWAITING_RECEIPT: 'Menunggu penerimaan',
  BORROWED: 'Dipinjam',
  REJECTED: 'Ditolak',
  CANCELLED: 'Dibatalkan',
  RETURNED: 'Dikembalikan',
}

export function loanStage(loan: Loan): keyof typeof loanStatuses {
  if (loan.status !== 'APPROVED') return loan.status
  if (loan.receivedAt) return 'BORROWED'
  return loan.startDate > today() ? 'SCHEDULED' : 'AWAITING_RECEIPT'
}
