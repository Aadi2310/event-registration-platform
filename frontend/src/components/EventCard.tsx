import { ArrowUpRight, MapPin, Users } from 'lucide-react'
import { Link } from 'react-router-dom'
import type { EventItem } from '../types'

const palette = ['#dce7dd', '#e8e0f2', '#f2e1d5', '#dce7ef', '#f1e8d2', '#eadfe1']
export function EventCard({ event, index = 0 }: { event: EventItem; index?: number }) {
  const date = new Date(event.eventDateTime)
  return <Link className="event-card" to={`/events/${event.id}`}>
    <div className="event-cover" style={{ backgroundColor: palette[index % palette.length], ...(event.coverImageUrl ? { backgroundImage: `linear-gradient(180deg,transparent,rgba(17,24,21,.17)),url(${event.coverImageUrl})` } : {}) }}>
      <span className="event-category">{event.category || 'Experience'}</span>
      <span className="cover-arrow"><ArrowUpRight size={18}/></span>
      {!event.coverImageUrl && <div className={`cover-art art-${index % 6}`}><span>{['✳','◌','⌁','✺','◍','✴'][index % 6]}</span></div>}
    </div>
    <div className="event-card-copy">
      <div className="event-card-meta"><span>{date.toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' })}</span><span className="meta-dot">·</span><span>{date.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })}</span><span className="price">{event.ticketPrice === 0 ? 'Free' : `$${Number(event.ticketPrice).toFixed(0)}`}</span></div>
      <h3>{event.title}</h3><p>{event.description || 'A thoughtful local experience, made better when shared.'}</p>
      <div className="event-card-foot"><span><MapPin size={14}/>{event.venue}</span><span><Users size={14}/>{event.maxCapacity} spots</span></div>
      <div className="event-host">Hosted by <strong>{event.organiser.name}</strong></div>
    </div>
  </Link>
}
