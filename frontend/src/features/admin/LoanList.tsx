import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import type { Auth } from '../auth/useAuth'
import { useToast } from '../../shared/ui/useToast'
import { HttpError } from '../../shared/api/client'
import { DataTable, Icon, TableToolbar } from './Controls'
import { useTableControls, useTableSort } from './useTableControls'
import { useAdminData, useAdminList, type ListProps } from './useAdminList'
import { formatDate } from '../../shared/loanDates'
import { loanStage, loanStatuses } from '../../shared/loanStatus'
import LoanStatus from '../../shared/ui/LoanStatus'
import type { Asset, Category, Loan } from './types'

// The API returns local Jakarta timestamps without a UTC offset.
function formatDateTime(value: string) {
  const [day, time] = value.split('T')
  return `${formatDate(day)}, ${time.slice(0, 5)} WIB`
}

type Borrower = { id: number; fullName: string; username: string }
type LoanCategory = Pick<Category, 'id' | 'categoryCode' | 'name'>
const categoryKey = (item: LoanCategory) => `${item.id}:${item.name}`
type Review = { loan: Loan; decision: 'APPROVED' | 'REJECTED' | 'RETURNED' }

export default function LoanList({ patch, ...props }: ListProps & { patch: Auth['patch'] }) {
  const [params, setParams] = useSearchParams()
  const assetCode = params.get('assetCode')
  const table = useTableControls(assetCode ?? '')
  const { sort, direction, sortable, resetSort } = useTableSort(table, '')
  const sortColumns = [sortable('assetName', 'Aset'), sortable('startDate', 'Tanggal pinjam'),
    sortable('endDate', 'Rencana kembali')]
  const [borrowerId, setBorrowerId] = useState('')
  const [status, setStatus] = useState('')
  const [category, setCategory] = useState<LoanCategory>()
  const [detail, setDetail] = useState<Loan | null>(null)
  const [review, setReview] = useState<Review | null>(null)
  const categories = useAdminData<LoanCategory[]>(props, 'list-loan-category')
  const borrowers = useAdminData<Borrower[]>(props, 'list-loan-borrower')
  const { rows, total, loading, error } = useAdminList<Loan>(props, 'list-loan', table,
    { borrowerId, status, category: category?.name, categoryId: category?.id.toString(),
      sort, direction: sort ? direction : undefined })

  function changeSearch(value: string) {
    table.changeSearch(value)
    if (assetCode !== null) {
      const next = new URLSearchParams(params)
      next.delete('assetCode')
      setParams(next, { replace: true })
    }
  }

  function reset() {
    setBorrowerId('')
    setStatus('')
    setCategory(undefined)
    resetSort()
    changeSearch('')
  }

  return (
    <section className="loan-panel" aria-label="Pengajuan peminjaman">
      <div className="admin-filters">
        <span>Filter</span>
        <select aria-label="Peminjam" value={borrowerId}
          onChange={event => { setBorrowerId(event.target.value); table.setPage(1) }}>
          <option value="">Semua peminjam</option>
          {borrowers.data?.map(person => (
            <option key={person.id} value={person.id}>{person.fullName} ({person.username})</option>
          ))}
        </select>
        <select aria-label="Status pengajuan" value={status}
          onChange={event => { setStatus(event.target.value); table.setPage(1) }}>
          <option value="">Semua status</option>
          {Object.entries(loanStatuses).map(([key, value]) => <option key={key} value={key}>{value}</option>)}
        </select>
        <select aria-label="Kategori aset" value={category ? categoryKey(category) : ''}
          onChange={event => {
            setCategory(categories.data?.find(item => categoryKey(item) === event.target.value))
            table.setPage(1)
          }}>
          <option value="">Semua kategori</option>
          {categories.data?.map(item => (
            <option key={categoryKey(item)} value={categoryKey(item)}>{item.name} ({item.categoryCode})</option>
          ))}
        </select>
        <button onClick={reset}>Reset</button>
      </div>
      <TableToolbar controls={{ ...table, changeSearch }} unit="pengajuan" searchLabel="Cari peminjam atau aset" />
      <div className="loan-sort" role="group" aria-label="Urutkan pengajuan">
        {sortColumns.map(column => (
          <button key={column.title} className="sort-column" data-order={column.order} onClick={column.onSort}
            aria-label={`Urutkan ${column.title} ${column.order === 'ascending' ? 'menurun' : 'menaik'}`}>
            {column.title}<Icon name={column.order ? 'down' : 'sort'} />
          </button>
        ))}
      </div>
      <DataTable controls={table} label="Daftar pengajuan" rows={rows} total={total}
        loading={loading} error={error || categories.error || borrowers.error} retry={props.retry}
        empty={table.query || status || category || borrowerId ? 'Tidak ada pengajuan yang cocok.' : 'Belum ada pengajuan peminjaman.'}
        columns={['No', 'Peminjam', ...sortColumns, 'Status', 'Aksi']}
        renderRow={(row, number) => (
          <>
            <td>{number}</td>
            <td>{row.borrowerName}<small>{row.borrowerUsername}</small></td>
            <td>
              {row.assetName} ({row.assetCode})<small>{row.categoryName}</small>
              <small className="compact-info">{row.borrowerName} · {formatDate(row.startDate)} – {formatDate(row.endDate)}</small>
            </td>
            <td>{formatDate(row.startDate)}</td><td>{formatDate(row.endDate)}</td>
            <td><LoanStatus loan={row} /></td>
            <td>
              <div className="loan-actions">
                {row.status === 'PENDING' && <>
                  <button className="reject-loan" aria-label={`Tolak pengajuan ${row.assetCode}`}
                    onClick={() => setReview({ loan: row, decision: 'REJECTED' })}>Tolak</button>
                  <button aria-label={`Setujui pengajuan ${row.assetCode}`}
                    onClick={() => setReview({ loan: row, decision: 'APPROVED' })}>Setujui</button>
                </>}
                {loanStage(row) === 'BORROWED' && (
                  <button aria-label={`Tandai ${row.assetCode} sudah dikembalikan`}
                    onClick={() => setReview({ loan: row, decision: 'RETURNED' })}>Dikembalikan</button>
                )}
                <button className="text-action" title="Detail pengajuan" aria-label={`Detail pengajuan ${row.assetCode}`}
                  onClick={() => setDetail(row)}><Icon name="eye" /></button>
              </div>
            </td>
          </>
        )} />
      {detail && <LoanDetail loan={detail} close={() => setDetail(null)} />}
      {review && <ReviewDialog {...review} patch={patch} close={() => setReview(null)} onSaved={props.retry} />}
    </section>
  )
}

