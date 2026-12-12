import React, { useEffect, useState } from 'react'
import { api, money, dateTimeLabel, gross, statusClass } from './api'

const TYPE_ICONS = { accident: '💥', theft: '🚨', flood: '🌊', glass: '🪟' }

/** Server tells us which actions are relevant for the current status (allowed_actions). */
const ACTIONS = {
  DOCS_PENDING: ['MOVE_TO_MANUAL_REVIEW', 'CLOSE'],
  MANUAL_REVIEW: ['REQUEST_DOCS', 'MOVE_TO_SENIOR_REVIEW', 'APPROVE', 'REJECT'],
  SENIOR_REVIEW: ['APPROVE', 'REJECT', 'REQUEST_DOCS'],
  REJECT_RECOMMENDED: ['REJECT', 'APPROVE', 'MOVE_TO_MANUAL_REVIEW'],
  CUSTOMER_CONFIRMATION_PENDING: ['MOVE_TO_MANUAL_REVIEW', 'CLOSE'],
  APPROVED: ['SETTLE', 'REJECT'],
  FAST_TRACK_APPROVED: ['SETTLE', 'REJECT'],
}

const NEEDS_AMOUNT = { APPROVE: true }
const NEEDS_REASON = { REJECT: true, CLOSE: true }
const RISKY = { REJECT: true, CLOSE: true }

