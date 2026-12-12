import React, { useEffect, useMemo, useState } from 'react'
import { api, money, timeAgo, dateTimeLabel, gross, statusClass } from './api'
import ClaimPanel from './ClaimPanel.jsx'

const STATUS_ORDER = [
  'DOCS_PENDING',
  'MANUAL_REVIEW',
  'SENIOR_REVIEW',
  'REJECT_RECOMMENDED',
  'CUSTOMER_CONFIRMATION_PENDING',
  'FAST_TRACK_APPROVED',
  'APPROVED',
  'SETTLED',
  'REJECTED',
  'AUTO_CLOSED',
  'WITHDRAWN',
]

const TYPE_ICONS = { accident: '💥', theft: '🚨', flood: '🌊', glass: '🪟' }

/**
 * SLA-priority score for "which claim needs attention first".
 * Mirrors the B5 SLA clock: docs pending → reminder due at 3d, auto-close at 5d;
 * review queues shouldn't sit long either. Higher = more urgent.
 * Terminal claims are never urgent.
 */
export function urgency(claim, now = Date.now()) {
  if (['SETTLED', 'REJECTED', 'AUTO_CLOSED', 'WITHDRAWN'].includes(claim.status))
    return { level: 'none', score: -1, days: null, why: 'closed' }
  const days = claim.status_updated_at
    ? (now - new Date(claim.status_updated_at).getTime()) / 86400000
    : 0
  if (claim.status === 'DOCS_PENDING') {
    if (days >= 5) return { level: 'critical', score: 100 + days, days, why: 'auto-close imminent (5-day SLA)' }
    if (days >= 3) return { level: 'high', score: 60 + days, days, why: 'reminder overdue (3-day SLA)' }
    return { level: 'medium', score: 30 + days, days, why: 'awaiting customer documents' }
  }
  if (claim.status === 'REJECT_RECOMMENDED')
    return { level: 'high', score: 70 + days, days, why: 'rejection needs human confirmation' }
  if (days >= 5) return { level: 'high', score: 55 + days, days, why: 'idle 5+ days in review' }
  if (days >= 2) return { level: 'medium', score: 35 + days, days, why: 'idle in review' }
  return { level: 'low', score: 10 + days, days, why: 'recently updated' }
}

const URGENCY_CLASS = { critical: 'urg-critical', high: 'urg-high', medium: 'urg-medium', low: 'urg-low' }
const URGENCY_LABEL = { critical: 'CRITICAL', high: 'HIGH', medium: 'MEDIUM', low: 'LOW' }

