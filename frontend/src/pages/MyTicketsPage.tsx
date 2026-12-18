import { CalendarDays, ChevronRight, MapPin, Ticket as TicketIcon, X, Copy } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { EventCard } from '../components/EventCard'
import { QRCodeSVG } from 'qrcode.react'
import { Loading, PageTitle, Pill } from '../components/Layout'
import type { EventItem, Registration } from '../types'

type TicketRow = { registration: Registration; event?: EventItem }
export function MyTicketsPage() {
  const [rows, setRows] = useState<TicketRow[]>([]), [loading, setLoading] = useState(true), [error, setError] = useState(''), [selected, setSelected] = useState<string | null>(null), [reviewEvent, setReviewEvent] = useState<number | null>(null)
  const [recommendations, setRecommendations] = useState<EventItem[]>([])
  const load = () => { setLoading(true); Promise.all([api.myRegistrations(), api.events({ size: 4 })]).then(async ([page, discover]) => { const result = await Promise.all(page.content.map(async registration => ({ registration, event: await api.event(registration.eventId).catch(() => undefined) }))); setRows(result); const owned = new Set(page.content.map(r => r.eventId)); setRecommendations(discover.content.filter(e => !owned.has(e.id)).slice(0,3)) }).catch(e => setError(e.message)).finally(() => setLoading(false)) }
  useEffect(load, [])
  const now = Date.now(), upcoming = useMemo(() => rows.filter(r => r.event && new Date(r.event.endDate).getTime() >= now && r.registration.status !== 'CANCELLED'), [rows, now]), past = useMemo(() => rows.filter(r => r.event && new Date(r.event.endDate).getTime() < now), [rows, now])
  async function cancel(id: number) { if (!window.confirm('Cancel this registration? Refund eligibility depends on the event’s cancellation policy.')) return; try { await api.cancelRegistration(id); load() } catch (e) { setError(e instanceof Error ? e.message : 'Could not cancel this registration.') } }
  return <div className="wrap tickets-page"><PageTitle eyebrow="YOUR FESTORA ACCOUNT" title="My tickets" subtitle="Manage the experiences you’re looking forward to and the memories you’ve made."/>
    <div className="ticket-tabs"><span className="active">Upcoming <b>{upcoming.length}</b></span><span>Past events <b>{past.length}</b></span></div>
    {loading ? <Loading label="Finding your tickets…"/> : error ? <div className="inline-error">{error}</div> : <>
      {upcoming.length ? <div className="ticket-list">{upcoming.map((row, i) => row.event && <TicketCard key={row.registration.registrationId} row={row} index={i} onView={setSelected} onCancel={cancel}/>)}</div> : <div className="empty-state"><span>✳</span><h3>Your next story is out there</h3><p>Browse local experiences and find something good to look forward to.</p><Link className="button button-dark" to="/">Find experiences</Link></div>}
      {past.length > 0 && <section className="past-section"><div className="section-head compact"><div><span className="eyebrow">THE GOOD MEMORIES</span><h2>Past events</h2></div></div><div className="past-grid">{past.map((row, i) => row.event && <TicketCard key={row.registration.registrationId} row={row} index={i} past onView={setSelected} onReview={setReviewEvent}/>)}</div></section>}
      {recommendations.length > 0 && <section className="past-section"><div className="section-head compact"><div><span className="eyebrow">A FEW THINGS YOU MIGHT LIKE</span><h2>Find your next experience</h2></div><Link className="text-button" to="/">Explore all <ChevronRight size={15}/></Link></div><div className="event-grid">{recommendations.map((event,i) => <EventCard key={event.id} event={event} index={i}/>)}</div></section>}
    </>}
    {selected && <TicketModal token={selected} onClose={() => setSelected(null)}/>}
    {reviewEvent && <ReviewModal eventId={reviewEvent} onClose={() => setReviewEvent(null)}/>}
  </div>
}

