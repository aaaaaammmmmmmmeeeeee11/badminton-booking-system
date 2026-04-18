export const BOOKING_STATUS_LABEL_MAP: Record<string, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已拒绝',
  CANCELLED: '已取消',
}

export const CHECK_IN_STATUS_LABEL_MAP: Record<string, string> = {
  NOT_CHECKED_IN: '未签到',
  CHECKED_IN: '已签到',
  NO_SHOW: '爽约',
}

export function getBookingStatusLabel(status: string) {
  return BOOKING_STATUS_LABEL_MAP[status] || status
}

export function getCheckInStatusLabel(status?: string) {
  return CHECK_IN_STATUS_LABEL_MAP[status || 'NOT_CHECKED_IN'] || '未签到'
}

export function getBookingStatusTagType(status: string) {
  switch (status) {
    case 'APPROVED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'PENDING':
      return 'warning'
    default:
      return 'info'
  }
}

export function getCheckInStatusTagType(status?: string) {
  switch (status) {
    case 'CHECKED_IN':
      return 'success'
    case 'NO_SHOW':
      return 'danger'
    default:
      return 'info'
  }
}