export default function ClaimPanel({ claimId, onChanged, onClose, onOpenClaim }) {
  const [claim, setClaim] = useState(null)
  const [audit, setAudit] = useState([])
  const [notes, setNotes] = useState([])
  const [form, setForm] = useState(null) // pending action form: {action, amount?, reason?}
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [noteText, setNoteText] = useState('')
  const [noteVisible, setNoteVisible] = useState(true)

  const load = () => {
    Promise.all([
      api('/api/claims/' + claimId),
      api('/api/claims/' + claimId + '/audit'),
      api('/api/claims/' + claimId + '/notes'),
    ])
      .then(([c, a, n]) => {
        setClaim(c)
        setAudit(a)
        setNotes(n)
      })
      .catch((e) => setError(e.message))
  }

  useEffect(load, [claimId])

  const runAction = async (action, extra = {}) => {
    setBusy(true)
    setError('')
    try {
      await api('/api/claims/' + claimId + '/actions', {
        method: 'POST',
        body: JSON.stringify({ action, ...extra }),
      })
      setForm(null)
      load()
      onChanged()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  const addNote = async () => {
    if (!noteText.trim()) return
    setBusy(true)
    try {
      await api('/api/claims/' + claimId + '/notes', {
        method: 'POST',
        body: JSON.stringify({
          author: 'OPS',
          body: noteText.trim(),
          visible_to_customer: noteVisible,
        }),
      })
      setNoteText('')
      load()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }

  if (!claim) return <div className="panel-empty"><p className="muted">Loading…</p></div>

  // server-curated actions for this claim's current status (fallback for safety)
  const actions = (claim.allowed_actions && claim.allowed_actions.length > 0
    ? claim.allowed_actions
    : ACTIONS[claim.status]) || []
  const missing = claim.missing_documents || []

  return (
    <div className="panel">
      <div className="panel-head">
        <div>
          <div className="claim-id">{claim.claim_id}</div>
          <h2>
            {claim.policy?.holder_first_name}'s {claim.claim_type} claim
          </h2>
          <p className="muted small">
            {claim.policy?.vehicle?.make_model} · {claim.policy?.vehicle?.reg_no} · {claim.policy?.city} ·
            incident {dateTimeLabel(claim.incident_date)} · reported {dateTimeLabel(claim.reported_at)} ·
            in {claim.status.replace(/_/g, ' ').toLowerCase()} since {dateTimeLabel(claim.status_updated_at)}
          </p>
        </div>
        <div className="panel-head-right">
          <span className={'badge ' + statusClass(claim.status)}>{claim.status}</span>
          <button className="btn tiny ghost" onClick={onClose}>✕ close</button>
        </div>
      </div>

      {error && <div className="banner error">{error}</div>}

      <div className="panel-body">
        <div className="col">
          {(claim.flags?.length > 0 || claim.reminders_sent > 0) && (
            <div className="card">
              <h3>Flags & SLA</h3>
              <div className="decl-chips">
                {claim.flags?.map((f) => (
                  <span key={f} className="chip chip-red">⚑ {f}</span>
                ))}
                {claim.reminders_sent > 0 && (
                  <span className="chip chip-amber">
                    {claim.reminders_sent} reminder{claim.reminders_sent > 1 ? 's' : ''} sent
                    {claim.last_reminder_at ? ` (last ${dateTimeLabel(claim.last_reminder_at)})` : ''}
                  </span>
                )}
              </div>
              {claim.related_claims?.length > 0 && (
                <div className="related-claims">
                  <p className="muted small">Previous claims behind these flags — click to open:</p>
                  {claim.related_claims.map((r) => (
                    <button key={r.claim_id + r.relation} className="related-claim" onClick={() => onOpenClaim(r.claim_id)}>
                      <b>{r.claim_id}</b>
                      <span>{TYPE_ICONS[r.claim_type] || '📄'} {r.claim_type}</span>
                      <span className={'badge ' + statusClass(r.status)}>{r.status}</span>
                      <span className="muted small">incident {dateTimeLabel(r.incident_date)}</span>
                      {r.estimated_payable_inr != null && <span className="muted small">₹{r.estimated_payable_inr.toLocaleString('en-IN')}</span>}
                      {r.days_apart != null && (
                        <span className="chip chip-amber">{r.days_apart}d apart</span>
                      )}
                      <span className="muted small related-note">{r.relation}</span>
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}

          <div className="card">
            <h3>Incident</h3>
            <p>“{claim.description || '—'}”</p>
            <div className="decl-chips">
              <span className={'chip ' + (claim.declarations?.driver_had_valid_licence ? 'chip-green' : 'chip-red')}>
                licence {claim.declarations?.driver_had_valid_licence ? '✓' : '✗'}
              </span>
              <span className={'chip ' + (!claim.declarations?.alcohol_involved ? 'chip-green' : 'chip-red')}>
                alcohol {claim.declarations?.alcohol_involved ? '✗ involved' : '✓ none'}
              </span>
              <span className={'chip ' + (!claim.declarations?.commercial_use ? 'chip-green' : 'chip-red')}>
                commercial {claim.declarations?.commercial_use ? '✗ yes' : '✓ no'}
              </span>
              <span className="chip chip-gray">cause: {claim.declarations?.cause}</span>
              {claim.garage ? (
                <span className="chip chip-gray">
                  garage: {claim.garage.name} {claim.garage.network ? '(cashless)' : '(non-network)'}
                </span>
              ) : (
                <span className="chip chip-gray">no garage — total-loss claim</span>
              )}
            </div>
          </div>

          {claim.estimate?.length > 0 && (
            <div className="card">
              <h3>Estimate (gross {money(gross(claim.estimate))})</h3>
            <table className="table">
              <thead>
                <tr>
                  <th>Item</th>
                  <th>Part type</th>
                  <th className="num">Amount</th>
                </tr>
              </thead>
              <tbody>
                {claim.estimate?.map((l, i) => (
                  <tr key={i}>
                    <td>{l.item}</td>
                    <td>{l.part_type}</td>
                    <td className="num">{money(l.amount_inr)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            {claim.approved_amount_inr && (
              <p className="approved-line">Approved: <b>{money(claim.approved_amount_inr)}</b></p>
            )}
          </div>
          )}

          {claim.breakdown && (
            <div className="card">
              <h3>
                Payout calculation{' '}
                <span className="muted small">
                  (estimated payable <b>{money(claim.estimated_payable_inr)}</b>
                  {claim.approved_amount_inr ? <> · approved <b>{money(claim.approved_amount_inr)}</b></> : null}
                  {claim.breakdown.zero_dep_applied ? ' · zero-dep add-on applied' : ''}
                </span>
              </h3>
              <table className="table">
                <thead>
                  <tr>
                    <th>Item</th>
                    <th>Type</th>
                    <th className="num">Gross</th>
                    <th className="num">Dep. %</th>
                    <th className="num">After dep.</th>
                  </tr>
                </thead>
                <tbody>
                  {claim.breakdown.lines?.map((l, i) => (
                    <tr key={i}>
                      <td>{l.item}</td>
                      <td>{l.part_type}</td>
                      <td className="num">{money(l.gross_inr)}</td>
                      <td className="num">{l.depreciation_percent}%</td>
                      <td className="num">{money(l.amount_inr)}</td>
                    </tr>
                  ))}
                  <tr>
                    <td colSpan={4} className="muted">
                      {claim.breakdown.idv_cap_applied
                        ? `IDV cap applied (${money(claim.breakdown.idv_inr)})`
                        : 'After depreciation'}
                    </td>
                    <td className="num">{money(claim.breakdown.after_depreciation_inr)}</td>
                  </tr>
                  <tr>
                    <td colSpan={4} className="muted">Compulsory deductible</td>
                    <td className="num">− {money(claim.breakdown.deductible_inr)}</td>
                  </tr>
                  <tr>
                    <td colSpan={4}><b>Estimated payable</b></td>
                    <td className="num"><b>{money(claim.breakdown.payable_inr)}</b></td>
                  </tr>
                </tbody>
              </table>
            </div>
          )}

          <div className="card">
            <h3>Documents {missing.length > 0 ? `(${missing.length} missing)` : '(complete)'}</h3>
            <ul className="doc-list">
              {claim.required_documents?.map((d) => {
                const done = claim.documents_submitted?.includes(d)
                return (
                  <li key={d} className={done ? 'done' : 'missing'}>
                    {done ? '✓' : '○'} {d}
                  </li>
                )
              })}
            </ul>
          </div>
        </div>

        <div className="col">
          <div className="card">
            <h3>Actions</h3>
            {actions.length === 0 ? (
              <p className="muted small">This claim is in a terminal state — no further actions.</p>
            ) : (
              <div className="action-grid">
                {actions.map((a) => (
                  <button
                    key={a}
                    className={'btn ' + (RISKY[a] ? 'risky' : 'primary')}
                    disabled={busy}
                    onClick={() =>
                      NEEDS_AMOUNT[a] || NEEDS_REASON[a]
                        ? setForm({ action: a, amount: '', reason: '' })
                        : runAction(a)
                    }
                  >
                    {a.replace(/_/g, ' ')}
                  </button>
                ))}
              </div>
            )}

            {form && (
              <div className="action-form">
                <b>{form.action.replace(/_/g, ' ')}</b>
                {NEEDS_AMOUNT[form.action] && (
                  <label className="field">
                    Approved amount (₹)
                    <input
                      type="number"
                      value={form.amount}
                      onChange={(e) => setForm({ ...form, amount: e.target.value })}
                      placeholder="e.g. 9000"
                    />
                  </label>
                )}
                {NEEDS_REASON[form.action] && (
                  <label className="field">
                    Reason (required)
                    <input
                      value={form.reason}
                      onChange={(e) => setForm({ ...form, reason: e.target.value })}
                      placeholder="e.g. exclusion M-6 applies"
                    />
                  </label>
                )}
                <div className="form-row">
                  <button className="btn ghost" onClick={() => setForm(null)}>Cancel</button>
                  <button
                    className="btn primary"
                    disabled={busy || (NEEDS_AMOUNT[form.action] && !(Number(form.amount) > 0)) || (NEEDS_REASON[form.action] && !form.reason.trim())}
                    onClick={() =>
                      runAction(form.action, {
                        ...(NEEDS_AMOUNT[form.action] ? { approved_amount_inr: Number(form.amount) } : {}),
                        ...(form.reason ? { reason: form.reason } : {}),
                      })
                    }
                  >
                    Confirm
                  </button>
                </div>
              </div>
            )}
          </div>

          <div className="card">
            <h3>Conversation & notes</h3>
            <div className="chat">
              {notes.length === 0 && <p className="muted small">No notes yet.</p>}
              {notes.map((n) => (
                <div key={n.id} className="note-msg">
                  <b>{n.author}</b>
                  {!n.visible_to_customer && <span className="chip chip-red">internal</span>}
                  <p>{n.body}</p>
                  <span className="muted small">{dateTimeLabel(n.created_at)}</span>
                </div>
              ))}
            </div>
            <div className="note-input">
              <textarea
                rows={2}
                placeholder="Write to the customer (or an internal note)…"
                value={noteText}
                onChange={(e) => setNoteText(e.target.value)}
              />
              <label className="check">
                <input
                  type="checkbox"
                  checked={noteVisible}
                  onChange={(e) => setNoteVisible(e.target.checked)}
                />{' '}
                visible to customer
              </label>
              <button className="btn primary" disabled={busy || !noteText.trim()} onClick={addNote}>
                Add
              </button>
            </div>
          </div>

          <div className="card">
            <h3>Audit history</h3>
            <div className="audit-list">
              {audit.map((ev) => (
                <div key={ev.id} className="audit-row">
                  <span className="muted small">{dateTimeLabel(ev.created_at)}</span>
                  <b>{ev.actor}</b>
                  <span>{ev.action}</span>
                  {ev.old_status && (
                    <span className="muted small">
                      {ev.old_status} → {ev.new_status}
                    </span>
                  )}
                  {ev.detail && (
                    <code className="muted small">{JSON.stringify(ev.detail)}</code>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
