import { ArrowLeft, ArrowRight, Eye, EyeOff, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth/AuthContext'

export function AuthPage({ mode = 'login' }: { mode?: 'login' | 'register' }) {
  const isRegister = mode === 'register', [name, setName] = useState(''), [email, setEmail] = useState(''), [password, setPassword] = useState(''), [role, setRole] = useState<'ATTENDEE' | 'ORGANISER'>('ATTENDEE')
  const [show, setShow] = useState(false), [error, setError] = useState(''), [message, setMessage] = useState(''), [busy, setBusy] = useState(false)
  const { login } = useAuth(), navigate = useNavigate(), location = useLocation()
  async function submit(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(''); setMessage('')
    try {
      if (isRegister) { await api.register(name, email, password, role); setMessage('Your account is ready. Check your email to verify your address, then sign in.') }
      else { const signedIn = await login(email, password); const from = (location.state as { from?: string } | null)?.from; navigate(from || (signedIn.role === 'ORGANISER' ? '/organiser/dashboard' : signedIn.role === 'ADMIN' ? '/admin/moderation' : '/events'), { replace: true }) }
    } catch (e) { setError(e instanceof Error ? e.message : 'Please try again.') }
    finally { setBusy(false) }
  }
  return <div className="auth-page"><div className="auth-art"><Link className="brand" to="/"><span className="brand-mark">f</span><span>Festora<span className="brand-dot">.</span></span></Link><div className="auth-art-copy"><span className="hero-kicker"><Sparkles size={14}/> FIND YOUR KIND OF PEOPLE</span><h1>Go where<br/>you <em>feel more.</em></h1><p>Gather around the things you love. The rest tends to follow.</p></div><div className="auth-art-note">✳ &nbsp; Make room for more good times.</div></div>
    <div className="auth-form-side"><Link to="/" className="back-link"><ArrowLeft size={15}/> Back to Festora</Link><form className="auth-form" onSubmit={e => void submit(e)}><span className="eyebrow">{isRegister ? 'YOUR NEXT CHAPTER' : 'WELCOME BACK'}</span><h2>{isRegister ? 'Come on in.' : 'Good to see you.'}</h2><p>{isRegister ? 'Create your account, find an experience, and bring your people along.' : 'Sign in to pick up where your next great plan begins.'}</p>
      {isRegister && <><label>Your name<input required maxLength={100} value={name} onChange={e => setName(e.target.value)} placeholder="Alex Morgan"/></label><label>I’m here as<select value={role} onChange={e => setRole(e.target.value as typeof role)}><option value="ATTENDEE">An attendee</option><option value="ORGANISER">An event organiser</option></select></label></>}
      <label>Email address<input required type="email" autoComplete="email" value={email} onChange={e => setEmail(e.target.value)} placeholder="you@example.com"/></label><label>Password<div className="password-input"><input required type={show ? 'text' : 'password'} autoComplete={isRegister ? 'new-password' : 'current-password'} minLength={8} maxLength={72} value={password} onChange={e => setPassword(e.target.value)} placeholder="At least 8 characters"/><button type="button" aria-label="Toggle password visibility" onClick={() => setShow(!show)}>{show ? <EyeOff size={17}/> : <Eye size={17}/>}</button></div></label>
      {error && <div className="inline-error">{error}</div>}{message && <div className="success-message"><Sparkles size={17}/>{message}</div>}<button className="button button-dark button-wide" disabled={busy}>{busy ? 'One moment…' : isRegister ? 'Create account' : 'Sign in'}<ArrowRight size={16}/></button><div className="auth-switch">{isRegister ? 'Already with Festora?' : 'New to Festora?'} <Link to={isRegister ? '/login' : '/register'}>{isRegister ? 'Sign in' : 'Create an account'}</Link></div>
    </form></div></div>
}
