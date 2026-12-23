import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { Auth } from '../auth/useAuth'
import { useToast } from '../../shared/ui/useToast'
import { Icon } from './Controls'
import type { AddKind } from './AddMenu'
import { statusLockReason, type Asset, type Category } from './types'
import { useAdminData, type ListProps } from './useAdminList'

export type RowAction = { mode: 'edit' | 'delete'; row: Asset | Category }
export type InventoryAction = RowAction | { mode: 'add'; kind: AddKind }

type DialogProps = Omit<ListProps, 'get'> & {
  action: InventoryAction
  categoryId: string | null
  auth: Auth
  onSaved: () => void
  close: () => void
}

export default function InventoryDialog({ action, categoryId, auth, onSaved, close, revision, retry }: DialogProps) {
  const dialog = useRef<HTMLDialogElement>(null)
  const props = { get: auth.get, revision, retry }
  const row = action.mode === 'add' ? null : action.row
  const kind = action.mode === 'add' ? action.kind : 'assetCode' in action.row ? 'asset' : 'category'
  const query = !row ? '' : 'assetCode' in row
    ? '?assetCode=' + encodeURIComponent(row.assetCode) : '?categoryId=' + row.id
  const detail = useAdminData<Asset | Category>(props, action.mode === 'edit' ? 'detail-' + kind + query : null)
  const [saving, setSaving] = useState(false)
  const notify = useToast()
  const verb = { add: 'Tambah', edit: 'Edit', delete: 'Hapus' }[action.mode]
  const title = verb + (kind === 'asset' ? ' aset' : ' kategori')
  useEffect(() => { dialog.current?.showModal() }, [])

  async function submit(body?: object) {
    if (saving) return
    setSaving(true)
    try {
      let code: string | undefined
      if (action.mode === 'delete') await auth.remove('/admin/delete-' + kind + query)
      else if (body && action.mode === 'edit') await auth.put('/admin/update-' + kind + query, body)
      else if (body) {
        const response = await auth.post('/admin/add-' + kind, body)
        if (kind === 'asset') code = (await response.json()).assetCode
      }
      dialog.current?.close()
      const item = kind === 'asset' ? 'Aset' : 'Kategori'
      const result = { add: 'ditambahkan', edit: 'diperbarui', delete: 'dihapus' }[action.mode]
      notify('success', `${item}${code ? ' ' + code : ''} berhasil ${result}.`)
      onSaved()
    } catch (reason) {
      notify('error', reason instanceof Error ? reason.message : 'Permintaan gagal. Coba lagi.')
      setSaving(false)
    }
  }

  const cancel = () => dialog.current?.close()
  return (
    <dialog ref={dialog} className="add-dialog" aria-labelledby="inventory-title" onClose={close}
      onCancel={event => { if (saving) event.preventDefault() }}>
      <div className="section-title">
        <h2 id="inventory-title">{title}</h2>
        <button className="text-action" aria-label="Tutup" disabled={saving} onClick={cancel}>
          <Icon name="close" />
        </button>
      </div>
      {action.mode === 'delete' ? (
        <form onSubmit={event => { event.preventDefault(); submit() }}>
          <p className="delete-question">Hapus <strong>{action.row.name}</strong> ({'assetCode' in action.row
            ? action.row.assetCode : action.row.categoryCode}) dari daftar?</p>
          <div className="add-actions">
            <button type="button" disabled={saving} onClick={cancel}>Batal</button>
            <button className="confirm-delete" type="submit" disabled={saving}>{saving ? 'Menghapus…' : 'Hapus'}</button>
          </div>
        </form>
      ) : detail.loading ? <p role="status">Memuat data…</p> : detail.error ? (
        <div role="alert">{detail.error} <button className="text-action" onClick={retry}>Coba lagi</button></div>
      ) : (
        <InventoryForm {...props} asset={kind === 'asset'} categoryId={categoryId} initial={detail.data}
          saving={saving} submit={submit} cancel={cancel} />
      )}
    </dialog>
  )
}

type FormProps = ListProps & {
  asset: boolean
  categoryId: string | null
  initial?: Asset | Category
  saving: boolean
  submit: (body: object) => void
  cancel: () => void
}

