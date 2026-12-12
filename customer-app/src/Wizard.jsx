import React, { useEffect, useState } from 'react'
import { api, money } from './api'

export const REQUIRED_DOCS = {
  accident: ['RC', 'DRIVING_LICENCE', 'REPAIR_ESTIMATE', 'PHOTOS'],
  theft: ['RC', 'DRIVING_LICENCE', 'FIR', 'BOTH_KEYS'],
  flood: ['RC', 'PHOTOS', 'REPAIR_ESTIMATE'],
  glass: ['RC', 'PHOTOS', 'REPAIR_ESTIMATE'],
}

const TYPES = [
  { id: 'accident', icon: '💥', label: 'Accident', desc: 'Collision or road accident' },
  { id: 'theft', icon: '🚨', label: 'Theft', desc: 'Vehicle was stolen' },
  { id: 'flood', icon: '🌊', label: 'Flood', desc: 'Water / natural calamity damage' },
  { id: 'glass', icon: '🪟', label: 'Glass', desc: 'Cracked or broken glass' },
]

const PART_TYPES = ['metal', 'plastic', 'glass', 'paint', 'fibreglass', 'labour']

const ALL_CAUSES = [
  'collision',
  'fire',
  'flood',
  'theft',
  'glass',
  'mechanical_breakdown',
  'electrical_breakdown',
  'wear_and_tear',
]

/**
 * The flow is driven by the claim type: only relevant questions are asked.
 * A stolen vehicle is not at a garage and has no repair estimate yet, so a
 * theft claim skips the garage and estimate steps entirely — it is paid
 * against the vehicle's insured value. Driver-conduct questions (licence,
 * alcohol, commercial use) are not asked when no driver was involved.
 */
const FLOWS = {
  accident: {
    steps: ['incident', 'garage', 'details', 'estimateDocs'],
    toggles: ['licence', 'alcohol', 'commercial'],
    causes: ALL_CAUSES,
  },
  glass: {
    steps: ['incident', 'garage', 'details', 'estimateDocs'],
    toggles: ['licence', 'alcohol'],
    causes: ['glass', 'collision', 'fire'],
  },
  flood: {
    steps: ['incident', 'garage', 'estimateDocs'],
    toggles: [],
    causes: ['flood'],
  },
  theft: {
    steps: ['incident', 'docs'],
    toggles: [],
    causes: ['theft'],
  },
}

const STEP_TITLES = {
  incident: 'Incident',
  garage: 'Garage',
  details: 'Details',
  estimateDocs: 'Estimate & docs',
  docs: 'Documents',
}

const TOGGLES = {
  licence: { key: 'licence', label: 'Did the driver have a valid licence?' },
  alcohol: { key: 'alcohol', label: 'Was alcohol or any intoxicant involved?' },
  commercial: { key: 'commercial', label: 'Was the car used commercially (taxi / goods)?' },
}

