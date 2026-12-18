import { ArrowLeft, ArrowRight, CalendarDays, Check, Clock3, MapPin, Minus, Plus, ShieldCheck, Star, Users } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth/AuthContext'
import { ErrorState, Loading, Pill } from '../components/Layout'
import type { Availability, EventItem } from '../types'
import type { Review } from '../types'

export function EventDetailPage() {
  const { id = '' } = useParams(), eventId = Number(id), { user } = useAuth(), navigate = useNavigate(), location = useLocation()
  const [event, setEvent] = useState<EventItem | null>(null), [availability, setAvailability] = useState<Availability | null>(null)
  const [reviews, setReviews] = useState<Review[]>([])
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [submitting, setSubmitting] = useState(false), [done, setDone] = useState('')
  const [seats, setSeats] = useState(1)
  const [members, setMembers] = useState<{ name: string; email: string }[]>([])
  const load = () => {
    setLoading(true); setError('')
    Promise.all([api.event(eventId), api.availability(eventId), api.reviews(eventId)]).then(([e, a, r]) => { setEvent(e); setAvailability(a); setReviews(r.content); void api.track(eventId, 'view', sourceFromUrl()).catch(() => undefined) })
      .catch(e => setError(e.message)).finally(() => setLoading(false))
  }
  useEffect(() => { load() }, [eventId])
  async function register() {
    if (!user) { void api.track(eventId, 'registration-start', sourceFromUrl()).catch(() => undefined); navigate('/login', { state: { from: location.pathname } }); return }
    if (user.role !== 'ATTENDEE') { setError('Sign in with an attendee account to reserve a place.'); return }
    setSubmitting(true); setError('')
    try {
      await api.track(eventId, 'registration-start', sourceFromUrl()).catch(() => undefined)
      const result = await api.registerForEvent(eventId, members)
      setDone(result.status === 'WAITLISTED' ? 'You’re on the waitlist. We’ll email you if a place opens up.' : 'You’re in! Your ticket is ready in My Tickets.')
      setAvailability(await api.availability(eventId))
    } catch (e) { setError(e instanceof Error ? e.message : 'Registration could not be completed.') }
    finally { setSubmitting(false) }
  }
  if (loading) return <Loading/>
  if (error && !event) return <div className="wrap detail-wrap"><ErrorState message={error} retry={load}/><Link className="text-button" to="/events"><ArrowLeft size={15}/> Back to events</Link></div>
  if (!event) return null
  const date = new Date(event.eventDateTime), soldOut = !!availability && availability.remainingSeats <= 0 && availability.waitlistedRegistrations >= event.waitlistCap
  return <div className="wrap detail-wrap">
    <Link to="/events" className="back-link"><ArrowLeft size={16}/> All experiences</Link>
    <div className="detail-layout">
      <article className="detail-main">
        <div className="detail-cover" style={{ backgroundImage: event.coverImageUrl ? `linear-gradient(0deg,rgba(17,24,21,.34),transparent 62%),url(${event.coverImageUrl})` : undefined }}><div className="cover-deco">✳</div><Pill tone="pink">{event.category || 'Experience'}</Pill></div>
        <div className="detail-copy"><span className="eyebrow">A FESTORA EXPERIENCE</span><h1>{event.title}</h1><div className="detail-facts"><span><CalendarDays size={17}/>{date.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' })}</span><span><Clock3 size={17}/>{date.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })}</span><span><MapPin size={17}/>{event.venue}</span></div>
          <div className="detail-rule"/><h2>About this experience</h2><p className="long-copy">{event.description || 'Come together for a thoughtful, hands-on experience. Meet your host, learn something new, and leave with a story to tell.'}</p>
          {reviews.length > 0 && <section className="event-reviews"><div className="event-reviews-head"><div><span className="eyebrow">KIND WORDS FROM THE COMMUNITY</span><h2>Attendee reviews</h2></div><div className="rating-total"><Star size={17} fill="currentColor"/>{(reviews.reduce((sum, item) => sum + item.rating, 0) / reviews.length).toFixed(1)}<small>({reviews.length})</small></div></div>{reviews.slice(0,4).map(review => <article key={review.id}><div className="review-stars-small">{'★'.repeat(review.rating)}<span>{'★'.repeat(5-review.rating)}</span></div><p>{review.comment || 'A lovely experience.'}</p><small>{review.attendeeName}</small></article>)}</section>}
          <div className="host-card"><div className="host-avatar">{event.organiser.name.slice(0,1)}</div><div><span className="eyebrow">YOUR HOST</span><strong>{event.organiser.name}</strong><span>Creating good moments, one gathering at a time.</span></div><button className="button button-outline button-small" onClick={() => window.location.href = `mailto:${event.organiser.email}`}>Contact host</button></div>
          <div className="location-card"><div><span className="eyebrow">GETTING THERE</span><h3>{event.venue}</h3><p>Full location details will be included with your confirmation.</p></div><MapPin size={22}/></div>
        </div>
      </article>
      <aside className="booking-card"><div className="booking-top"><span className="eyebrow">SAVE YOUR PLACE</span><h2>Good plans<br/>start <em>here.</em></h2><div className="ticket-option"><div><strong>General Admission</strong><span>One place for this experience</span></div><b>{event.ticketPrice === 0 ? 'Free' : `$${Number(event.ticketPrice).toFixed(2)}`}</b></div>
        {availability && <div className="availability-row"><Users size={15}/><span>{availability.remainingSeats} {availability.remainingSeats === 1 ? 'place' : 'places'} remaining</span></div>}
        <div className="seat-picker"><span>Places</span><div><button aria-label="Remove a place" disabled={seats <= 1} onClick={() => { setSeats(Math.max(1, seats - 1)); setMembers(members.slice(0, Math.max(0, seats - 2))) }}><Minus size={14}/></button><strong>{seats}</strong><button aria-label="Add a place" disabled={seats >= 10 || (availability ? seats >= availability.remainingSeats : false)} onClick={() => { setSeats(seats + 1); setMembers([...members, { name: '', email: '' }]) }}><Plus size={14}/></button></div></div>
        {members.length > 0 && <div className="team-fields"><strong>Who’s joining you?</strong>{members.map((member, i) => <div key={i}><input required aria-label={`Guest ${i+1} name`} placeholder={`Guest ${i+1} name`} value={member.name} onChange={e => setMembers(members.map((m, n) => n === i ? { ...m, name: e.target.value } : m))}/><input required type="email" aria-label={`Guest ${i+1} email`} placeholder="Email address" value={member.email} onChange={e => setMembers(members.map((m, n) => n === i ? { ...m, email: e.target.value } : m))}/></div>)}</div>}
        <div className="booking-total"><span>Total</span><strong>{event.ticketPrice === 0 ? 'Free' : `$${(Number(event.ticketPrice) * seats).toFixed(2)}`}</strong></div>
        <button className="button button-accent button-wide" onClick={() => void register()} disabled={submitting || soldOut}>{submitting ? 'Saving your place…' : soldOut ? 'Sold out' : availability?.remainingSeats === 0 ? 'Join the waitlist' : 'Register now'}<ArrowRight size={16}/></button>
        <div className="booking-note"><ShieldCheck size={15}/><span>Registration is confirmed right away. Payment processing is not enabled in this version.</span></div>
        {done && <div className="success-message"><Check size={17}/><span>{done}</span><Link to="/tickets">View tickets</Link></div>}{error && <div className="inline-error">{error}</div>}
      </div><div className="booking-social"><span className="avatar-stack"><i>M</i><i>A</i><i>J</i></span><span>{availability?.confirmedSeats ?? 0} people have registered</span></div></aside>
    </div>
  </div>
}
function sourceFromUrl() { const p = new URLSearchParams(window.location.search); return p.get('utm_source') ?? 'DIRECT' }
