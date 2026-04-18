import http, { type PageResponse } from './http'
import type { UserProfile } from '../stores/auth'

export interface LoginPayload {
  identifier: string
  password: string
}

export interface CodeLoginPayload {
  channel: 'PHONE' | 'EMAIL'
  target: string
  verificationCode: string
}

export interface SendVerificationCodePayload {
  scene: 'REGISTER' | 'LOGIN'
  channel: 'PHONE' | 'EMAIL'
  target: string
}

export interface RegisterPayload {
  username: string
  password: string
  realName: string
  studentNo: string
  registerChannel: 'PHONE' | 'EMAIL'
  phone?: string
  email?: string
  verificationCode: string
}

export interface LoginResult {
  token: string
  tokenType: string
  user: UserProfile
}

export interface CourtItem {
  id: number
  courtNo: string
  courtName: string
  courtType: string
  location: string
  openStatus: number
  description?: string
  occupiedSlots: string[]
}

export interface BookingItem {
  id: number
  bookingNo: string
  userId: number
  userName: string
  courtId: number
  courtNo: string
  courtName: string
  bookingDate: string
  startTime: string
  endTime: string
  status: string
  auditRemark?: string
  checkInStatus?: string
  checkInTime?: string | null
  aiRiskScore?: number
  aiRiskTags?: string
  createdAt: string
}

export interface RecommendationItem {
  courtId: number
  courtNo: string
  courtName: string
  bookingDate: string
  startTime: string
  endTime: string
  score: number
  successProbability: number
  conflictRisk: number
  reasons: string[]
}

export interface CheckInTokenResult {
  bookingId: number
  bookingNo: string
  token: string
  expiresInSeconds: number
  allowedStartAt: string
  allowedEndAt: string
}

export interface AlternativeSlotItem {
  courtId: number
  courtNo: string
  courtName: string
  bookingDate: string
  startTime: string
  endTime: string
  score: number
}

export interface ReviewAssistItem {
  bookingId: number
  bookingNo: string
  userName: string
  courtName: string
  suggestedDecision: string
  priorityScore: number
  defaultSelected: boolean
  reasons: string[]
  alternativeSlots: AlternativeSlotItem[]
}

export interface RiskBookingItem {
  bookingId: number
  bookingNo: string
  userId: number
  userName: string
  courtName: string
  bookingDate: string
  startTime: string
  endTime: string
  status: string
  checkInStatus: string
  riskScore: number
  riskTags: string[]
  suggestion: string
}

export interface NoticeItem {
  id: number
  bookingId: number
  noticeTitle: string
  noticeContent: string
  isRead: number
  createdAt: string
}

export interface StatsOverview {
  totalCount: number
  pendingCount: number
  approvedCount: number
  rejectedCount: number
  cancelledCount: number
  activeCourtCount: number
}

export interface CourtUsageStat {
  courtId: number
  courtNo: string
  courtName: string
  usageCount: number
}

export interface SaveCourtPayload {
  id?: number
  courtNo: string
  courtName: string
  location: string
  openStatus: number
  description: string
}

export const authApi = {
  login(payload: LoginPayload) {
    return http.post<never, LoginResult>('/api/auth/login', payload)
  },
  loginByCode(payload: CodeLoginPayload) {
    return http.post<never, LoginResult>('/api/auth/login/code', payload)
  },
  sendVerificationCode(payload: SendVerificationCodePayload) {
    return http.post('/api/auth/verification-code/send', payload)
  },
  register(payload: RegisterPayload) {
    return http.post('/api/auth/register', payload)
  },
  me() {
    return http.get<never, UserProfile>('/api/auth/me')
  },
}

export const studentApi = {
  courts(params: { current?: number; size?: number; bookingDate?: string }) {
    return http.get<never, PageResponse<CourtItem>>('/api/student/courts', { params })
  },
  recommendations(params: { bookingDate?: string }) {
    return http.get<never, RecommendationItem[]>('/api/student/recommendations', { params })
  },
  createBooking(payload: { courtId: number; bookingDate: string; startTime: string; endTime: string }) {
    return http.post<never, BookingItem>('/api/student/bookings', payload)
  },
  bookings(params: { current?: number; size?: number; status?: string; bookingDate?: string }) {
    return http.get<never, PageResponse<BookingItem>>('/api/student/bookings', { params })
  },
  cancelBooking(id: number) {
    return http.put(`/api/student/bookings/${id}/cancel`)
  },
  generateCheckInToken(id: number) {
    return http.post<never, CheckInTokenResult>(`/api/student/bookings/${id}/check-in-token`)
  },
  confirmCheckIn(token: string) {
    return http.post<never, BookingItem>('/api/student/bookings/check-in/confirm', { token })
  },
  notices(params: { current?: number; size?: number }) {
    return http.get<never, PageResponse<NoticeItem>>('/api/student/notices', { params })
  },
  unreadCount() {
    return http.get<never, number>('/api/student/notices/unread-count')
  },
  markAllNoticesRead() {
    return http.put('/api/student/notices/read-all')
  },
  markNoticeRead(id: number) {
    return http.put(`/api/student/notices/${id}/read`)
  },
}

export const adminApi = {
  statsOverview() {
    return http.get<never, StatsOverview>('/api/admin/stats/overview')
  },
  courtUsageStats(params?: { current?: number; size?: number }) {
    return http.get<never, PageResponse<CourtUsageStat>>('/api/admin/stats/courts/usage', { params })
  },
  bookings(params: { current?: number; size?: number; status?: string; bookingDate?: string; userName?: string; courtId?: number }) {
    return http.get<never, PageResponse<BookingItem>>('/api/admin/bookings', { params })
  },
  auditBooking(id: number, payload: { approved: boolean; auditRemark?: string }) {
    return http.put(`/api/admin/bookings/${id}/audit`, payload)
  },
  reviewAssist(params?: { current?: number; size?: number; bookingDate?: string }) {
    return http.get<never, PageResponse<ReviewAssistItem>>('/api/admin/bookings/review-assist', { params })
  },
  riskBookings(params?: { current?: number; size?: number }) {
    return http.get<never, PageResponse<RiskBookingItem>>('/api/admin/bookings/risk-bookings', { params })
  },
  updateAttendance(id: number, payload: { checkInStatus: 'NOT_CHECKED_IN' | 'CHECKED_IN' | 'NO_SHOW'; auditRemark?: string }) {
    return http.put<never, BookingItem>(`/api/admin/bookings/${id}/attendance`, payload)
  },
  courts(params?: { current?: number; size?: number; openStatus?: number }) {
    return http.get<never, PageResponse<CourtItem>>('/api/admin/courts', { params })
  },
  createCourt(payload: SaveCourtPayload) {
    return http.post('/api/admin/courts', payload)
  },
  updateCourt(id: number, payload: SaveCourtPayload) {
    return http.put(`/api/admin/courts/${id}`, payload)
  },
  updateCourtStatus(id: number, openStatus: number) {
    return http.put(`/api/admin/courts/${id}/status`, null, { params: { openStatus } })
  },
}
