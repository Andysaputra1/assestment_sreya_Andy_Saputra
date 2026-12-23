import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import type { Auth } from '../features/auth/useAuth'
import { DataTable, Icon, TableToolbar } from '../features/admin/Controls'
import { formatDate, today } from '../shared/loanDates'
import { LoanDetail } from '../features/admin/LoanList'
import type { Loan, Asset } from '../features/admin/types'
import { loanStage, loanStatuses } from '../shared/loanStatus'
import LoanStatus from '../shared/ui/LoanStatus'
import { useAdminData, useAdminList, type ListProps } from '../features/admin/useAdminList'
import Inventory from '../features/admin/Inventory'
import { useTableControls, useTableSort } from '../features/admin/useTableControls'
import { useToast } from '../shared/ui/useToast'
import LoanCalendar, { type BlockedPeriod, type DateRange } from '../features/user/LoanCalendar'
import { HttpError } from '../shared/api/client'
import AssetPanel from './AssetPanel'
import './UserPage.css'

type Available = Pick<Asset, 'assetCode' | 'name' | 'categoryName' | 'requested'> & {
  loanId: number | null
  startDate: string | null
  receivedAt: string | null
}
type Action = { asset: Available } | { loan: Pick<Loan, 'id' | 'assetName' | 'assetCode'> }
type TableProps = ListProps & { scope: 'user'; open: (action: Action) => void }

export default function UserPage({ auth }: { auth: Auth }) {
  const [params, setParams] = useSearchParams()
  const assets = params.get('tab') !== 'peminjaman'
  const [action, setAction] = useState<Action | null>(null)
  const [revision, setRevision] = useState(0)
  const retry = () => setRevision(value => value + 1)
  const props: TableProps = { get: auth.get, scope: 'user', revision, retry, open: setAction }
  const showAssets = (show: boolean) => setParams(show ? {} : { tab: 'peminjaman' })
  const awaiting = useAdminData<{ total: number }>(props, 'list-loan?status=AWAITING_RECEIPT&limit=1', Number(assets))
  const count = awaiting.data?.total ?? awaiting.previous?.total ?? 0

  useEffect(() => {
    function refresh() {
      setRevision(value => value + 1)
    }
    window.addEventListener('focus', refresh)
    return () => window.removeEventListener('focus', refresh)
  }, [])

  return (
    <AssetPanel personal auth={auth} assets={assets} showAssets={showAssets} pendingCount={count}
      inventory={<Inventory {...props}
        renderAssets={(categoryId?: string) => <AvailableAssets key={categoryId ?? 'all'} {...props}
          categoryId={categoryId} />} />}
      loans={<MyLoans {...props} />}>
      {action && <LoanDialog action={action} auth={auth} close={() => setAction(null)} saved={retry} />}
    </AssetPanel>
  )
}

function AssetAction({ asset, open }: {
  asset: Available; open: TableProps['open']
}) {
  const { assetCode, name, loanId, startDate, receivedAt, requested } = asset
  const scheduled = loanId != null && startDate && startDate > today()
  const label = requested ? 'Sedang diajukan' : receivedAt ? 'Sedang kamu pinjam'
    : scheduled ? 'Terjadwal' : loanId != null ? 'Aset diterima' : 'Ajukan'

  return (
    <button className="request-asset" aria-label={label + ' ' + assetCode}
      disabled={requested || Boolean(receivedAt || scheduled)}
      onClick={() => loanId != null
        ? open({ loan: { id: loanId, assetName: name, assetCode } })
        : open({ asset })}>
      {label}
      {scheduled && <small>Mulai {formatDate(startDate)}</small>}
    </button>
  )
}

function AvailableAssets({ categoryId, ...props }: TableProps & { categoryId?: string }) {
  const table = useTableControls()
  const { sort, direction, sortable } = useTableSort(table)
  const code = sortable('code', 'Kode aset')
  const list = useAdminList<Available>(props, 'list-asset', table, { categoryId, sort, direction })
  return (
    <>
      <TableToolbar controls={table} unit="aset" searchLabel="Cari nama atau kode aset dan kategori">
        <button className="compact-code-sort" data-order={code.order} onClick={code.onSort}
          aria-label="Urutkan kode aset">
          {code.title}<Icon name={code.order ? 'down' : 'sort'} />
        </button>
      </TableToolbar>
      <DataTable {...list} controls={table} label="Aset tersedia" retry={props.retry}
        columns={['No', code, sortable('name', 'Nama aset'), 'Kategori', 'Aksi']}
        empty={table.query ? 'Aset tidak ditemukan.' : 'Belum ada aset yang tersedia.'}
        renderRow={(asset, number) => <>
          <td>{number}</td><td>{asset.assetCode}</td>
          <td>{asset.name}<span className="compact-info"> ({asset.assetCode})</span>
            <small className="compact-info">{asset.categoryName}</small></td>
          <td>{asset.categoryName}</td>
          <td><AssetAction asset={asset} open={props.open} /></td>
        </>} />
    </>
  )
}

