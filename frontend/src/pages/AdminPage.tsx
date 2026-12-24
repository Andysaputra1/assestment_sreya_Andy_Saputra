import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import type { Auth } from '../features/auth/useAuth'
import AssetPanel from './AssetPanel'
import AddMenu from '../features/admin/AddMenu'
import InventoryDialog, { type InventoryAction } from '../features/admin/InventoryDialog'
import Inventory from '../features/admin/Inventory'
import LoanList from '../features/admin/LoanList'
import { useAdminData } from '../features/admin/useAdminList'

export default function AdminPage({ auth }: { auth: Auth }) {
  const [action, setAction] = useState<InventoryAction | null>(null)
  const [revision, setRevision] = useState(0)
  const [params, setParams] = useSearchParams()
  const assets = params.get('tab') !== 'peminjaman'
  const retry = () => setRevision(value => value + 1)
  const pending = useAdminData<{ total: number }>({ get: auth.get, revision, retry },
    'list-loan?status=PENDING&limit=1', Number(assets))
  const pendingCount = pending.data?.total ?? pending.previous?.total ?? 0

  useEffect(() => {
    function refresh() {
      setRevision(value => value + 1)
    }
    window.addEventListener('focus', refresh)
    return () => window.removeEventListener('focus', refresh)
  }, [])

  function saved() {
    if (action?.mode === 'delete' && 'id' in action.row) {
      const id = String(action.row.id)
      const next = new URLSearchParams(params)
      if (params.get('kategori') === id) next.delete('kategori')
      if (params.get('terakhir') === id) next.delete('terakhir')
      setParams(next, { replace: true })
    }
    retry()
  }

  function showAssets(show: boolean) {
    if (assets === show) return
    const next = new URLSearchParams(params)
    if (show) next.delete('tab')
    else next.set('tab', 'peminjaman')
    next.delete('assetCode')
    setParams(next)
  }

  return (
    <AssetPanel auth={auth} assets={assets} showAssets={showAssets} pendingCount={pendingCount}
      action={<AddMenu onSelect={kind => setAction({ mode: 'add', kind })} />}
      inventory={<Inventory get={auth.get} patch={auth.patch} revision={revision} retry={retry} onAction={setAction} />}
      loans={<LoanList get={auth.get} patch={auth.patch} revision={revision} retry={retry} />}>
      {assets && action && (
        <InventoryDialog action={action} close={() => setAction(null)} categoryId={params.get('kategori')}
          auth={auth} onSaved={saved} revision={revision} retry={retry} />
      )}
    </AssetPanel>
  )
}
