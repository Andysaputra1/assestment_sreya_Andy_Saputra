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
import AssetPanel from './AssetPanel'
import './UserPage.css'

type Available = Pick<Asset, 'assetCode' | 'name' | 'categoryName' | 'requested'> & {
  loanId: number | null
  startDate: string | null
  receivedAt: string | null
}
type Period = { startDate: string; endDate: string }
type Action = { asset: Available; period?: Period } | { loan: Pick<Loan, 'id' | 'assetName' | 'assetCode'> }
type TableProps = ListProps & { scope: 'user'; open: (action: Action) => void }

export default function UserPage({ auth }: { auth: Auth }) {
  const [params, setParams] = useSearchParams()
  const assets = params.get('tab') !== 'peminjaman'
  const [action, setAction] = useState<Action | null>(null)
  const [period, setPeriod] = useState<Period>()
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
      action={<PeriodFilter period={period} apply={setPeriod} />}
      inventory={<Inventory key={period ? period.startDate + '/' + period.endDate : 'current'} {...props} period={period}
        renderAssets={(categoryId?: string) => <AvailableAssets key={categoryId ?? 'all'} {...props}
          categoryId={categoryId} period={period} />} />}
      loans={<MyLoans {...props} />}>
      {action && <LoanDialog action={action} auth={auth} close={() => setAction(null)}
        saved={submitted => {
          if (period && submitted) setPeriod(submitted)
          retry()
        }} />}
    </AssetPanel>
  )
}

function PeriodFilter({ period, apply }: { period?: Period; apply: (period?: Period) => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [start, setStart] = useState(today)
  const [end, setEnd] = useState('')

  function open() {
    setStart(period?.startDate ?? today())
    setEnd(period?.endDate ?? '')
    dialog.current?.showModal()
  }

  return (
    <div className="period-filter">
      <button onClick={open} aria-haspopup="dialog">
        <Icon name="calendar" />
        {period ? formatDate(period.startDate) + ' – ' + formatDate(period.endDate) : 'Periode pinjam'}
      </button>
      {period && <button className="text-action" aria-label="Hapus filter periode" onClick={() => apply()}>
        <Icon name="close" />
      </button>}
      <dialog ref={dialog} className="add-dialog" aria-labelledby="period-title">
        <div className="section-title">
          <h2 id="period-title">Periode pinjam</h2>
          <button className="text-action" aria-label="Tutup" onClick={() => dialog.current?.close()}><Icon name="close" /></button>
        </div>
        <form onSubmit={event => {
          event.preventDefault()
          apply({ startDate: start, endDate: end })
          dialog.current?.close()
        }}>
          <PeriodFields start={start} end={end} setStart={setStart} setEnd={setEnd} />
          <div className="add-actions">
            <button type="button" onClick={() => dialog.current?.close()}>Batal</button>
            <button type="submit">Terapkan</button>
          </div>
        </form>
      </dialog>
    </div>
  )
}

function PeriodFields({ start, end, setStart, setEnd }: {
  start: string; end: string; setStart: (value: string) => void; setEnd: (value: string) => void
}) {
  return <>
    <label>Tanggal pinjam
      <input type="date" required min={today()} max="9999-12-31" value={start}
        onChange={event => setStart(event.target.value)} />
    </label>
    <label>Rencana kembali
      <input type="date" required min={start || today()} max="9999-12-31" value={end}
        onChange={event => setEnd(event.target.value)} />
    </label>
  </>
}

function AssetAction({ asset, period, open }: {
  asset: Available; period?: Period; open: TableProps['open']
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
        : open({ asset, period })}>
      {label}
      {scheduled && <small>Mulai {formatDate(startDate)}</small>}
    </button>
  )
}

function AvailableAssets({ categoryId, period, ...props }: TableProps & { categoryId?: string; period?: Period }) {
  const table = useTableControls()
  const { sort, direction, sortable } = useTableSort(table)
  const code = sortable('code', 'Kode aset')
  const list = useAdminList<Available>(props, 'list-asset', table, { categoryId, sort, direction, ...period })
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
          <td><AssetAction asset={asset} period={period} open={props.open} /></td>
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
  action: Action; auth: Auth; close: () => void; saved: (submitted?: Period) => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [saving, setSaving] = useState(false)
  const period = 'asset' in action ? action.period : undefined
  const [start, setStart] = useState(() => period?.startDate ?? today())
  const [end, setEnd] = useState(period?.endDate ?? '')
  const [purpose, setPurpose] = useState('')
  const notify = useToast()
  const receiving = 'loan' in action
  const name = receiving ? action.loan.assetName : action.asset.name
  const code = receiving ? action.loan.assetCode : action.asset.assetCode
  useEffect(() => { dialog.current?.showModal() }, [])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving) return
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
      saved(receiving ? undefined : { startDate: start, endDate: end })
    } catch (error) {
      notify('error', error instanceof Error ? error.message : 'Gagal menyimpan peminjaman.')
      setSaving(false)
    }
  }

  return (
    <dialog ref={dialog} aria-labelledby="request-title" className="add-dialog review-dialog"
      onCancel={event => { if (saving) event.preventDefault() }} onClose={close}>
      <div className="section-title">
        <h2 id="request-title">{receiving ? 'Konfirmasi penerimaan' : 'Ajukan peminjaman'}</h2>
        <button className="text-action" aria-label="Tutup" disabled={saving} onClick={close}><Icon name="close" /></button>
      </div>
      <form onSubmit={submit}>
        <p>{receiving && 'Kamu sudah menerima '}<strong>{name} ({code})</strong>{receiving && '?'}</p>
        {!receiving && <>
          <PeriodFields start={start} end={end} setStart={setStart} setEnd={setEnd} />
          <label>Keperluan
            <textarea required rows={4} maxLength={5000} value={purpose}
              onChange={event => setPurpose(event.target.value)} placeholder="Tulis keperluan peminjaman…" />
          </label>
        </>}
        <div className="add-actions">
          <button type="button" onClick={close} disabled={saving}>Batal</button>
          <button type="submit" disabled={saving}>{saving ? 'Menyimpan…' : receiving ? 'Ya, sudah diterima' : 'Kirim pengajuan'}</button>
        </div>
      </form>
    </dialog>
  )
}