function MyLoans(props: TableProps) {
  const table = useTableControls()
  const [status, setStatus] = useState('')
  const [detail, setDetail] = useState<Loan | null>(null)
  const list = useAdminList<Loan>(props, 'list-loan', table, { status })
  return (
    <section className="personal-list my-loans">
      <TableToolbar controls={table} unit="pengajuan" searchLabel="Cari pengajuan">
        <div className="admin-filters">
          <select value={status} aria-label="Status pengajuan"
            onChange={event => { setStatus(event.target.value); table.setPage(1) }}>
            <option value="">Semua status</option>
            {Object.entries(loanStatuses).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
          </select>
        </div>
      </TableToolbar>
      <DataTable {...list} label="Pengajuan saya" controls={table} retry={props.retry}
        columns={['No', 'Aset', 'Periode pinjam', 'Status', 'Aksi']}
        empty={status || table.query ? 'Pengajuan tidak ditemukan.' : 'Belum ada pengajuan.'}
        renderRow={(loan, number) => <>
          <td>{number}</td>
          <td>{loan.assetName} ({loan.assetCode})<small>{loan.categoryName}</small>
            <small className="compact-info">{formatDate(loan.startDate)} – {formatDate(loan.endDate)}</small></td>
          <td>{formatDate(loan.startDate)} – {formatDate(loan.endDate)}</td>
          <td><LoanStatus loan={loan} /></td>
          <td><div className="loan-actions">
            {loanStage(loan) === 'AWAITING_RECEIPT' &&
              <button onClick={() => props.open({ loan })}>Aset diterima</button>}
            <button className="text-action" aria-label={'Detail pengajuan ' + loan.assetCode}
              onClick={() => setDetail(loan)}><Icon name="eye" /></button>
          </div></td>
        </>} />
      {detail && <LoanDetail loan={detail} close={() => setDetail(null)} />}
    </section>
  )
}

function LoanDialog({ action, auth, close, saved }: {
  action: Action; auth: Auth; close: () => void; saved: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [saving, setSaving] = useState(false)
  const [range, setRange] = useState<DateRange>({ start: '', end: '' })
  const { start, end } = range
  const [purpose, setPurpose] = useState('')
  const notify = useToast()
  const receiving = 'loan' in action
  const name = receiving ? action.loan.assetName : action.asset.name
  const code = receiving ? action.loan.assetCode : action.asset.assetCode
  const [revision, setRevision] = useState(0)
  const retry = () => setRevision(value => value + 1)
  const schedule = useAdminData<BlockedPeriod[]>({ scope: 'user', get: auth.get, revision, retry },
    receiving ? null : 'asset-schedule?assetCode=' + encodeURIComponent(code))
  const periods = schedule.data ?? []
  const overdue = periods.some(period => period.overdue)
  const overlaps = start && periods.some(period => start <= period.endDate && (end || start) >= period.startDate)
  const blocked = !receiving && (!schedule.data || !start || !end || overdue || Boolean(overlaps))
  useEffect(() => { dialog.current?.showModal() }, [])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving || blocked) return
    if (!receiving && (start < today() || end < start || !purpose.trim())) {
      notify('error', 'Periksa periode pinjam dan isi keperluan peminjaman.')
      return
    }
    setSaving(true)
    try {
      if (receiving) await auth.patch('/user/receive-loan', { loanId: action.loan.id })
      else await auth.post('/user/add-loan', {
        assetCode: code, startDate: start, endDate: end, borrowerPurpose: purpose.trim(),
      })
      notify('success', receiving ? 'Penerimaan aset berhasil dicatat.' : 'Aset berhasil diajukan.')
      close()
      saved()
    } catch (error) {
      if (!receiving && error instanceof HttpError && error.status === 409) {
        setRange({ start: '', end: '' })
        retry()
      }
      notify('error', error instanceof Error ? error.message : 'Gagal menyimpan peminjaman.')
      setSaving(false)
    }
  }

  return (
    <dialog ref={dialog} aria-labelledby="request-title" className="add-dialog review-dialog loan-request"
      onCancel={event => { if (saving) event.preventDefault() }} onClose={close}>
      <div className="section-title">
        <h2 id="request-title">{receiving ? 'Konfirmasi penerimaan' : 'Ajukan peminjaman'}</h2>
        <button className="text-action" aria-label="Tutup" disabled={saving} onClick={close}><Icon name="close" /></button>
      </div>
      <form onSubmit={submit}>
        <p>{receiving && 'Kamu sudah menerima '}<strong>{name} ({code})</strong>{receiving && '?'}</p>
        {!receiving && <>
          {schedule.loading && <p role="status">Memeriksa jadwal aset…</p>}
          {schedule.error && <div role="alert">{schedule.error} <button type="button" onClick={retry}>Coba lagi</button></div>}
          {overdue && <p role="alert">Aset ini belum dikembalikan setelah lewat tenggat. Pengajuan bisa dibuat setelah admin mencatat pengembalian.</p>}
          {schedule.data && !overdue && <>
            <LoanCalendar schedule={periods} range={range} onChange={setRange} saving={saving} />
            {overlaps && <p role="alert">Periode ini bentrok dengan jadwal aset. Pilih tanggal lain.</p>}
          </>}
          <label>Keperluan
            <textarea required rows={2} maxLength={5000} value={purpose}
              onChange={event => setPurpose(event.target.value)} placeholder="Tulis keperluan peminjaman…" />
          </label>
        </>}
        <div className="add-actions">
          <button type="button" onClick={close} disabled={saving}>Batal</button>
          <button type="submit" disabled={saving || blocked}>{saving ? 'Menyimpan…' : receiving ? 'Ya, sudah diterima' : 'Kirim pengajuan'}</button>
        </div>
      </form>
    </dialog>
  )
}
