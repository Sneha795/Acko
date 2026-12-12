import React, { useEffect, useState } from 'react'
import { api, money, timeAgo, dateTimeLabel, statusLabel, statusClass } from './api'
import { docLabel, REQUIRED_DOCS } from './Wizard.jsx'

export default function ClaimDetail({ claimId, onBack }) {
  const [claim, setClaim] = useState(null)
  const [audit, setAudit] = useState([])
  const [notes, setNotes] = useState([])
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const load = () => {
    Promise.all([
      api('/api/claims/' + claimId),
      api('/api/claims/' + claimId + '/audit'),
      api('/api/claims/' + claimId + '/notes?visible_only=true'),
    ])
      .then(([c, a, n]) => {
        setClaim(c)
        setAudit(a)
        setNotes(n)
      })
      .catch((e) => setError(e.message))
  }

  useEffect(load, [claimId])

  const uploadDoc = async (doc) => {
    setBusy(true)
    try {
      await api('/api/claims/' + claimId + '/documents', {
        method: 'POST',
        body: JSON.stringify({ documents: [doc] }),
      })
      load()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const sendMessage = async () => {
    if (!message.trim()) return
    setBusy(true)
    try {
      await api('/api/claims/' + claimId + '/notes', {
        method: 'POST',
        body: JSON.stringify({ author: 'CUSTOMER', body: message.trim() }),
      })
      setMessage('')
      load()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (error) return <main className="detail"><div className="banner error">{error}</div><button className="btn ghost" onClick={onBack}>← Back</button></main>
  if (!claim) return <main className="detail"><p className="muted">Loading…</p></main>

  const missing = claim.missing_documents || []
  const closed = ['SETTLED', 'REJECTED', 'AUTO_CLOSED', 'WITHDRAWN'].includes(claim.status)

  return (
    <main className="detail">
      <button className="btn ghost back-btn" onClick={onBack}>← All claims</button>

      <div className="detail-hero card">
        <div>
          <div className="claim-id">{claim.claim_id}</div>
          <h1>{claim.claim_type[0].toUpperCase() + claim.claim_type.slice(1)} claim</h1>
          <p className="muted">
            Incident on {dateTimeLabel(claim.incident_date)}
            {claim.garage && (
              <> · {claim.garage.name}{claim.garage.network ? ' (cashless)' : ' (reimbursement)'}</>
            )}
          </p>
        </div>
        <div className="hero-right">
          <span className={'badge big ' + statusClass(claim.status)}>{statusLabel(claim.status)}</span>
          <div className="payout">
            <span className="muted small">
              {claim.approved_amount_inr
                ? 'Payout'
                : claim.estimated_payable_inr != null
                  ? 'Estimated payout'
                  : 'Repair estimate'}
            </span>
            <b>
              {claim.approved_amount_inr
                ? money(claim.approved_amount_inr)
                : claim.estimated_payable_inr != null
                  ? money(claim.estimated_payable_inr)
                  : money(gross(claim.estimate))}
            </b>
          </div>
        </div>
      </div>

      <div className="action-banner card">
        {nextSteps(claim)}
        {claim.status === 'DOCS_PENDING' && (
          <div className="upload-buttons">
            {missing.map((d) => (
              <button key={d} className="btn primary" disabled={busy} onClick={() => uploadDoc(d)}>
                📎 Upload {docLabel(d)}
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="detail-columns">
        <div className="left-col">
        <div className="card">
          {claim.breakdown ? (
            <>
              <h3>Payout breakdown</h3>
              <table className="bd-table">
                <thead>
                  <tr><th>Part</th><th>Type</th><th className="num">Cost</th><th className="num">Dep.</th><th className="num">Payable</th></tr>
                </thead>
                <tbody>
                  {claim.breakdown.lines.map((l, i) => (
                    <tr key={i}>
                      <td>{l.item}</td>
                      <td className="muted">{l.part_type}</td>
                      <td className="num">{money(l.gross_inr)}</td>
                      <td className="num">{l.depreciation_percent}%</td>
                      <td className="num">{money(l.amount_inr)}</td>
                    </tr>
                  ))}
                  <tr className="bd-total">
                    <td colSpan={4}>
                      {claim.breakdown.idv_cap_applied ? 'After IDV cap (' + money(claim.breakdown.idv_inr) + ')' : 'After depreciation'}
                    </td>
                    <td className="num">{money(claim.breakdown.after_depreciation_inr)}</td>
                  </tr>
                  <tr>
                    <td colSpan={4} className="muted">Compulsory deductible</td>
                    <td className="num">− {money(claim.breakdown.deductible_inr)}</td>
                  </tr>
                  <tr className="bd-total">
                    <td colSpan={4}>Estimated payout {claim.breakdown.zero_dep_applied ? '(zero-dep add-on applied)' : ''}</td>
                    <td className="num"><b>{money(claim.breakdown.payable_inr)}</b></td>
                  </tr>
                </tbody>
              </table>
            </>
          ) : (
            <h3>Repair estimate</h3>
          )}
          {claim.breakdown == null && (
            <p className="muted">Total estimate {money(gross(claim.estimate))}. A payout estimate appears once the claim is assessed.</p>
          )}
        </div>

        <div className="card">
          <h3>Claim timeline</h3>
          <div className="timeline">
            {audit.map((ev) => (
              <TimelineEvent key={ev.id} ev={ev} />
            ))}
          </div>
        </div>
        </div>

        <div>
          <div className="card">
            <h3>Documents</h3>
            <ul className="doc-list">
              {(claim.required_documents || []).map((d) => {
                const done = (claim.documents_submitted || []).includes(d)
                return (
                  <li key={d} className={done ? 'done' : 'missing'}>
                    <span>{done ? '✓' : '○'} {docLabel(d)}</span>
                    {!done && !closed && claim.status === 'DOCS_PENDING' && (
                      <button className="btn tiny ghost" disabled={busy} onClick={() => uploadDoc(d)}>Upload</button>
                    )}
                  </li>
                )
              })}
            </ul>
            {claim.status === 'DOCS_PENDING' && missing.length > 0 && (
              <p className="muted small">Uploaded documents go straight to our claims team.</p>
            )}
          </div>

          <div className="card">
            <h3>Conversation</h3>
            <div className="chat">
              {notes.length === 0 && <p className="muted small">No messages yet.</p>}
              {notes.map((n) => (
                <div key={n.id} className={'chat-msg ' + (n.author === 'CUSTOMER' ? 'mine' : 'theirs')}>
                  <p>{n.body}</p>
                  <span className="muted small">{n.author === 'CUSTOMER' ? 'You' : 'Acko team'} · {timeAgo(n.created_at)}</span>
                </div>
              ))}
            </div>
            <div className="chat-input">
              <input
                placeholder="Ask us anything about this claim…"
                value={message}
                onChange={(e) => setMessage(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && sendMessage()}
              />
              <button className="btn primary" disabled={busy || !message.trim()} onClick={sendMessage}>Send</button>
            </div>
          </div>
        </div>
      </div>
    </main>
  )
}

function nextSteps(claim) {
  const missing = claim.missing_documents || []
  if (claim.status === 'DOCS_PENDING')
    return (
      <>
        <b>⚡ Action needed from you</b>
        <p>
          Upload {missing.length === 1 ? 'this document' : 'these documents'} to keep your claim moving:
          {' '}
          {missing.map((d) => <span key={d} className="chip chip-amber">{docLabel(d)}</span>)}
        </p>
      </>
    )
  if (['MANUAL_REVIEW', 'SENIOR_REVIEW', 'REJECT_RECOMMENDED'].includes(claim.status))
    return (
      <>
        <b>🙌 We're on it</b>
        <p>Your claim is with our claims team. Nothing needed from you right now — we'll message you here as soon as there's an update.</p>
      </>
    )
  if (['APPROVED', 'FAST_TRACK_APPROVED'].includes(claim.status))
    return (
      <>
        <b>✅ Approved</b>
        <p>
          We'll pay {money(claim.approved_amount_inr ?? claim.estimated_payable_inr)}.
          {claim.garage
            ? claim.garage.network
              ? ` Cashless repair at ${claim.garage.name} — just drop your car off.`
              : ' Pay the garage and we will reimburse you.'
            : ' The payout will be transferred to your bank account.'}
        </p>
      </>
    )
  if (claim.status === 'SETTLED')
    return (
      <>
        <b>🏁 Claim settled</b>
        <p>{money(claim.approved_amount_inr)} has been paid out. Thanks for bearing with us!</p>
      </>
    )
  if (claim.status === 'REJECTED')
    return (
      <>
        <b>Claim closed</b>
        <p>This claim was not payable under your policy. Check the conversation below or reply here if you have questions.</p>
      </>
    )
  if (claim.status === 'AUTO_CLOSED')
    return (
      <>
        <b>Claim closed</b>
        <p>We closed this claim as we didn't receive the pending documents. Reply here if you'd like to reopen it.</p>
      </>
    )
  return <b>Status: {statusLabel(claim.status)}</b>
}

function TimelineEvent({ ev }) {
  const label = {
    CLAIM_FILED: 'Claim submitted',
    SEEDED: 'Claim recorded',
    STATUS_CHANGED: 'Status updated',
    DOCUMENTS_UPLOADED: 'Documents uploaded',
    NOTE_ADDED: 'New message',
    AUTO_TRIAGED: 'Claim assessed',
    SLA_REMINDER: 'Document reminder sent',
    SLA_AUTO_CLOSED: 'Claim closed automatically',
    SLA_BREACH: 'Escalated to our team',
  }[ev.action] || ev.action
  const detail =
    ev.action === 'STATUS_CHANGED'
      ? `${statusLabel(ev.old_status) || '—'} → ${statusLabel(ev.new_status) || '—'}`
      : ev.action === 'DOCUMENTS_UPLOADED'
        ? (ev.detail?.documents || []).join(', ')
        : ''
  return (
    <div className="tl-event">
      <div className="tl-dot">●</div>
      <div className="tl-body">
        <b>{label}</b>
        {detail && <span className="muted small"> · {detail}</span>}
        <div className="muted small">{dateTimeLabel(ev.created_at)}</div>
      </div>
    </div>
  )
}

function gross(estimate) {
  return (estimate || []).reduce((s, l) => s + (l.amount_inr || 0), 0)
}
