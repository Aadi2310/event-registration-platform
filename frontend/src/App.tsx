import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { AppLayout, Loading, RequireRole } from './components/Layout'

const AdminModerationPage = lazy(() => import('./pages/AdminModerationPage').then(m => ({ default: m.AdminModerationPage })))
const AuthPage = lazy(() => import('./pages/AuthPage').then(m => ({ default: m.AuthPage })))
const CreateEventPage = lazy(() => import('./pages/CreateEventPage').then(m => ({ default: m.CreateEventPage })))
const FestoraLandingPage = lazy(() => import('./pages/FestoraLandingPage'))
const DiscoverPage = lazy(() => import('./pages/DiscoverPage').then(m => ({ default: m.DiscoverPage })))
const EventDetailPage = lazy(() => import('./pages/EventDetailPage').then(m => ({ default: m.EventDetailPage })))
const MyTicketsPage = lazy(() => import('./pages/MyTicketsPage').then(m => ({ default: m.MyTicketsPage })))
const OrganiserDashboardPage = lazy(() => import('./pages/OrganiserDashboardPage').then(m => ({ default: m.OrganiserDashboardPage })))

export function App() {
  return <Suspense fallback={<Loading label="Opening Festora…"/>}><Routes>
    <Route path="/" element={<FestoraLandingPage/>}/>
    <Route element={<AppLayout/>}>
    <Route path="/events" element={<DiscoverPage/>}/>
    <Route path="/events/:id" element={<EventDetailPage/>}/>
    <Route path="/login" element={<AuthPage/>}/>
    <Route path="/register" element={<AuthPage mode="register"/>}/>
    <Route path="/tickets" element={<RequireRole roles={['ATTENDEE']}><MyTicketsPage/></RequireRole>}/>
    <Route path="/organiser/dashboard" element={<RequireRole roles={['ORGANISER']}><OrganiserDashboardPage/></RequireRole>}/>
    <Route path="/organiser/events/new" element={<RequireRole roles={['ORGANISER']}><CreateEventPage/></RequireRole>}/>
    <Route path="/admin/moderation" element={<RequireRole roles={['ADMIN']}><AdminModerationPage/></RequireRole>}/>
    <Route path="*" element={<Navigate to="/" replace/>}/>
  </Route></Routes></Suspense>
}