function InventoryForm({ asset, categoryId, initial, saving, submit, cancel, ...props }: FormProps) {
  const notify = useToast()
  const unit = initial && 'assetCode' in initial ? initial : null
  const [choice, setChoice] = useState(unit ? String(unit.categoryId) : categoryId && categoryId !== 'all' ? categoryId : '')
  const { data, loading, error } = useAdminData<{ data: Category[] }>(props,
    asset ? 'list-category?limit=100&offset=0' : null)
  const categories = data?.data ?? []
  const missing = asset && data && choice && !categories.some(row => String(row.id) === choice)
  const lookup = useAdminData<Category>(props,
    missing ? 'detail-category?categoryId=' + encodeURIComponent(choice) : null)
  const options = lookup.data ? [...categories, lookup.data] : categories
  const selected = options.some(row => String(row.id) === choice) ? choice : ''
  const needsCategory = asset && !selected
  const preview = useAdminData<{ assetCode: string }>(props,
    asset && !unit && selected ? 'generate-asset-code?categoryId=' + selected : null)
  const [enabled, setEnabled] = useState(unit ? Boolean(unit.status) : true)
  const lockReason = statusLockReason(unit)

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving || needsCategory) return
    const form = new FormData(event.currentTarget)
    const name = String(form.get('name')).trim()
    const code = String(form.get('categoryCode') ?? '').trim()
    if (!name || (!asset && !code)) {
      notify('error', asset ? 'Nama aset wajib diisi.' : 'Kode dan nama kategori wajib diisi.')
      return
    }
    submit(asset ? { categoryId: Number(selected), name, status: enabled ? 1 : 0 }
      : { categoryCode: code, name })
  }

  return (
    <form onSubmit={save} noValidate>
      {asset && (
        <>
          {error || lookup.error ? (
            <div role="alert">{error || lookup.error} <button type="button" className="text-action" onClick={props.retry}>Coba lagi</button></div>
          ) : (
            <label>Kategori
              <select name="categoryId" required disabled={saving || loading || lookup.loading}
                value={selected} onChange={event => setChoice(event.target.value)}>
                <option value="" disabled>
                  {loading || lookup.loading ? 'Memuat kategori…' : options.length ? 'Pilih kategori' : 'Tidak ada pilihan'}
                </option>
                {options.map(row => <option key={row.id} value={row.id}>{row.name} ({row.categoryCode})</option>)}
              </select>
            </label>
          )}
          <label>{unit ? 'Kode aset' : 'Kode aset otomatis'}
            <input readOnly value={unit?.assetCode ?? preview.data?.assetCode ?? ''}
              placeholder={needsCategory ? 'Pilih kategori terlebih dahulu' : preview.loading ? 'Memuat kode…' : 'Dibuat saat disimpan'} />
          </label>
        </>
      )}
      {!asset && (
        <label>Kode kategori
          <input name="categoryCode" defaultValue={initial && 'categoryCode' in initial ? initial.categoryCode : ''}
            required disabled={saving} maxLength={255} placeholder="Contoh LT" />
        </label>
      )}
      <label>{asset ? 'Nama aset' : 'Nama kategori'}
        <input name="name" defaultValue={initial?.name} required disabled={saving || needsCategory} maxLength={255}
          placeholder={asset ? 'Contoh Lenovo ThinkPad E14' : 'Contoh Laptop'} />
      </label>
      {asset && (
        <label className="asset-status" title={lockReason}>
          Status aset
          <span aria-hidden="true">{enabled ? 'Aktif' : 'Nonaktif'}</span>
          <input type="checkbox" role="switch" name="status" checked={enabled}
            aria-describedby={lockReason ? 'asset-status-reason' : undefined}
            disabled={saving || needsCategory || Boolean(lockReason)} onChange={event => setEnabled(event.target.checked)} />
        </label>
      )}
      {lockReason && <p id="asset-status-reason">{lockReason}</p>}
      <div className="add-actions">
        <button type="button" disabled={saving} onClick={cancel}>Batal</button>
        <button type="submit" disabled={saving || needsCategory}>{saving ? 'Menyimpan…' : 'Simpan'}</button>
      </div>
    </form>
  )
}
