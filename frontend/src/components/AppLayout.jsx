import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import BrandLogo from './BrandLogo'

export default function AppLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const onLogout = () => {
    logout()
    navigate('/login')
  }

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <BrandLogo variant="sidebar" />
          <div className="brand-meta">
            <strong>Divine Campus Infotech</strong>
            <p>{user?.tenantName || user?.tenantId}</p>
          </div>
        </div>
        <nav>
          <NavLink to="/" end>Dashboard</NavLink>
          <NavLink to="/students">Students</NavLink>
          <NavLink to="/courses">Courses</NavLink>
          <NavLink to="/activity">Activity</NavLink>
          <NavLink to="/assistant">AI Assistant</NavLink>
          {['SUPER_ADMIN', 'TENANT_ADMIN'].includes(user?.role) && <NavLink to="/users">Users</NavLink>}
          {user?.role === 'SUPER_ADMIN' && <NavLink to="/tenants">Tenants</NavLink>}
          <NavLink to="/account">Password</NavLink>
        </nav>
        <button className="ghost-btn" onClick={onLogout}>Sign out</button>
      </aside>
      <main className="content">
        <header className="topbar">
          <div>
            <p className="eyebrow">Signed in</p>
            <h1>{user?.name}</h1>
          </div>
          <div className="pill-row">
            <span className="pill">{user?.role}</span>
            <span className="pill muted">{user?.tenantId}</span>
          </div>
        </header>
        <Outlet />
      </main>
    </div>
  )
}