function TicketCard({ row, index, past = false, onView, onCancel, onReview }: { row: TicketRow; index: number; past?: boolean; onView: (token: string) => void; onCancel?: (id: number) => void; onReview?: (id: number) => void }) {
  const e = row.event!, r = row.registration, d = new Date(e.eventDateTime)
  return <article className={`my-ticket-card ${past ? 'ticket-past' : ''}`}><div className={`ticket-art art-${index % 6}`} style={e.coverImageUrl ? { backgroundImage: `linear-gradient(0deg,rgba(17,24,21,.3),transparent),url(${e.coverImageUrl})` } : undefined}><TicketIcon size={26}/></div><div className="my-ticket-info"><div className="ticket-status-line"><Pill tone={r.status === 'CONFIRMED' ? 'green' : r.status === 'WAITLISTED' ? 'amber' : 'neutral'}>{r.status}</Pill><span className="ticket-code">#{String(r.registrationId).padStart(6, '0')}</span></div><h3>{e.title}</h3><div className="ticket-detail-line"><CalendarDays size={15}/>{d.toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' })} · {d.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })}</div><div className="ticket-detail-line"><MapPin size={15}/>{e.venue}</div><div className="ticket-type">{r.seatCount > 1 ? `${r.seatCount} places` : 'General admission'} <span>·</span> {r.amountPaid === 0 ? 'Free' : `$${Number(r.amountPaid).toFixed(2)}`}</div><div className="ticket-actions">{r.tickets[0] && <button className="button button-dark button-small" onClick={() => onView(r.tickets[0].token)}>View ticket <ChevronRight size={15}/></button>}{!past && r.status === 'CONFIRMED' && onCancel && <button className="text-button subtle-danger" onClick={() => onCancel(r.registrationId)}>Cancel</button>}{past && onReview && <button className="button button-outline button-small" onClick={() => onReview(e.id)}>Leave a review</button>}</div></div></article>
}

function TicketModal({ token, onClose }: { token: string; onClose: () => void }) {
  const [ticket, setTicket] = useState<Awaited<ReturnType<typeof api.ticket>> | null>(null), [error, setError] = useState('')
  useEffect(() => { api.ticket(token).then(setTicket).catch(e => setError(e.message)) }, [token])
  return <div className="modal-backdrop" onMouseDown={onClose}><div className="ticket-modal" onMouseDown={e => e.stopPropagation()}><button className="modal-close" onClick={onClose}><X/></button>{ticket ? <><span className="eyebrow">YOUR FESTORA TICKET</span><div className="ticket-qr"><QRCodeSVG value={ticket.qrPayload} size={126} level="M"/><small>Show this ticket at check-in</small></div><h2>{ticket.event.title}</h2><p>{ticket.holderName} · {ticket.event.venue}</p><Pill tone={ticket.status === 'CONFIRMED' ? 'green' : 'neutral'}>{ticket.status}</Pill><div className="ticket-token">Ticket code<br/><strong>{ticket.token}</strong></div><button className="button button-outline button-wide" onClick={() => navigator.clipboard.writeText(ticket.token)}><Copy size={15}/>Copy ticket code</button></> : error ? <div className="inline-error">{error}</div> : <Loading label="Loading ticket…"/>}</div></div>
}

function ReviewModal({ eventId, onClose }: { eventId: number; onClose: () => void }) {
  const [rating, setRating] = useState(5), [comment, setComment] = useState(''), [message, setMessage] = useState(''), [error, setError] = useState(''), [busy, setBusy] = useState(false)
  async function submit() { setBusy(true); setError(''); try { await api.review(eventId, rating, comment); setMessage('Thanks for sharing. Your review will appear after a quick moderation check.') } catch (e) { setError(e instanceof Error ? e.message : 'Review could not be submitted.') } finally { setBusy(false) } }
  return <div className="modal-backdrop" onMouseDown={onClose}><div className="review-modal" onMouseDown={e => e.stopPropagation()}><button className="modal-close" onClick={onClose}><X/></button><span className="eyebrow">A MOMENT WORTH SHARING</span><h2>How was it?</h2><div className="star-picker">{[1,2,3,4,5].map(n => <button key={n} aria-label={`${n} stars`} onClick={() => setRating(n)} className={n <= rating ? 'star-on' : ''}>★</button>)}</div><textarea maxLength={2000} value={comment} onChange={e => setComment(e.target.value)} placeholder="Tell others what made it special…"/>{message ? <div className="success-message">{message}</div> : <button disabled={busy} className="button button-dark button-wide" onClick={() => void submit()}>{busy ? 'Sending…' : 'Submit review'}</button>}{error && <div className="inline-error">{error}</div>}</div></div>
}
