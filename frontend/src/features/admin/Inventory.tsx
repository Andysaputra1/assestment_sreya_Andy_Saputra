import { useEffect, useRef, useState, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import type { Auth } from '../auth/useAuth'
import { useToast } from '../../shared/ui/useToast'
import { DataTable, Icon, TableToolbar } from './Controls'
import { LoanHistory } from './LoanList'
import { useTableControls, useTableSort } from './useTableControls'
import { useAdminData, useAdminList, type ListProps } from './useAdminList'
import { statusLockReason, type Asset, type Category } from './types'
import type { RowAction } from './InventoryDialog'

type InventoryProps = ListProps & { patch: Auth['patch']; onAction: (action: RowAction) => void }

type UserInventoryProps = ListProps & {
  scope: 'user'
  period?: { startDate: string; endDate: string }
  renderAssets: (categoryId?: string) => ReactNode
}

function RowActions({ row, onAction, onHistory }: {
  row: Category | Asset
  onAction: InventoryProps['onAction']
  onHistory?: () => void
}) {
  const label = 'assetCode' in row ? 'aset ' + row.assetCode : `kategori ${row.name} (${row.categoryCode})`
  return (
    <div className="row-actions">
      <button className="text-action" title="Edit" aria-label={'Edit ' + label}
        onClick={() => onAction({ mode: 'edit', row })}><Icon name="pencil" /></button>
      <button className="text-action delete-action" title="Hapus" aria-label={'Hapus ' + label}
        onClick={() => onAction({ mode: 'delete', row })}><Icon name="trash" /></button>
      {onHistory && 'assetCode' in row && (
        <button className="text-action" aria-label={`Riwayat peminjaman ${row.assetCode}`}
          title="Riwayat peminjaman" onClick={onHistory}><Icon name="history" /></button>
      )}
    </div>
  )
}

export default function Inventory(props: InventoryProps | UserInventoryProps) {
  const personal = 'renderAssets' in props
  const period = personal ? props.period : undefined
  const [params, setParams] = useSearchParams()
  const categoryPanel = useRef<HTMLElement>(null)
  const assetPanel = useRef<HTMLElement>(null)
  const selection = params.get('kategori')
  const all = selection === 'all'
  const lastCategory = all ? params.get('terakhir') : selection
  const categoryId = lastCategory && /^[1-9]\d*$/.test(lastCategory) ? lastCategory : undefined

  function setSelection(id: number | 'all' | null) {
    const next = new URLSearchParams()
    if (id !== null) next.set('kategori', String(id))
    if (id === 'all' && categoryId) next.set('terakhir', categoryId)
    setParams(next)
    if (id === null && window.matchMedia('(max-width: 760px)').matches) {
      categoryPanel.current?.scrollIntoView({ block: 'start' })
    }
  }
  useEffect(() => {
    if (selection && window.matchMedia('(max-width: 760px)').matches) {
      assetPanel.current?.scrollIntoView({ block: 'start' })
    }
  }, [selection])
  const table = useTableControls()
  const { sort, direction, sortable } = useTableSort(table)
  const { rows, total, loading, error } = useAdminList<Category>(props, 'list-category', table, { sort, direction, ...period })

  const visible = rows.find(row => String(row.id) === categoryId)
  // A bookmarked category may be outside the visible page.
  const query = new URLSearchParams(period)
  if (categoryId) query.set('categoryId', categoryId)
  const lookup = useAdminData<Category>(props, categoryId && !visible && !loading && !error
    ? 'detail-category?' + query : null)
  const selected = visible ?? lookup.data
  const active = all ? undefined : selected
  const selectedId = all ? undefined : categoryId

  return (
    <div className={personal ? 'inventory user-inventory' : 'inventory'}>
      <section className="category-panel" aria-label="Kategori aset" ref={categoryPanel}>
        <TableToolbar controls={table} unit="kategori" searchLabel="Cari kode atau nama kategori" />
        <DataTable controls={table} label="Daftar kategori" rows={rows} total={total}
          loading={loading} error={error} retry={props.retry}
          empty={table.query ? 'Kategori tidak ditemukan.' : personal ? 'Belum ada aset tersedia.' : 'Belum ada kategori aset.'}
          columns={[sortable('code', 'Kode'), sortable('name', 'Nama kategori'), sortable('assetCount', 'Aset'), ...(personal ? [] : ['Aksi']), '']}
          renderRow={category => (
            <>
              <td>{category.categoryCode}</td>
              <td>
                <button aria-pressed={category === active} aria-controls="category-assets"
                  aria-label={`${category.name} (${category.categoryCode})`}
                  onClick={() => setSelection(category === active ? null : category.id)}>
                  {category.name}
                </button>
              </td>
              <td>{category.assetCount === 0 ? '-' : `${category.assetCount} Unit`}</td>
              {!personal && <td><RowActions row={category} onAction={props.onAction} /></td>}
              <td className="category-arrow" aria-hidden="true"><Icon name="next" /></td>
            </>
          )} />
      </section>

      <section className="asset-panel" id="category-assets" aria-label="Daftar aset" ref={assetPanel}>
        <div className="asset-switch" role="group" aria-label="Tampilan aset">
          <button aria-pressed={all} onClick={() => !all && setSelection('all')}>Semua aset</button>
          {selected && (
            <button aria-pressed={!all} onClick={() => all && setSelection(selected.id)}>
              Aset {selected.name} ({selected.categoryCode})
            </button>
          )}
          {(all || categoryId) && (
            <button className="text-action" aria-label="Tutup" onClick={() => setSelection(null)}>
              <Icon name="close" /><span>Tutup</span>
            </button>
          )}
        </div>
        {all || categoryId ? (
          personal ? props.renderAssets(selectedId) : <AssetList key={selection} {...props} categoryId={selectedId} />
        ) : (
          <div className="asset-prompt" role="status">
            <Icon name="assets" />
            <p>Pilih kategori atau klik <strong>Semua aset</strong> untuk melihat daftar aset.</p>
          </div>
        )}
      </section>
    </div>
  )
}

function AssetList({ categoryId, patch, ...props }: InventoryProps & { categoryId?: string }) {
  const table = useTableControls()
  const [params, setParams] = useSearchParams()
  const { sort, direction, sortable, resetSort } = useTableSort(table)
  const codeColumn = sortable('code', 'Kode aset')
  const [availability, setAvailability] = useState('')
  const [status, setStatus] = useState('')
  const [history, setHistory] = useState<Asset | null>(null)
  const notify = useToast()
  const { rows, total, loading, error, reload } = useAdminList<Asset>(props, 'list-asset', table,
    { categoryId, availability, status, sort, direction })

  function openRequests(assetCode: string) {
    const next = new URLSearchParams(params)
    next.set('tab', 'peminjaman')
    next.set('assetCode', assetCode)
    setParams(next)
  }

  async function changeStatus(assetCode: string, enabled: boolean) {
    try {
      await patch('/admin/update-asset-status', { assetCode, status: enabled ? 1 : 0 })
      notify('success', `Aset ${assetCode} berhasil ${enabled ? 'diaktifkan' : 'dinonaktifkan'}.`)
      reload()
      return true
    } catch (reason) {
      const message = reason instanceof Error ? reason.message : 'Coba lagi.'
      notify('error', `Status ${assetCode} gagal disimpan. ${message}`)
      return false
    }
  }

  return (
    <>
      <TableToolbar controls={table} unit="aset" searchLabel="Cari nama atau kode aset dan kategori">
        <div className="admin-filters">
          <select className="availability-filter" aria-label="Ketersediaan aset" value={availability}
            onChange={event => { setAvailability(event.target.value); table.setPage(1) }}>
            <option value="">Semua ketersediaan</option>
            <option value="AVAILABLE">Kosong</option>
            <option value="REQUESTED">Diajukan</option>
            <option value="AWAITING_RECEIPT">Menunggu penerimaan</option>
            <option value="BORROWED">Dipinjam</option>
          </select>
          <select aria-label="Status aset" value={status}
            onChange={event => { setStatus(event.target.value); table.setPage(1) }}>
            <option value="">Semua status</option>
            <option value="1">Aktif</option>
            <option value="0">Nonaktif</option>
          </select>
          <button className="compact-code-sort" data-order={codeColumn.order} onClick={codeColumn.onSort}
            aria-label={`Urutkan kode aset ${codeColumn.order === 'ascending' ? 'menurun' : 'menaik'}`}>
            {codeColumn.title}<Icon name={codeColumn.order ? 'down' : 'sort'} />
          </button>
          <button onClick={() => { setAvailability(''); setStatus(''); table.changeSearch(''); resetSort() }}>Reset</button>
        </div>
      </TableToolbar>
      <DataTable controls={table} label="Daftar aset" rows={rows} total={total}
        loading={loading} error={error} retry={props.retry}
        empty={table.query || availability || status ? 'Tidak ada aset yang cocok.' : 'Belum ada aset di sini.'}
        columns={['No', codeColumn, sortable('name', 'Nama aset'), 'Kategori',
          'Ketersediaan', 'Status', 'Aksi']}
        renderRow={(asset, number) => (
          <>
            <td>{number}</td><td>{asset.assetCode}</td>
            <td>{asset.name}<span className="compact-info"> ({asset.assetCode})</span>
              <small className="compact-info">{asset.categoryName}</small></td>
            <td>{asset.categoryName}</td>
            <td>
              {asset.borrowed ? <span className="badge borrowed">Dipinjam</span> :
                asset.awaitingReceipt ? <span className="badge AWAITING_RECEIPT">Menunggu penerimaan</span> :
                asset.requested ? (
                <button className="badge requested" title={`Lihat pengajuan ${asset.assetCode} yang menunggu persetujuan`}
                  onClick={() => openRequests(asset.assetCode)}>Diajukan<Icon name="next" /></button>
              ) : <span className="badge">Kosong</span>}
            </td>
            <td><AssetStatus key={asset.status} asset={asset} onChange={changeStatus} /></td>
            <td><RowActions row={asset} onAction={props.onAction} onHistory={() => setHistory(asset)} /></td>
          </>
        )} />
      {history && <LoanHistory {...props} asset={history} close={() => setHistory(null)} />}
    </>
  )
}

function AssetStatus({ asset, onChange }: {
  asset: Asset
  onChange: (code: string, enabled: boolean) => Promise<boolean>
}) {
  const [enabled, setEnabled] = useState(Boolean(asset.status))
  const [saving, setSaving] = useState(false)
  const lockReason = statusLockReason(asset)

  async function toggle(next: boolean) {
    setEnabled(next)
    setSaving(true)
    if (!await onChange(asset.assetCode, next)) setEnabled(!next)
    setSaving(false)
  }

  return (
    <label className="asset-status" title={lockReason ?? (enabled ? 'Aktif' : 'Nonaktif')}>
      <input type="checkbox" role="switch" aria-label={`Status ${asset.name} (${asset.assetCode})`}
        aria-description={lockReason} checked={enabled} disabled={saving || Boolean(lockReason)}
        onChange={event => toggle(event.target.checked)} />
    </label>
  )
}
