export type Role = 'ATTENDEE' | 'ORGANISER' | 'ADMIN'
export type EventStatus = 'DRAFT' | 'PENDING_REVIEW' | 'REJECTED' | 'PUBLISHED' | 'ONGOING' | 'COMPLETED' | 'CANCELLED'

export interface User { id: number; name: string; email: string; role: Role }
export interface LoginResult { accessToken: string; refreshToken: string; expiresIn: number; user: User }
export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number }
export interface EventItem {
  id: number; title: string; description?: string; category?: string; coverImageUrl?: string; venue: string
  eventDateTime: string; endDate: string; maxCapacity: number; waitlistCap: number; ticketPrice: number
  organiser: { id: number; name: string; email: string }; status: EventStatus; featured: boolean; suppressed: boolean
  moderationSubmittedAt?: string; moderationReviewedAt?: string; moderationReason?: string; flagged: boolean; flagReason?: string
}
export interface Registration {
  registrationId: number; eventId: number; status: string; seatCount: number; waitlistPosition?: number
  amountPaid: number; tickets: { token: string; holderName: string; holderEmail: string; status: string }[]
}
export interface Availability { eventId: number; capacity: number; confirmedSeats: number; remainingSeats: number; waitlistedRegistrations: number }
export interface Dashboard {
  totalRevenue: number; activeTickets: number; averageRating: number; reviewCount: number; eventViews: number; registrationStarts: number; confirmedRegistrations: number; conversionRate: number
  salesTrend: { day: string; amount: number }[]; trafficSources: { source: string; views: number }[]
  recentRegistrations: { id: number; attendeeName: string; attendeeEmail: string; eventTitle: string; amount: number; status: string; registeredDate: string }[]
}
export interface Review { id: number; eventId: number; userId: number; attendeeName: string; rating: number; comment?: string; status: string; moderationReason?: string; createdAt: string }
export interface AuditEntry { id: number; actorId?: number; action: string; entityType: string; entityId?: string; details?: string; traceId?: string; createdAt: string }
export interface AdminUser { id: number; name: string; email: string; role: Role; active: boolean; createdAt: string; bannedAt?: string; bannedUntil?: string; banReason?: string; currentlyBanned: boolean }
