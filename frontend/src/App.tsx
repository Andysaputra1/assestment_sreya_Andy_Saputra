import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router'
import { useAuth } from './features/auth/useAuth'
import AdminPage from './pages/AdminPage'
import UserPage from './pages/UserPage'
import LoginPage from './pages/LoginPage'
import Footer from './shared/ui/Footer'

export default function App() {
  const auth = useAuth()
  const location = useLocation()
  const isAdmin = auth.user?.role === 'admin'
  const home = isAdmin ? '/management-aset' : '/peminjaman-aset'
  const from = location.state?.from
  const afterLogin = typeof from === 'string' && from.split('?')[0] === home ? from : home
  const login = <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />

  return (
    <>
      {auth.checking ? (
        <main className="session-check">
          <span role="status">Memeriksa sesi…</span>
        </main>
      ) : (
        <Routes>
          <Route path="/login" element={auth.user ? <Navigate to={afterLogin} replace /> : <LoginPage auth={auth} />} />
          <Route element={auth.user ? <Outlet /> : login}>
            <Route path="/peminjaman-aset" element={isAdmin ? <Navigate to={home} replace /> : <UserPage auth={auth} />} />
            <Route path="/management-aset" element={isAdmin ? <AdminPage auth={auth} /> : <Navigate to={home} replace />} />
          </Route>
          <Route path="*" element={<Navigate to={auth.user ? home : '/login'} replace />} />
        </Routes>
      )}
      <Footer />
    </>
  )
}
