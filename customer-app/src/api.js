export const API = 'http://localhost:8080'

export async function api(path, options = {}) {
  const res = await fetch(API + path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (!res.ok) {
    let msg = res.status + ' error'
    try {
      const body = await res.json()
      if (body.error) msg = body.error
    } catch {
      /* ignore */
    }
    throw new Error(msg)
  }
  return res.json()
}

export function money(n) {
  if (n === null || n === undefined) return '—'
  return '₹' + Number(n).toLocaleString('en-IN')
}

export function timeAgo(iso) {
  if (!iso) return ''
  const diff = Date.now() - new Date(iso).getTime()
  const m = Math.floor(diff / 60000)
  if (m < 1) return 'just now'
  if (m < 60) return m + 'm ago'
  const h = Math.floor(m / 60)
  if (h < 24) return h + 'h ago'
  return Math.floor(h / 24) + 'd ago'
}

export function dateLabel(iso) {
  if (!iso) return '—'
  const d = new Date(iso)
  return d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })
}

export function dateTimeLabel(iso) {
  if (!iso) return '—'
  const d = new Date(iso)
  return (
    d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) +
    ', ' +
    d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' })
  )
}

/** Customer-facing status labels: internal scrutiny is never leaked. */
export function statusLabel(status) {
  const map = {
    DOCS_PENDING: 'Documents needed',
    MANUAL_REVIEW: 'Under review',
    SENIOR_REVIEW: 'Under review',
    REJECT_RECOMMENDED: 'Under review',
    CUSTOMER_CONFIRMATION_PENDING: 'Your confirmation needed',
    FAST_TRACK_APPROVED: 'Approved',
    APPROVED: 'Approved',
    SETTLED: 'Settled',
    REJECTED: 'Rejected',
    AUTO_CLOSED: 'Closed',
    WITHDRAWN: 'Withdrawn',
  }
  return map[status] || status
}

export function statusClass(status) {
  const map = {
    DOCS_PENDING: 'st-amber',
    CUSTOMER_CONFIRMATION_PENDING: 'st-amber',
    MANUAL_REVIEW: 'st-blue',
    SENIOR_REVIEW: 'st-blue',
    REJECT_RECOMMENDED: 'st-blue',
    FAST_TRACK_APPROVED: 'st-green',
    APPROVED: 'st-green',
    SETTLED: 'st-solid-green',
    REJECTED: 'st-red',
    AUTO_CLOSED: 'st-gray',
    WITHDRAWN: 'st-gray',
  }
  return map[status] || 'st-gray'
}