export default function App() {
  const [claims, setClaims] = useState([])
  const [summary, setSummary] = useState(null)
  const [selected, setSelected] = useState(null)
  const [error, setError] = useState('')
  const [refreshKey, setRefreshKey] = useState(0)

  // toolbar state
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('OPEN') // OPEN | ALL | specific status
  const [typeFilter, setTypeFilter] = useState('ALL')
  const [sortBy, setSortBy] = useState('SLA') // SLA | OLDEST | VALUE
  const [collapsed, setCollapsed] = useState({})

  useEffect(() => {
    Promise.all([api('/api/claims'), api('/api/ops/summary')])
      .then(([c, s]) => {
        setClaims(c)
        setSummary(s)
      })
      .catch((e) => setError(e.message))
  }, [refreshKey])

  const refresh = () => setRefreshKey((k) => k + 1)

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    let list = claims.filter((c) => {
      if (statusFilter === 'OPEN') {
        if (['SETTLED', 'REJECTED', 'AUTO_CLOSED', 'WITHDRAWN'].includes(c.status)) return false
      } else if (statusFilter !== 'ALL' && c.status !== statusFilter) {
        return false
      }
      if (typeFilter !== 'ALL' && c.claim_type !== typeFilter) return false
      if (!q) return true
      const hay = [
        c.claim_id,
        c.policy_no,
        c.claim_type,
        c.status,
        c.description || '',
        c.policy?.holder_first_name || '',
        c.policy?.city || '',
        c.policy?.vehicle?.reg_no || '',
        c.policy?.vehicle?.make_model || '',
        c.garage?.name || '',
        ...(c.flags || []),
      ]
        .join(' ')
        .toLowerCase()
      return hay.includes(q)
    })
    // sort within + across the whole list
    const value = (c) => (c.approved_amount_inr
      ?? (c.estimate?.length > 0 ? gross(c.estimate) : c.estimated_payable_inr))
    list = [...list].sort((a, b) => {
      if (sortBy === 'SLA') return urgency(b).score - urgency(a).score
      if (sortBy === 'VALUE') return value(b) - value(a)
      return new Date(a.status_updated_at || a.reported_at) - new Date(b.status_updated_at || b.reported_at)
    })
    return list
  }, [claims, search, statusFilter, typeFilter, sortBy])

  // group by status, statuses in workflow order
  const groups = useMemo(() => {
    const map = new Map(STATUS_ORDER.map((s) => [s, []]))
    for (const c of filtered) {
      if (!map.has(c.status)) map.set(c.status, [])
      map.get(c.status).push(c)
    }
    return [...map.entries()].filter(([, list]) => list.length > 0)
  }, [filtered])

  const openCount = claims.filter(
    (c) => !['SETTLED', 'REJECTED', 'AUTO_CLOSED', 'WITHDRAWN'].includes(c.status),
  ).length
  const urgentCount = claims.filter((c) => ['critical', 'high'].includes(urgency(c).level)).length

  return (
    <div className="ops">
      <header className="topbar">
        <div className="brand">
          <span className="logo">a</span> Acko <b>Claims Ops</b>
        </div>
        <div className="summary-chips">
          <span className="chip-total">{claims.length} claims</span>
          <span className="chip-open">{openCount} open</span>
          {urgentCount > 0 && <span className="chip-urgent">⚠ {urgentCount} need attention</span>}
        </div>
        <button className="btn ghost" onClick={refresh}>⟳ Refresh</button>
      </header>

      {error && <div className="banner error">{error}</div>}

      <div className="toolbar card">
        <input
          className="search"
          placeholder="🔍 Search claim ID, customer, policy, city, flag…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="OPEN">Open claims</option>
          <option value="ALL">All statuses</option>
          {STATUS_ORDER.map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
        <select value={typeFilter} onChange={(e) => setTypeFilter(e.target.value)}>
          <option value="ALL">All types</option>
          <option value="accident">Accident</option>
          <option value="theft">Theft</option>
          <option value="flood">Flood</option>
          <option value="glass">Glass</option>
        </select>
        <select value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
          <option value="SLA">Sort: SLA priority</option>
          <option value="OLDEST">Sort: Oldest first</option>
          <option value="VALUE">Sort: Highest value</option>
        </select>
      </div>

      <div className="ops-body">
        <div className="queue">
          {groups.length === 0 && (
            <div className="lane-empty">No claims match your filters.</div>
          )}
          {groups.map(([status, list]) => {
            const isCollapsed = collapsed[status]
            return (
              <section key={status} className="group">
                <button
                  className="group-head"
                  onClick={() => setCollapsed((c) => ({ ...c, [status]: !c[status] }))}
                >
                  <span className={'badge ' + statusClass(status)}>{status}</span>
                  <span className="group-count">{list.length}</span>
                  <span className="group-urgent">
                    {list.filter((c) => ['critical', 'high'].includes(urgency(c).level)).length > 0 &&
                      `⚠ ${list.filter((c) => ['critical', 'high'].includes(urgency(c).level)).length} urgent`}
                  </span>
                  <span className="muted small">
                    {list.length === 1 ? 'claim' : 'claims'} · sorted by {sortByLabel(sortBy)}
                  </span>
                  <span className="chev">{isCollapsed ? '▸' : '▾'}</span>
                </button>
                {!isCollapsed && (
                  <div className="group-rows">
                    {list.map((c) => (
                      <ClaimRow
                        key={c.claim_id}
                        claim={c}
                        selected={selected === c.claim_id}
                        onSelect={() => setSelected(c.claim_id)}
                      />
                    ))}
                  </div>
                )}
              </section>
            )
          })}
        </div>

        {selected ? (
          <ClaimPanel
            claimId={selected}
            onChanged={refresh}
            onClose={() => setSelected(null)}
            onOpenClaim={(id) => setSelected(id)}
          />
        ) : (
          <div className="panel-empty">
            <div className="card">
              <h3>Pick a claim</h3>
              <p className="muted">
                Rows are ordered by SLA priority — critical items (auto-close imminent, overdue
                reminders, idle reviews) come first. Select a claim to review and act.
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

function sortByLabel(s) {
  return { SLA: 'SLA priority', OLDEST: 'age', VALUE: 'value' }[s]
}

function ClaimRow({ claim, selected, onSelect }) {
  const u = urgency(claim)
  const value = claim.approved_amount_inr
    ?? (claim.estimate?.length > 0 ? gross(claim.estimate) : claim.estimated_payable_inr)
  const flags = claim.flags || []
  return (
    <button
      className={'row' + (selected ? ' selected' : '')}
      onClick={onSelect}
    >
      <div className="row-main">
        <div className="row-top">
          <span className="claim-id">{claim.claim_id}</span>
          <span className="row-type">{TYPE_ICONS[claim.claim_type] || '📄'} {claim.claim_type}</span>
          <span className="row-holder">
            {claim.policy?.holder_first_name} · {claim.policy?.city}
          </span>
          <span className="row-reg muted small">{claim.policy?.vehicle?.reg_no}</span>
        </div>
        {(flags.length > 0 || claim.missing_documents?.length > 0) && (
          <div className="row-flags">
            {flags.map((f) => (
              <span key={f} className="chip chip-red">⚑ {f}</span>
            ))}
            {claim.missing_documents?.length > 0 && (
              <span className="chip chip-amber">
                ⚠ {claim.missing_documents.length} doc{claim.missing_documents.length > 1 ? 's' : ''} missing
              </span>
            )}
          </div>
        )}
      </div>
      <div className="row-side">
        <span className="row-value">{money(value)}</span>
        {u.level !== 'none' && (
          <span className={'urg ' + URGENCY_CLASS[u.level]} title={u.why}>
            {URGENCY_LABEL[u.level]} · {Math.floor(u.days)}d
          </span>
        )}
        <span className="muted small">{timeAgo(claim.status_updated_at)}</span>
      </div>
    </button>
  )
}
