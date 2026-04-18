export function normalizeTime(value?: string) {
  return value ? value.slice(0, 5) : '--'
}

export function splitRiskTags(value?: string) {
  return value ? value.split(',').filter(Boolean) : []
}

export function formatPercent(value: number) {
  return `${Math.round((value <= 1 ? value * 100 : value) * 100) / 100}%`
}

export function formatDateTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '--'
}