export default function Wizard({ policy, regNo, onCancel, onFiled }) {
  const [step, setStep] = useState(0)
  const [garages, setGarages] = useState([])
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [result, setResult] = useState(null)

  const [form, setForm] = useState({
    claim_type: '',
    incident_date: new Date().toISOString().slice(0, 10),
    description: '',
    garage_id: '',
    cause: 'collision',
    licence: true,
    alcohol: false,
    commercial: false,
    estimate: [],
    documents: [],
  })
  const [sim, setSim] = useState(null)

  // Pre-submission financial simulator: recompute (debounced) whenever the
  // estimate changes. Uses the same backend payout + NCB logic as triage.
  useEffect(() => {
    const lines = form.estimate.filter((l) => l.item.trim() && l.amount_inr > 0)
    if (!form.claim_type || form.claim_type === 'theft' || lines.length === 0) {
      setSim(null)
      return
    }
    const t = setTimeout(() => {
      api('/api/customer/simulate', {
        method: 'POST',
        body: JSON.stringify({
          policy_no: policy.policy_no,
          reg_no: regNo,
          claim_type: form.claim_type,
          incident_date: form.incident_date,
          estimate: lines,
        }),
      })
        .then(setSim)
        .catch(() => setSim(null))
    }, 600)
    return () => clearTimeout(t)
  }, [form.estimate, form.incident_date, form.claim_type])

  useEffect(() => {
    api('/api/garages').then(setGarages).catch((e) => setError(e.message))
  }, [])

  const set = (patch) => setForm((f) => ({ ...f, ...patch }))

  const flow = FLOWS[form.claim_type] || { steps: ['incident'], toggles: [], causes: ALL_CAUSES }
  const steps = flow.steps
  const kind = steps[Math.min(step, steps.length - 1)]
  const isTheft = form.claim_type === 'theft'

  const requiredDocs = REQUIRED_DOCS[form.claim_type] || []
  const cityGarages = garages.filter((g) => g.city === policy.city)
  const otherGarages = garages.filter((g) => g.city !== policy.city)

  const pickType = (t) => {
    const f = FLOWS[t]
    set({
      claim_type: t,
      documents: [],
      cause: f.causes[0],
      garage_id: f.steps.includes('garage') ? form.garage_id : '',
      estimate: f.steps.includes('estimateDocs') ? form.estimate : [],
    })
    setStep(0)
  }

  const valid = {
    incident: !!form.claim_type && !!form.incident_date,
    garage: !!form.garage_id,
    details: !!form.cause,
    estimateDocs: form.estimate.length > 0 && form.estimate.every((l) => l.item.trim() && l.amount_inr > 0),
    docs: true,
  }

  const submit = async () => {
    setSubmitting(true)
    setError('')
    try {
      const claim = await api('/api/customer/claims', {
        method: 'POST',
        body: JSON.stringify({
          policy_no: policy.policy_no,
          reg_no: regNo,
          claim_type: form.claim_type,
          incident_date: form.incident_date,
          reported_at: new Date().toISOString(),
          garage_id: form.garage_id || undefined,
          description: form.description,
          declarations: {
            driver_had_valid_licence: form.licence,
            alcohol_involved: form.alcohol,
            commercial_use: form.commercial,
            cause: form.cause,
          },
          documents_submitted: form.documents,
          estimate: form.estimate,
        }),
      })
      setResult(claim)
    } catch (e) {
      setError(e.message)
    } finally {
      setSubmitting(false)
    }
  }

  if (result) {
    const docsMissing = result.missing_documents || []
    return (
      <main className="wizard">
        <div className="card result-card">
          <div className="result-icon">✅</div>
          <h1>Claim {result.claim_id} submitted</h1>
          <p className="muted">
            {result.policy?.holder_first_name}, we've got your {result.claim_type} claim.
          </p>
          <div className="result-status">
            <span className="badge st-blue">{result.status}</span>
            {result.estimated_payable_inr != null && (
              <p>
                ✅ Estimated payout: <b>{money(result.estimated_payable_inr)}</b>
                {result.breakdown?.deductible_inr ? ` (after ₹1,000 deductible and depreciation as per your policy)` : ''}
              </p>
            )}
            {docsMissing.length > 0 ? (
              <p>
                ⚠️ We still need <b>{docsMissing.join(', ')}</b> — upload them from the claim page
                to keep things moving.
              </p>
            ) : (
              <p>All documents received. Our team is reviewing your claim.</p>
            )}
          </div>
          <button className="btn primary" onClick={() => onFiled(result.claim_id)}>
            Track my claim
          </button>
        </div>
      </main>
    )
  }

  const last = steps.length - 1

  return (
    <main className="wizard">
      <div className="progress">
        {steps.map((k, i) => (
          <div
            key={k}
            className={'progress-step' + (i === step ? ' active' : '') + (i < step ? ' done' : '')}
          >
            <span className="progress-dot">{i < step ? '✓' : i + 1}</span>
            <span className="progress-label">{STEP_TITLES[k]}</span>
          </div>
        ))}
      </div>

      <div className="card wizard-card">
        <div className="wizard-policy">
          Filing a claim for <b>{policy.vehicle.make_model}</b> · {policy.vehicle.reg_no} · policy{' '}
          {policy.policy_no}
        </div>

        {error && <div className="banner error">{error}</div>}

        {kind === 'incident' && (
          <div className="step">
            <h2>What happened?</h2>
            <div className="type-grid">
              {TYPES.map((t) => (
                <button
                  key={t.id}
                  className={'choice type-choice' + (form.claim_type === t.id ? ' selected' : '')}
                  onClick={() => pickType(t.id)}
                >
                  <span className="type-icon">{t.icon}</span>
                  <b>{t.label}</b>
                  <span className="muted small">{t.desc}</span>
                </button>
              ))}
            </div>
            <label className="field">
              When did it happen?
              <input
                type="date"
                value={form.incident_date}
                max={new Date().toISOString().slice(0, 10)}
                onChange={(e) => set({ incident_date: e.target.value })}
              />
            </label>
            <label className="field">
              Describe what happened (a sentence is fine)
              <textarea
                rows={3}
                placeholder={
                  isTheft
                    ? 'e.g. Car stolen from the office parking lot around 6 pm.'
                    : 'e.g. Rear-ended at a signal near my house.'
                }
                value={form.description}
                onChange={(e) => set({ description: e.target.value })}
              />
            </label>
          </div>
        )}

        {kind === 'garage' && (
          <div className="step">
            <h2>Where will the vehicle be repaired?</h2>
            <p className="muted small">
              Network garages offer cashless repair — you pay nothing upfront.
            </p>
            {[
              ['Near you', cityGarages],
              ['Other cities', otherGarages],
            ].map(([title, list]) =>
              list.length ? (
                <div key={title} className="garage-group">
                  <h4>{title}</h4>
                  {list.map((g) => (
                    <label
                      key={g.garage_id}
                      className={'choice' + (form.garage_id === g.garage_id ? ' selected' : '')}
                    >
                      <input
                        type="radio"
                        name="garage"
                        checked={form.garage_id === g.garage_id}
                        onChange={() => set({ garage_id: g.garage_id })}
                      />
                      <div>
                        <b>{g.name}</b>
                        <div className="muted small">{g.city}</div>
                      </div>
                      <span className={'chip ' + (g.network ? 'chip-green' : 'chip-gray')}>
                        {g.network ? '✓ Cashless' : 'Reimburse'}
                      </span>
                    </label>
                  ))}
                </div>
              ) : null,
            )}
          </div>
        )}

        {kind === 'details' && (
          <div className="step">
            <h2>A few quick declarations</h2>
            {flow.toggles.length === 0 ? (
              <p className="muted">Nothing to declare for this claim type.</p>
            ) : (
              <div className="toggle-rows">
                {flow.toggles.map((t) => (
                  <Toggle
                    key={t}
                    label={TOGGLES[t].label}
                    value={form[t]}
                    onChange={(v) => set({ [t]: v })}
                    yes="Yes"
                    no="No"
                  />
                ))}
              </div>
            )}
            <label className="field">
              What caused the damage?
              {flow.causes.length === 1 ? (
                <input readOnly value={flow.causes[0].replace(/_/g, ' ')} />
              ) : (
                <select value={form.cause} onChange={(e) => set({ cause: e.target.value })}>
                  {flow.causes.map((c) => (
                    <option key={c} value={c}>
                      {c.replace(/_/g, ' ')}
                    </option>
                  ))}
                </select>
              )}
            </label>
          </div>
        )}

        {(kind === 'estimateDocs' || kind === 'docs') && (
          <div className="step">
            {kind === 'estimateDocs' ? (
              <>
                <h2>Repair estimate & documents</h2>
                <h4>Estimate lines</h4>
                {form.estimate.map((line, i) => (
                  <div key={i} className="estimate-row">
                    <input
                      placeholder="Part (e.g. Front bumper)"
                      value={line.item}
                      onChange={(e) => updateLine(i, { item: e.target.value })}
                    />
                    <select
                      value={line.part_type}
                      onChange={(e) => updateLine(i, { part_type: e.target.value })}
                    >
                      {PART_TYPES.map((p) => (
                        <option key={p}>{p}</option>
                      ))}
                    </select>
                    <input
                      type="number"
                      placeholder="₹"
                      value={line.amount_inr || ''}
                      onChange={(e) => updateLine(i, { amount_inr: Number(e.target.value) || 0 })}
                    />
                    <button className="btn ghost danger" onClick={() => removeLine(i)}>
                      ✕
                    </button>
                  </div>
                ))}
                <button className="btn ghost" onClick={addLine}>
                  + Add estimate line
                </button>

                {sim && (
                  <div className="sim-card">
                    <h4>💰 Should you claim, or pay yourself?</h4>
                    <p className="muted small">
                      Your repair costs {money(sim.repair_cost_inr)}. Here's how claiming compares —
                      a paid claim resets your No-Claim Bonus for next year.
                    </p>
                    <div className="sim-grid">
                      <div className="sim-col">
                        <b>If you claim</b>
                        <div>Insurance pays <b>{money(sim.estimated_payout_inr)}</b></div>
                        <div className="muted small">
                          after depreciation −{money(sim.total_depreciation_inr)} · deductible −{money(sim.deductible_inr)}
                          {sim.zero_dep_applied ? ' · zero-dep add-on applied' : ''}
                        </div>
                        <div className="muted small">
                          you still pay the rest: {money(Math.max(0, sim.repair_cost_inr - sim.estimated_payout_inr))}
                        </div>
                        <div className="muted small">
                          NCB resets: +{money(sim.ncb_stake_inr)} on next year's premium
                        </div>
                        <div className="sim-net">
                          net benefit of claiming <b>{money(sim.net_benefit_of_claiming_inr)}</b>
                        </div>
                      </div>
                      <div className="sim-col">
                        <b>If you pay yourself</b>
                        <div>You pay <b>{money(sim.repair_cost_inr)}</b></div>
                        <div className="muted small">
                          the full repair bill out of pocket
                        </div>
                        <div className="muted small">
                          you keep your {sim.ncb_percent}% NCB — {money(sim.ncb_stake_inr)} saved next year
                        </div>
                      </div>
                    </div>
                    <div className={'sim-verdict ' + (sim.recommendation === 'CLAIM' ? 'good' : sim.recommendation === 'PAY_YOURSELF' ? 'bad' : '')}>
                      {sim.recommendation === 'CLAIM' && (
                        <>👍 Claiming works out better for you — you come out {money(sim.net_benefit_of_claiming_inr)} ahead of paying yourself.</>
                      )}
                      {sim.recommendation === 'PAY_YOURSELF' && (
                        <>🤔 Paying yourself saves you about {money(-sim.net_benefit_of_claiming_inr)} — claiming would cost more in lost NCB than it pays.</>
                      )}
                      {sim.recommendation === 'NEUTRAL' && (
                        <>⚖️ It's about even either way — the payout roughly equals the NCB you'd lose.</>
                      )}
                    </div>
                    <p className="muted small">
                      An estimate to help you decide — the final call is yours, and claiming is always
                      your right under the policy. Actual settlement may vary after review.
                    </p>
                  </div>
                )}
              </>
            ) : (
              <>
                <h2>Documents for your theft claim</h2>
                <p className="muted small">
                  A stolen vehicle is a total-loss claim — it is paid against your vehicle's
                  insured value of <b>{money(policy.idv_inr)}</b>, so no repair estimate is
                  needed.
                </p>
              </>
            )}

            <h4 style={{ marginTop: 24 }}>
              Documents for {form.claim_type?.startsWith('a') ? 'an' : 'a'}{' '}
              {form.claim_type || '…'} claim
            </h4>
            <p className="muted small">
              Tick the ones you can attach right now — you can upload the rest later.
            </p>
            <div className="doc-checks">
              {requiredDocs.map((d) => (
                <label key={d} className="doc-check">
                  <input
                    type="checkbox"
                    checked={form.documents.includes(d)}
                    onChange={(e) =>
                      set({
                        documents: e.target.checked
                          ? [...form.documents, d]
                          : form.documents.filter((x) => x !== d),
                      })
                    }
                  />
                  {docLabel(d)}
                </label>
              ))}
            </div>
          </div>
        )}

        <div className="wizard-nav">
          <button className="btn ghost" onClick={step === 0 ? onCancel : () => setStep(step - 1)}>
            {step === 0 ? 'Cancel' : '← Back'}
          </button>
          {step < last ? (
            <button className="btn primary" disabled={!valid[kind]} onClick={() => setStep(step + 1)}>
              Next →
            </button>
          ) : (
            <button className="btn primary" disabled={!valid[kind] || submitting} onClick={submit}>
              {submitting ? 'Submitting…' : 'Submit claim'}
            </button>
          )}
        </div>
      </div>
    </main>
  )

  function addLine() {
    set({ estimate: [...form.estimate, { item: '', part_type: 'metal', amount_inr: 0 }] })
  }
  function updateLine(i, patch) {
    set({ estimate: form.estimate.map((l, j) => (j === i ? { ...l, ...patch } : l)) })
  }
  function removeLine(i) {
    set({ estimate: form.estimate.filter((_, j) => j !== i) })
  }
}

function Toggle({ label, value, onChange, yes, no }) {
  return (
    <div className="toggle-row">
      <span>{label}</span>
      <div className="toggle-buttons">
        <button className={'btn tiny ' + (value ? 'primary' : 'ghost')} onClick={() => onChange(true)}>
          {yes}
        </button>
        <button className={'btn tiny ' + (!value ? 'primary' : 'ghost')} onClick={() => onChange(false)}>
          {no}
        </button>
      </div>
    </div>
  )
}

export function docLabel(d) {
  return (
    {
      RC: 'Registration certificate (RC)',
      DRIVING_LICENCE: 'Driving licence',
      REPAIR_ESTIMATE: 'Repair estimate',
      PHOTOS: 'Photos of the damage',
      FIR: 'Police FIR copy',
      BOTH_KEYS: 'Both car keys',
    }[d] || d
  )
}
