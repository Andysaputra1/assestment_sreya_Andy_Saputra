import { useState, type ReactNode } from 'react'
import { NavLink } from 'react-router'
import type { Auth } from '../features/auth/useAuth'
import { Icon } from '../features/admin/Controls'
import './AdminPage.css'

type PanelProps = {
  auth: Auth
  personal?: boolean
  assets: boolean
  showAssets: (show: boolean) => void
  pendingCount?: number
  action?: ReactNode
  inventory: ReactNode
  loans: ReactNode
  children?: ReactNode
}

export default function AssetPanel({ auth, personal, assets, showAssets, pendingCount = 0,
  action, inventory, loans, children }: PanelProps) {
  const [menuOpen, setMenuOpen] = useState(false)
  const title = personal ? 'Peminjaman Aset' : 'Manajemen Aset'
  const role = personal ? 'User' : 'Admin'
  const description = personal
    ? (assets ? 'Pilih aset untuk mengajukan peminjaman.' : 'Pantau pengajuan dan konfirmasi saat aset sudah kamu terima.')
    : (assets ? 'Lihat daftar aset dan statusnya berdasarkan kategori.' : 'Lihat semua pengajuan peminjaman dan riwayat pengembalian.')

  return (
    <div className="admin">
      <header className="admin-header">
        <button className="menu-toggle text-action" aria-label={'Menu ' + role} aria-expanded={menuOpen}
          aria-controls="admin-sidebar" onClick={() => setMenuOpen(!menuOpen)}>
          <Icon name={menuOpen ? 'close' : 'menu'} />
        </button>
        <img src="/app-management-aset.svg" width="213" height="19" alt="APP | MANAGEMENT ASET" />
        <div className="admin-account">
          <span>{auth.user?.username}</span>
          <button className="text-action" onClick={auth.signOut} disabled={auth.pending}>
            <Icon name="logout" />Logout
          </button>
        </div>
      </header>
      <nav id="admin-sidebar" className={menuOpen ? 'sidebar visible' : 'sidebar'} aria-label={'Panel ' + role}>
        <div className="sidebar-title">PANEL {role.toUpperCase()}</div>
        <NavLink to={personal ? '/peminjaman-aset' : '/management-aset'} onClick={() => setMenuOpen(false)}>
          <Icon name="assets" />{title}
        </NavLink>
      </nav>
      <main>
        <div className="admin-heading">
          <div>
            <h1>{title}</h1>
            <p>{description}</p>
          </div>
          {assets && action}
        </div>
        <div className="admin-tabs" role="tablist" aria-label={title}
          onKeyDown={event => {
            if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return
            event.preventDefault()
            const first = event.key === 'Home' || (event.key !== 'End' && !assets)
            const tabs = event.currentTarget.querySelectorAll('button')
            tabs[first ? 0 : 1].focus()
            showAssets(first)
          }}>
          <button role="tab" id="assets-tab" aria-controls="assets-panel" aria-selected={assets}
            tabIndex={assets ? 0 : -1} onClick={() => showAssets(true)}>
            <Icon name="assets" />{personal ? 'Aset Tersedia' : 'Kelola Aset'}
          </button>
          <button role="tab" id="loans-tab" aria-controls="loans-panel" aria-selected={!assets}
            tabIndex={assets ? -1 : 0} onClick={() => showAssets(false)}>
            <Icon name="loans" />{personal ? 'Pengajuan Saya' : 'Pengajuan Peminjaman'}
            {pendingCount > 0 && (
              <span className="pending-count" aria-live="polite" aria-label={personal
                ? `${pendingCount} aset menunggu penerimaan` : `${pendingCount} pengajuan belum diproses`}>
                {pendingCount}
              </span>
            )}
          </button>
        </div>
        <div role="tabpanel" id="assets-panel" aria-labelledby="assets-tab" hidden={!assets}>
          {assets && inventory}
        </div>
        <div role="tabpanel" id="loans-panel" aria-labelledby="loans-tab" hidden={assets}>
          {!assets && loans}
        </div>
      </main>
      {children}
    </div>
  )
}