function ReviewDialog({ loan, decision, patch, close, onSaved }: Review & {
  patch: Auth['patch']; close: () => void; onSaved: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [saving, setSaving] = useState(false)
  const notify = useToast()
  const rejecting = decision === 'REJECTED'
  const returning = decision === 'RETURNED'
  const verb = returning ? 'Konfirmasi pengembalian' : rejecting ? 'Tolak' : 'Setujui'
  useEffect(() => { dialog.current?.showModal() }, [])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving) return
    const adminNote = String(new FormData(event.currentTarget).get('adminNote') ?? '').trim()
    setSaving(true)
    try {
      if (returning) await patch('/admin/return-loan', { loanId: loan.id })
      else await patch('/admin/review-loan', { loanId: loan.id, decision, adminNote })
      dialog.current?.close()
      notify('success', returning ? `Pengembalian ${loan.assetCode} berhasil dicatat.`
        : `Pengajuan ${loan.assetCode} berhasil ${rejecting ? 'ditolak' : 'disetujui'}.`)
      onSaved()
    } catch (reason) {
      if (reason instanceof HttpError && (reason.status === 409 || reason.status === 404)) {
        dialog.current?.close()
        onSaved()
      }
      notify('error', reason instanceof Error ? reason.message : 'Keputusan gagal disimpan. Silakan coba lagi.')
      setSaving(false)
    }
  }

  return (
    <dialog ref={dialog} className="add-dialog review-dialog" aria-labelledby="review-title" onClose={close}
      onCancel={event => { if (saving) event.preventDefault() }}>
      <div className="section-title">
        <h2 id="review-title">{verb}{returning ? '' : ' pengajuan'} #{loan.id}</h2>
        <button aria-label="Tutup" className="text-action" disabled={saving} onClick={() => dialog.current?.close()}>
          <Icon name="close" />
        </button>
      </div>
      <form onSubmit={submit}>
        {returning ? (
          <p>Apakah <strong>{loan.borrowerName}</strong> sudah mengembalikan <strong>{loan.assetName} ({loan.assetCode})</strong>?</p>
        ) : <>
          <p>Yakin ingin {rejecting ? 'menolak' : 'menyetujui'} pengajuan <strong>{loan.borrowerName}</strong> untuk
            meminjam <strong>{loan.assetName} ({loan.assetCode})</strong> pada {formatDate(loan.startDate)} – {formatDate(loan.endDate)}?</p>
          <div className="review-purpose">
            <strong>Keperluan peminjaman</strong>
            <p>{loan.borrowerPurpose || '—'}</p>
          </div>
          <label>{rejecting ? 'Alasan penolakan' : 'Alasan persetujuan'} (opsional)
            <textarea name="adminNote" rows={4} maxLength={5000} placeholder="Tulis alasan untuk peminjam…" disabled={saving} />
          </label>
        </>}
        <div className="add-actions">
          <button type="button" disabled={saving} onClick={() => dialog.current?.close()}>Batal</button>
          <button type="submit" disabled={saving} className={rejecting ? 'confirm-delete' : undefined}>
            {saving ? 'Menyimpan…' : returning ? 'Ya, sudah' : 'Ya, ' + verb}
          </button>
        </div>
      </form>
    </dialog>
  )
}

