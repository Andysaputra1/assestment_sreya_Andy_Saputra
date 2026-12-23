type AuditFields = {
  createdAt: string | null
  updatedBy: number | null
  updatedAt: string | null
}

export type Category = AuditFields & {
  id: number
  categoryCode: string
  name: string
  assetCount: number
}

export type Asset = AuditFields & {
  assetCode: string
  name: string
  categoryId: number
  categoryName: string
  status: 0 | 1
  borrowed: boolean
  requested: boolean
  scheduled: boolean
  awaitingReceipt: boolean
}

export function statusLockReason(asset: Asset | null) {
  if (!asset?.status) return
  if (asset.awaitingReceipt) return 'Aset sudah disetujui dan menunggu penerimaan peminjam.'
  if (asset.borrowed) return 'Aset tidak bisa dinonaktifkan selama masih dipinjam.'
  if (asset.requested) return 'Aset tidak bisa dinonaktifkan selama masih ada pengajuan.'
  if (asset.scheduled) return 'Aset tidak bisa dinonaktifkan karena sudah ada jadwal peminjaman.'
}

export const loanStatuses = {
  PENDING: 'Diajukan',
  APPROVED: 'Disetujui',
  REJECTED: 'Ditolak',
  RETURNED: 'Dikembalikan',
}

export type Loan = {
  id: number
  assetCode: string
  assetName: string
  categoryName: string
  borrowerName: string
  borrowerUsername: string
  startDate: string
  endDate: string
  borrowerPurpose: string
  status: keyof typeof loanStatuses
  requestedAt: string
  reviewerName: string | null
  reviewedAt: string | null
  adminNote: string | null
  receivedAt: string | null
  returnedAt: string | null
}
