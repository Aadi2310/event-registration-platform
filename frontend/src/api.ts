import type { AdminUser, AuditEntry, Availability, Dashboard, EventItem, LoginResult, Page, Registration, Review, User } from './types'

const BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api').replace(/\/$/, '')
const ROOT = BASE.endsWith('/api') ? BASE.slice(0, -4) : BASE
const ACCESS = 'vento.access'
const REFRESH = 'vento.refresh'
const USER = 'vento.user'

export const session = {
  access: () => localStorage.getItem(ACCESS),
  refresh: () => localStorage.getItem(REFRESH),
  user: (): User | null => { try { return JSON.parse(localStorage.getItem(USER) ?? 'null') } catch { return null } },
  save: (result: LoginResult) => { localStorage.setItem(ACCESS, result.accessToken); localStorage.setItem(REFRESH, result.refreshToken); localStorage.setItem(USER, JSON.stringify(result.user)) },
  clear: () => { localStorage.removeItem(ACCESS); localStorage.removeItem(REFRESH); localStorage.removeItem(USER) },
}

async function request<T>(path: string, init: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body && !(init.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  const token = session.access()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  const response = await fetch(`${BASE}${path}`, { ...init, headers })
  if (response.status === 401 && retry && session.refresh() && !path.includes('/auth/refresh')) {
    try {
      const next = await fetch(`${BASE}/auth/refresh`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: session.refresh() }) })
      if (next.ok) { session.save(await next.json() as LoginResult); return request<T>(path, init, false) }
    } catch { /* the original response is returned as the useful error */ }
  }
  if (!response.ok) {
    let message = `${response.status} ${response.statusText}`
    try { const payload = await response.json(); message = payload.message ?? payload.detail ?? message } catch { /* use status text */ }
    if (response.status === 401) session.clear()
    throw new Error(message)
  }
  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

const json = (method: string, body?: unknown): RequestInit => ({ method, ...(body === undefined ? {} : { body: JSON.stringify(body) }) })
const qs = (values: Record<string, string | number | boolean | undefined>) => {
  const params = new URLSearchParams()
  Object.entries(values).forEach(([k, v]) => v !== undefined && params.set(k, String(v)))
  const query = params.toString(); return query ? `?${query}` : ''
}

export const api = {
  login: (email: string, password: string) => request<LoginResult>('/auth/login', { ...json('POST', { email, password }), headers: { 'Content-Type': 'application/json' } }, false),
  register: (name: string, email: string, password: string, role: 'ATTENDEE' | 'ORGANISER') => request('/auth/register', json('POST', { name, email, password, role }), false),
  logout: async () => { const token = session.refresh(); try { if (token) await request('/auth/logout', json('POST', { refreshToken: token }), false) } finally { session.clear() } },
  events: (filters: Record<string, string | number | undefined> = {}) => request<Page<EventItem>>(`/events${qs({ size: 24, ...filters })}`),
  event: (id: number) => request<EventItem>(`/events/${id}`),
  availability: (id: number) => request<Availability>(`/events/${id}/availability`),
  track: (id: number, action: 'view' | 'registration-start', source: string) => request<void>(`/analytics/events/${id}/${action}`, json('POST', { visitorId: visitorId(), source }), false),
  registerForEvent: (id: number, members: { name: string; email: string }[] = []) => request<Registration>(`/events/${id}/register`, json('POST', { members })),
  myRegistrations: () => request<Page<Registration>>('/registrations/me?size=100'),
  cancelRegistration: (id: number) => request(`/registrations/${id}`, json('DELETE')),
  ticket: (token: string) => request<{ token: string; qrPayload: string; status: string; holderName: string; holderEmail: string; event: { id: number; title: string; venue: string; eventDate: string; endDate: string } }>(`/tickets/${token}`),
  organiserEvents: () => request<Page<EventItem>>('/organiser/events?size=100'),
  createEvent: (event: EventDraft) => request<EventItem>('/events', json('POST', event)),
  updateEvent: (id: number, event: EventDraft) => request<EventItem>(`/events/${id}`, json('PUT', event)),
  submitEvent: (id: number) => request<EventItem>(`/events/${id}/publish`, json('PATCH')),
  organiserDashboard: () => request<Dashboard>('/organiser/dashboard'),
  reviews: (id: number) => request<Page<Review>>(`/events/${id}/reviews?size=10`),
  review: (id: number, rating: number, comment: string) => request<Review>(`/events/${id}/reviews`, json('POST', { rating, comment })),
  moderationQueue: (flagged = false) => request<Page<EventItem>>(`/admin/moderation/events${qs({ flagged, size: 100 })}`),
  adminEvents: () => request<Page<EventItem>>('/admin/events?status=PUBLISHED&size=100'),
  approveEvent: (id: number) => request<EventItem>(`/admin/moderation/events/${id}/approve`, json('PATCH')),
  rejectEvent: (id: number, reason: string) => request<EventItem>(`/admin/moderation/events/${id}/reject`, json('PATCH', { reason })),
  flagEvent: (id: number, reason: string) => request<EventItem>(`/admin/moderation/events/${id}/flag`, json('PATCH', { reason })),
  clearEventFlag: (id: number) => request<EventItem>(`/admin/moderation/events/${id}/flag`, json('DELETE')),
  reviewQueue: () => request<Page<Review>>('/admin/moderation/reviews?size=100'),
  moderateReview: (id: number, approve: boolean, reason: string) => request<Review>(`/admin/moderation/reviews/${id}`, json('PATCH', { approve, reason })),
  auditLogs: () => request<Page<AuditEntry>>('/admin/audit-logs?size=100'),
  users: (query?: string) => request<Page<AdminUser>>(`/admin/users${qs({ size: 100, query })}`),
  health: async () => { const response = await fetch(`${ROOT}/actuator/health`); if (!response.ok) return false; const result = await response.json() as { status?: string }; return result.status === 'UP' },
  banUser: (id: number, reason: string) => request<AdminUser>(`/admin/users/${id}/ban`, json('PATCH', { reason })),
  unbanUser: (id: number) => request<AdminUser>(`/admin/users/${id}/ban`, json('DELETE')),
}

export interface EventDraft { title: string; description: string; venue: string; eventDateTime: string; endDate: string; maxCapacity: number; waitlistCap: number; ticketPrice: number; category: string; coverImageUrl?: string }
function visitorId() {
  const key = 'vento.visitor'
  let id = sessionStorage.getItem(key)
  if (!id) { id = crypto.randomUUID(); sessionStorage.setItem(key, id) }
  return id
}
