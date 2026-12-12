import React, { useEffect, useState } from 'react'
import { api, money, timeAgo, dateLabel, statusLabel, statusClass } from './api'
import Wizard from './Wizard.jsx'
import ClaimDetail from './ClaimDetail.jsx'
import Login from './Login.jsx'

export default function App() {
  const [view, setView] = useState({ name: 'home' }) // home | wizard | detail
  const [session, setSession] = useState(() => {
    try {
      const raw = localStorage.getItem('session')
      return raw ? JSON.parse(raw) : null
    } catch {
      return null
    }
  })
  const [claims, setClaims] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const { policy, regNo } = session || {}

  useEffect(() => {
    if (!session) {
      setClaims([])
      return
    }
    setLoading(true)
    api(
      '/api/customer/claims?policy_no=' +
        encodeURIComponent(policy.policy_no) +
        '&reg_no=' +
        encodeURIComponent(regNo),
    )
      .then((c) => {
        setClaims(c)
        setError('')
      })
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false))
  }, [session, view])

  const signIn = (s) => {
    localStorage.setItem('session', JSON.stringify(s))
    setSession(s)
    setView({ name: 'home' })
  }

  const signOut = () => {
    localStorage.removeItem('session')
    setSession(null)
    setClaims([])
  }

  if (!session) return <div className="app"><Login onVerified={signIn} /></div>

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <span className="logo">a</span> Acko <b>Claims</b>
        </div>
        <div className="topbar-right">
          <span className="whoami">
            {policy.holder_first_name} · {policy.vehicle.reg_no}
          </span>
          <button className="btn tiny ghost" onClick={signOut}>
            Sign out
          </button>
        </div>
      </header>

      {error && <div className="banner error">{error}</div>}

      {view.name === 'home' && (
        <main className="home">
          <div className="hero">
            <div>
              <h1>Hi {policy.holder_first_name}, your vehicle is covered.</h1>
              <p>
                {policy.vehicle.make_model} · {policy.vehicle.reg_no} · Insured value{' '}
                {money(policy.idv_inr)}
              </p>
            </div>
            <button className="btn primary big" onClick={() => setView({ name: 'wizard' })}>
              + File a new claim
            </button>
          </div>

          <h2 className="section-title">Your claims</h2>
          {loading && <p className="muted">Loading…</p>}
          {!loading && claims.length === 0 && (
            <div className="empty">No claims on this policy yet.</div>
          )}
          <div className="claim-grid">
            {claims.map((c) => (
              <div
                key={c.claim_id}
                className="card claim-card"
                onClick={() => setView({ name: 'detail', claimId: c.claim_id })}
              >
                <div className="claim-card-top">
                  <span className="claim-id">{c.claim_id}</span>
                  <span className={'badge ' + statusClass(c.status)}>
                    {statusLabel(c.status)}
                  </span>
                </div>
                <div className="claim-card-type">
                  {typeIcon(c.claim_type)} <b>{c.claim_type}</b> · incident{' '}
                  {dateLabel(c.incident_date)}
                </div>
                <div className="claim-card-bottom">
                  <span>
                    {c.approved_amount_inr
                      ? `Payout ${money(c.approved_amount_inr)}`
                      : `Estimate ${money(gross(c.estimate))}`}
                  </span>
                  <span className="muted small">updated {timeAgo(c.status_updated_at)}</span>
                </div>
              </div>
            ))}
          </div>
        </main>
      )}

      {view.name === 'wizard' && (
        <Wizard policy={policy} regNo={regNo} onCancel={() => setView({ name: 'home' })} onFiled={(claimId) => setView({ name: 'detail', claimId })} />
      )}

      {view.name === 'detail' && (
        <ClaimDetail claimId={view.claimId} onBack={() => setView({ name: 'home' })} />
      )}
    </div>
  )
}

export function typeIcon(t) {
  return { accident: '💥', theft: '🚨', flood: '🌊', glass: '🪟' }[t] || '📄'
}

export function gross(estimate) {
  return (estimate || []).reduce((s, l) => s + (l.amount_inr || 0), 0)
}
