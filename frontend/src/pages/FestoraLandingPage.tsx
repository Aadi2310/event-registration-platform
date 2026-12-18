import { ArrowRight, CalendarDays, CheckCircle2, Compass, MapPin, PartyPopper, TicketCheck, Users } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { EventItem } from '../types'
import './FestoraLandingPage.css'

const steps = [
  { icon: Compass, title: 'Find your kind of event', text: 'Explore live events, workshops, and local gatherings by date, place, or interest.' },
  { icon: TicketCheck, title: 'Save your spot', text: 'Register in a few steps and keep your ticket details close whenever you need them.' },
  { icon: PartyPopper, title: 'Show up for the good stuff', text: 'Meet people who share your interests and make a day or night of it.' },
]

const hostFeatures = [
  'Publish events for review and approval',
  'Manage capacity, registrations, and waitlists',
  'Check in guests with digital tickets',
]

function dateLabel(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? 'Date to be announced' : new Intl.DateTimeFormat(undefined, { weekday: 'short', month: 'short', day: 'numeric' }).format(date)
}

export default function FestoraLandingPage() {
  const [events, setEvents] = useState<EventItem[]>([])
  const [loaded, setLoaded] = useState(false)

  useEffect(() => {
    let active = true
    api.events({ size: 3, sort: 'eventDateTime,asc' })
      .then(page => { if (active) setEvents(page.content.slice(0, 3)) })
      .catch(() => { if (active) setEvents([]) })
      .finally(() => { if (active) setLoaded(true) })
    return () => { active = false }
  }, [])

  return <div className="festora-home">
    <header className="festora-header">
      <Link className="festora-brand" to="/" aria-label="Festora home"><span className="festora-mark">f</span><span>Festora<span className="festora-dot">.</span></span></Link>
      <nav aria-label="Main navigation">
        <a href="#experiences">Experiences</a>
        <a href="#how-it-works">How it works</a>
        <a href="#for-hosts">For hosts</a>
      </nav>
      <div className="festora-header-actions"><Link className="festora-signin" to="/login">Sign in</Link><Link className="festora-button festora-button-small" to="/register">Join Festora <ArrowRight size={15}/></Link></div>
    </header>

    <main>
      <section className="festora-hero">
        <div className="festora-hero-copy">
          <span className="festora-eyebrow"><span/> MAKE PLANS THAT FEEL LIKE YOU</span>
          <h1>Find your people.<br/><em>Make a night of it.</em></h1>
          <p>Discover concerts, creative workshops, food experiences, and local gatherings worth showing up for.</p>
          <div className="festora-hero-actions"><Link className="festora-button" to="/events">Explore events <ArrowRight size={17}/></Link><Link className="festora-text-link" to="/register">Have an event to host? <span>Start here</span></Link></div>
          <div className="festora-hero-points"><span><CheckCircle2 size={16}/> Easy registration</span><span><CheckCircle2 size={16}/> Digital tickets</span></div>
        </div>
        <div className="festora-hero-visual" aria-label="A preview of the Festora event experience">
          <div className="festora-orbit festora-orbit-one"/><div className="festora-orbit festora-orbit-two"/>
          <div className="festora-ticket-card"><div className="festora-ticket-top"><span className="festora-ticket-icon"><CalendarDays size={20}/></span><span className="festora-ticket-status">YOUR NEXT PLAN</span></div>
            {events[0] ? <><span className="festora-ticket-category">{events[0].category || 'COMMUNITY EVENT'}</span><h2>{events[0].title}</h2><p><MapPin size={15}/>{events[0].venue}</p><p><CalendarDays size={15}/>{dateLabel(events[0].eventDateTime)}</p><div className="festora-ticket-bottom"><span>{Number(events[0].ticketPrice) > 0 ? `$${Number(events[0].ticketPrice).toFixed(2)}` : 'Free to join'}</span><Link to={`/events/${events[0].id}`} aria-label={`View ${events[0].title}`}><ArrowRight size={17}/></Link></div></> : <><span className="festora-ticket-category">A LITTLE SOMETHING TO LOOK FORWARD TO</span><h2>{loaded ? 'Your next favourite memory starts here.' : 'Good things are getting ready.'}</h2><p><MapPin size={15}/>Discover experiences near you</p><p><CalendarDays size={15}/>Find a date that works</p><div className="festora-ticket-bottom"><span>Pick your next plan</span><Link to="/events" aria-label="Explore events"><ArrowRight size={17}/></Link></div></>}
          </div>
          <div className="festora-floating-note"><span><Users size={16}/></span> Bring your people along</div>
          <div className="festora-spark festora-spark-one">✳</div><div className="festora-spark festora-spark-two">✦</div>
        </div>
      </section>

      <section className="festora-featured" id="experiences">
        <div className="festora-section-heading"><div><span className="festora-eyebrow">YOUR NEXT STORY IS OUT THERE</span><h2>Make time for something <em>memorable.</em></h2><p>Browse experiences and find a reason to get together.</p></div><Link className="festora-outline-button" to="/events">Browse all events <ArrowRight size={16}/></Link></div>
        {events.length ? <div className="festora-event-grid">{events.map((event, index) => <Link className="festora-event-card" to={`/events/${event.id}`} key={event.id}>
          <div className={`festora-event-image festora-event-image-${index}`} style={event.coverImageUrl ? { backgroundImage: `linear-gradient(180deg, transparent, rgba(18,25,24,.2)), url("${event.coverImageUrl}")` } : undefined}><span>{event.category || 'Gathering'}</span><b><ArrowRight size={17}/></b></div>
          <div className="festora-event-info"><span className="festora-event-date"><CalendarDays size={14}/>{dateLabel(event.eventDateTime)}</span><h3>{event.title}</h3><p><MapPin size={14}/>{event.venue}</p><div className="festora-event-price">{Number(event.ticketPrice) > 0 ? `$${Number(event.ticketPrice).toFixed(2)}` : 'Free'}</div></div>
        </Link>)}</div> : <div className="festora-empty-events"><span className="festora-empty-icon"><CalendarDays size={22}/></span><div><h3>{loaded ? 'New events are on the way.' : 'Finding your next experience…'}</h3><p>{loaded ? 'Explore what’s happening or check back soon as hosts add new gatherings.' : 'Festora is looking for published events.'}</p></div><Link className="festora-text-link" to="/events">Explore events <ArrowRight size={15}/></Link></div>}
      </section>

      <section className="festora-how" id="how-it-works">
        <div className="festora-section-heading festora-centered-heading"><span className="festora-eyebrow">FROM SCROLLING TO SHOWING UP</span><h2>Plans should be easy.<br/><em>People make them special.</em></h2><p>Everything you need to find an event and make it part of your day.</p></div>
        <div className="festora-step-grid">{steps.map((step, index) => <article className="festora-step" key={step.title}><span className="festora-step-number">0{index + 1}</span><span className="festora-step-icon"><step.icon size={23}/></span><h3>{step.title}</h3><p>{step.text}</p></article>)}</div>
      </section>

      <section className="festora-host" id="for-hosts">
        <div className="festora-host-art"><span className="festora-host-orbit"/><div className="festora-host-card"><span><CalendarDays size={19}/></span><strong>Your event, all in one place</strong><small>Registrations · tickets · check-in</small><div className="festora-host-line"/><div className="festora-host-line short"/></div><div className="festora-host-bubble"><Users size={18}/></div></div>
        <div className="festora-host-copy"><span className="festora-eyebrow">FOR PEOPLE WHO BRING PEOPLE TOGETHER</span><h2>Bring your idea to life.<br/><em>We’ll help with the details.</em></h2><p>Create an event, manage your guest list, and keep check-in moving smoothly from one organizer dashboard.</p><ul>{hostFeatures.map(feature => <li key={feature}><CheckCircle2 size={17}/>{feature}</li>)}</ul><Link className="festora-button" to="/register">Start hosting <ArrowRight size={17}/></Link><small>Choose “event organiser” when you create your account.</small></div>
      </section>

      <section className="festora-final-cta"><div><span className="festora-eyebrow">MAKE YOUR NEXT PLAN A GOOD ONE</span><h2>There’s more to do<br/>when we do it <em>together.</em></h2><p>Your next event—and the people you’ll meet there—are just a few clicks away.</p></div><div className="festora-final-actions"><Link className="festora-button" to="/events">Find your next event <ArrowRight size={17}/></Link><Link className="festora-cta-secondary" to="/register">Create your free account</Link></div></section>
    </main>

    <footer className="festora-footer"><Link className="festora-brand" to="/" aria-label="Festora home"><span className="festora-mark">f</span><span>Festora<span className="festora-dot">.</span></span></Link><p>Make room for more good times.</p><nav aria-label="Footer navigation"><Link to="/events">Explore events</Link><Link to="/register">Host an event</Link><Link to="/login">Sign in</Link></nav><small>© {new Date().getFullYear()} Festora. Made for getting together.</small></footer>
  </div>
}