export function LoanHistory({ asset, close, ...props }: ListProps & { asset: Asset; close: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const table = useTableControls()
  const { rows, total, loading, error, reload } = useAdminList<Loan>(props, 'list-asset-history', table,
    { assetCode: asset.assetCode })
  useEffect(() => { dialog.current?.showModal() }, [])

  return (
    <dialog ref={dialog} className="history-dialog" aria-labelledby="history-title" onClose={close}>
      <div className="section-title">
        <div>
          <h2 id="history-title">Riwayat peminjaman</h2>
          <p>{asset.name} ({asset.assetCode})</p>
        </div>
        <button aria-label="Tutup" className="text-action" onClick={() => dialog.current?.close()}>
          <Icon name="close" />
        </button>
      </div>
      <TableToolbar controls={table} unit="riwayat" searchLabel="Cari riwayat peminjaman" />
      <DataTable controls={table} label="Riwayat peminjaman" rows={rows} total={total}
        loading={loading} error={error} retry={reload}
        empty={table.query ? 'Riwayat tidak ditemukan.' : 'Belum ada riwayat peminjaman untuk aset ini.'}
        columns={['Peminjam', 'Aset saat dipinjam', 'Periode pinjam', 'Disetujui oleh', 'Pengembalian']}
        renderRow={loan => (
          <>
            <td>{loan.borrowerName}<small>{loan.borrowerUsername}</small></td>
            <td>{loan.assetName}<small>{loan.categoryName}</small></td>
            <td>{formatDate(loan.startDate)} – {formatDate(loan.endDate)}
              {loan.receivedAt && <small>Diterima {formatDateTime(loan.receivedAt)}</small>}
            </td>
            <td><span className="reviewer-label">Disetujui oleh </span>{loan.reviewerName || '-'}</td>
            <td>{loan.returnedAt
              ? <><small className="return-label">Dikembalikan</small>{formatDateTime(loan.returnedAt)}</>
              : <LoanStatus loan={loan} />}</td>
          </>
        )} />
    </dialog>
  )
}

export function LoanDetail({ loan, close }: { loan: Loan; close: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  useEffect(() => { dialog.current?.showModal() }, [])
  return (
    <dialog ref={dialog} aria-labelledby="loan-title" onClose={close}>
      <div className="section-title">
        <h2 id="loan-title">Detail pengajuan #{loan.id}</h2>
        <button aria-label="Tutup" className="text-action" onClick={() => dialog.current?.close()}><Icon name="close" /></button>
      </div>
      <dl>
        <dt>Peminjam</dt><dd>{loan.borrowerName} ({loan.borrowerUsername})</dd>
        <dt>Diajukan</dt><dd>{formatDateTime(loan.requestedAt)}</dd>
        <dt>Aset</dt><dd>{loan.assetName} ({loan.assetCode}) · {loan.categoryName}</dd>
        <dt>Periode</dt><dd>{formatDate(loan.startDate)} – {formatDate(loan.endDate)}</dd>
        <dt>Keperluan</dt><dd>{loan.borrowerPurpose}</dd>
        <dt>Status</dt><dd><LoanStatus loan={loan} /></dd>
        {loan.cancelledAt ? (
          <><dt>Dibatalkan</dt><dd>{formatDateTime(loan.cancelledAt)}</dd></>
        ) : (
          <>
            <dt>Ditinjau oleh</dt><dd>{loan.reviewerName ?? '—'} {loan.reviewedAt && '· ' + formatDateTime(loan.reviewedAt)}</dd>
            <dt>{loan.status === 'REJECTED' ? 'Alasan penolakan'
              : loan.status === 'PENDING' ? 'Catatan admin' : 'Alasan persetujuan'}</dt>
            <dd>{loan.adminNote || '—'}</dd>
          </>
        )}
        {loan.receivedAt && <><dt>Aset diterima</dt><dd>{formatDateTime(loan.receivedAt)}</dd></>}
        {loan.returnedAt && <><dt>Dikembalikan</dt><dd>{formatDateTime(loan.returnedAt)}</dd></>}
      </dl>
    </dialog>
  )
}
