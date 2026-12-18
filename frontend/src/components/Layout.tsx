import { CalendarDays, ChevronDown, Compass, LayoutDashboard, LogIn, LogOut, Menu, Ticket, X } from 'lucide-react'
import { useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import type { Role } from '../types'

export function AppLayout() {
  const { user, logout } = useAuth()
  const [open, setOpen] = useState(false)
  const links = user?.role === 'ADMIN'
    ? [{ to: '/admin/moderation', label: 'Moderation', icon: LayoutDashboard }]
    : user?.role === 'ORGANISER'
      ? [{ to: '/organiser/dashboard', label: 'Dashboard', icon: LayoutDashboard }, { to: '/organiser/events/new', label: 'Create event', icon: CalendarDays }]
      : [{ to: '/events', label: 'Find events', icon: Compass }, ...(user ? [{ to: '/tickets', label: 'My tickets', icon: Ticket }] : [])]
  return <div className="app-shell">
    <header className="topbar">
      <Link className="brand" to="/"><span className="brand-mark">f</span><span>Festora<span className="brand-dot">.</span></span></Link>
      <nav className={`main-nav ${open ? 'nav-open' : ''}`}>
        {links.map(item => <NavLink key={item.to} to={item.to} onClick={() => setOpen(false)} className={({ isActive }) => isActive ? 'nav-link active' : 'nav-link'}><item.icon size={16}/>{item.label}</NavLink>)}
        {!user && <NavLink className="nav-link mobile-only" to="/organiser/dashboard" onClick={() => setOpen(false)}>Organize</NavLink>}
      </nav>
      <div className="top-actions">
        {!user && <Link className="quiet-link organize-link" to="/register">Host an event</Link>}
        {user ? <div className="user-menu"><span className="avatar">{user.name.slice(0, 1).toUpperCase()}</span><span className="user-name">{user.name.split(' ')[0]}</span><ChevronDown size={14}/><button aria-label="Sign out" className="icon-button" onClick={() => void logout()}><LogOut size={17}/></button></div> : <Link className="button button-dark button-small" to="/login"><LogIn size={15}/>Sign in</Link>}
        <button className="icon-button mobile-menu" aria-label={open ? 'Close menu' : 'Open menu'} onClick={() => setOpen(!open)}>{open ? <X/> : <Menu/>}</button>
      </div>
    </header>
    <main><Outlet/></main>
    <footer className="site-footer"><Link className="brand brand-footer" to="/"><span className="brand-mark">f</span><span>Festora<span className="brand-dot">.</span></span></Link><span>Make room for more good times.</span><div><Link to="/events">Explore events</Link><Link to="/register">Host an event</Link><Link to="/login">Sign in</Link></div><small>© {new Date().getFullYear()} Festora</small></footer>
  </div>
}

export function RequireRole({ children, roles }: { children: React.ReactNode; roles?: Role[] }) {
  const { user } = useAuth()
  if (!user) return <div className="auth-gate"><div className="gate-icon"><LogIn/></div><h2>Sign in to continue</h2><p>Your next great experience is just a moment away.</p><Link className="button button-dark" to="/login">Sign in</Link></div>
  if (roles && !roles.includes(user.role)) return <div className="auth-gate"><h2>This space is for {roles.join(' or ').toLowerCase()} accounts</h2><p>Sign in with an account that has access to this workspace.</p><Link className="button button-dark" to="/">Back to Festora</Link></div>
  return <>{children}</>
}

export function PageTitle({ eyebrow, title, subtitle, action }: { eyebrow?: string; title: string; subtitle?: string; action?: React.ReactNode }) {
  return <div className="page-title"><div>{eyebrow && <div className="eyebrow">{eyebrow}</div>}<h1>{title}</h1>{subtitle && <p>{subtitle}</p>}</div>{action && <div className="page-title-action">{action}</div>}</div>
}

export function Loading({ label = 'Loading Festora…' }: { label?: string }) { return <div className="loading-state"><span className="spinner"/>{label}</div> }
export function ErrorState({ message, retry }: { message: string; retry?: () => void }) { return <div className="error-state"><strong>We couldn’t load this yet.</strong><span>{message}</span>{retry && <button className="button button-outline" onClick={retry}>Try again</button>}</div> }
export function Pill({ children, tone = 'neutral' }: { children: React.ReactNode; tone?: 'neutral' | 'green' | 'pink' | 'amber' }) { return <span className={`pill pill-${tone}`}>{children}</span> }
