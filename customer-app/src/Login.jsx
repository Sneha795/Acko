import React from 'react'

export default function Login({ onVerified }) {
  const [policyNo, setPolicyNo] = React.useState('')
  const [regNo, setRegNo] = React.useState('')
  const [busy, setBusy] = React.useState(false)
  const [error, setError] = React.useState('')

  const submit = async (e) => {
    e.preventDefault()
    if (!policyNo.trim() || !regNo.trim()) {
      setError('Please enter both your policy number and vehicle registration number.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = await fetch('http://localhost:8080/api/customer/verify', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ policy_no: policyNo.trim(), reg_no: regNo.trim() }),
      })
      if (!res.ok) {
        let msg = 'Verification failed. Please check your details.'
        try {
          const body = await res.json()
          if (body.error) msg = body.error
        } catch {
          /* ignore */
        }
        throw new Error(msg)
      }
      const policy = await res.json()
      onVerified({ policy, regNo: regNo.trim() })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="login-wrap">
      <form className="card login-card" onSubmit={submit}>
        <div className="brand big-brand">
          <span className="logo">a</span> Acko <b>Claims</b>
        </div>
        <h1>Access your claims</h1>
        <p className="muted">
          For your privacy, please verify with your policy number and vehicle
          registration number. We'll only show the claims on that policy.
        </p>

        {error && <div className="banner error">{error}</div>}

        <label className="field">
          Policy number
          <input
            placeholder="e.g. MP-1003"
            value={policyNo}
            onChange={(e) => setPolicyNo(e.target.value)}
            autoFocus
          />
        </label>
        <label className="field">
          Vehicle registration number
          <input
            placeholder="e.g. TS-09-EF-2468"
            value={regNo}
            onChange={(e) => setRegNo(e.target.value)}
          />
        </label>

        <button className="btn primary big" disabled={busy} type="submit">
          {busy ? 'Verifying…' : 'View my claims'}
        </button>
        <p className="muted small" style={{ marginTop: 14 }}>
          Details don't match? Double-check the policy number and registration
          number on your policy document.
        </p>
      </form>
    </main>
  )
}
