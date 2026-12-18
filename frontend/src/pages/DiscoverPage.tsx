import { ArrowRight, ArrowUpRight, Search, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { EventCard } from '../components/EventCard'
import { ErrorState, Loading } from '../components/Layout'
import type { EventItem } from '../types'

const categories = ['All events', 'Workshops', 'Music & shows', 'Networking', 'Wellness', 'Food & drink', 'Social']
export function DiscoverPage() {
  const [events, setEvents] = useState<EventItem[]>([]), [loading, setLoading] = useState(true), [error, setError] = useState('')
  const [category, setCategory] = useState('All events'), [query, setQuery] = useState(''), [search, setSearch] = useState('')
  const load = () => { setLoading(true); setError(''); api.events({ q: search || undefined, category: category === 'All events' ? undefined : category.replace(/s$/, '').replace('Music & show', 'Music') }).then(r => setEvents(r.content)).catch(e => setError(e.message)).finally(() => setLoading(false)) }
  useEffect(() => { load() }, [search, category])
  return <>
    <section className="discover-hero">
      <div className="hero-orbit orbit-one"/><div className="hero-orbit orbit-two"/>
      <div className="hero-copy"><div className="hero-kicker"><Sparkles size={14}/> LOCAL EXPERIENCES, THOUGHTFULLY CURATED</div><h1>Make room for<br/><em>something memorable.</em></h1><p>Find workshops, gatherings, and little adventures worth sharing — right around the corner.</p>
        <form className="search-box" onSubmit={e => { e.preventDefault(); setSearch(query.trim()) }}><Search size={19}/><input value={query} onChange={e => setQuery(e.target.value)} placeholder="Search events, workshops, places…"/><button className="button button-dark" type="submit">Find events <ArrowRight size={16}/></button></form>
        <div className="hero-trust"><span className="avatar-stack"><i>M</i><i>A</i><i>J</i></span><span>Join <strong>2,400+</strong> curious locals finding their people</span></div>
      </div><div className="hero-stamp"><span>GO OUT<br/>AND FEEL<br/><b>MORE.</b></span><Sparkles size={19}/></div>
    </section>
    <section className="discover-content wrap">
      <div className="section-head"><div><span className="eyebrow">A GOOD PLACE TO START</span><h2>Discover experiences <em>worth sharing</em></h2><p>Small gatherings, new skills, familiar faces.</p></div><button className="text-button" onClick={() => { setCategory('All events'); setSearch(''); setQuery('') }}>All events <ArrowUpRight size={16}/></button></div>
      <div className="category-row">{categories.map(item => <button key={item} className={`category-chip ${category === item ? 'selected' : ''}`} onClick={() => setCategory(item)}>{item}</button>)}</div>
      {loading ? <Loading label="Finding lovely things near you…"/> : error ? <ErrorState message={error} retry={load}/> : events.length ? <div className="event-grid">{events.map((event, i) => <EventCard key={event.id} event={event} index={i}/>)}</div> : <div className="empty-state"><span>✳</span><h3>No events found just yet</h3><p>Try another category or check back soon for new experiences.</p></div>}
      {events.length > 0 && <div className="center-action"><button className="button button-outline" onClick={() => setSearch('')}>Explore all experiences <ArrowRight size={15}/></button></div>}
    </section>
    <section className="host-banner wrap"><div className="host-symbol">✳</div><div><span className="eyebrow">HAVE SOMETHING TO SHARE?</span><h2>Make a little space for <em>your people.</em></h2><p>Bring your next workshop, supper club, or idea to life with Festora.</p></div><Link className="button button-light" to="/register">Host an event <ArrowRight size={16}/></Link></section>
  </>
}
