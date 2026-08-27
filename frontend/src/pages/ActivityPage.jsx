import { useCallback, useEffect, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import { useTenantRealtime } from '../hooks/useTenantRealtime'
import PageMotion from '../components/PageMotion'

function formatWhen(value) {
  if (!value) return '—'
  try {
    return new Date(value).toLocaleString()
  } catch {
    return String(value)
  }
}

export default function ActivityPage() {
  const { user } = useAuth()
  const isSuper = user?.role === 'SUPER_ADMIN'
  const [items, setItems] = useState([])
  const [tenants, setTenants] = useState([])
  const [tenantFilter, setTenantFilter] = useState('')
  const [error, setError] = useState('')
  const [liveHint, setLiveHint] = useState('')
  const [summary, setSummary] = useState('')
  const [summaryBusy, setSummaryBusy] = useState(false)
  const [summaryError, setSummaryError] = useState('')

  const load = useCallback(async () => {
    const params = { limit: 80 }
    if (isSuper && tenantFilter) params.tenantId = tenantFilter
    const { data } = await api.get('/api/audit', { params })
    setItems(data)
    setError('')
  }, [isSuper, tenantFilter])

  useEffect(() => {
    load().catch((err) => setError(apiErrorMessage(err, 'Failed to load activity')))
  }, [load])

  useEffect(() => {
    if (!isSuper) return undefined
    api.get('/api/tenants')
      .then(({ data }) => setTenants(data.filter((t) => t.tenantCode !== 'PLATFORM')))
      .catch(() => {})
    return undefined
  }, [isSuper])

  useTenantRealtime({
    onActivityEvent: () => {
      setLiveHint('Live update received')
      load().catch(() => {})
      window.setTimeout(() => setLiveHint(''), 2500)
    }
  })

  const loadSummary = async () => {
    setSummaryBusy(true)
    setSummaryError('')
    try {
      const params = {}
      if (isSuper && tenantFilter) params.tenantId = tenantFilter
      const { data } = await api.post('/api/ai/audit-summary', {}, { params })
      setSummary(data.answer || '')
    } catch (err) {
      setSummaryError(apiErrorMessage(err, 'Audit summary failed'))
    } finally {
      setSummaryBusy(false)
    }
  }

  return (
    <PageMotion as="section" className="panel">
      <div className="panel-head">
        <div>
          <p className="eyebrow">Audit trail</p>
          <h2>Activity feed</h2>
          <p className="lede">
            Event-driven log of tenant, user, student, and course actions.
            {isSuper
              ? ' Platform view can show every college or one tenant.'
              : ' Scoped to your college; new events appear live over WebSocket.'}
          </p>
        </div>
        <div className="pill-row">
          {liveHint && <span className="pill live-pill">{liveHint}</span>}
          <button type="button" className="ghost-btn" disabled={summaryBusy} onClick={loadSummary}>
            {summaryBusy ? 'Summarizing…' : 'Gemini summary'}
          </button>
        </div>
      </div>

      {(summary || summaryError) && (
        <div className="ai-insights">
          <p className="eyebrow">AI audit summary</p>
          {summaryError ? <p className="form-error">{summaryError}</p> : <p className="ai-insights-body">{summary}</p>}
        </div>
      )}

      {isSuper && (
        <div className="toolbar-row">
          <label>
            Tenant filter
            <select value={tenantFilter} onChange={(e) => setTenantFilter(e.target.value)}>
              <option value="">All tenants</option>
              {tenants.map((t) => (
                <option key={t.tenantCode} value={t.tenantCode}>
                  {t.tenantName} ({t.tenantCode})
                </option>
              ))}
            </select>
          </label>
          <button type="button" className="ghost-btn" onClick={() => load().catch((err) => setError(apiErrorMessage(err, 'Refresh failed')))}>
            Refresh
          </button>
        </div>
      )}

      {!isSuper && (
        <div className="toolbar-row">
          <button type="button" className="ghost-btn" onClick={() => load().catch((err) => setError(apiErrorMessage(err, 'Refresh failed')))}>
            Refresh feed
          </button>
        </div>
      )}

      {error && <p className="form-error">{error}</p>}

      <div className="activity-feed">
        {items.length === 0 && <p className="muted">No activity recorded yet. Create a student or verify a user to see events.</p>}
        {items.map((item) => (
          <article key={item.id} className="activity-item">
            <div className="activity-meta">
              <span className={`activity-cat cat-${(item.category || '').toLowerCase()}`}>{item.category}</span>
              <span className="activity-action">{item.action}</span>
              <time dateTime={item.occurredAt}>{formatWhen(item.occurredAt)}</time>
            </div>
            <p className="activity-summary">{item.summary}</p>
            <p className="activity-actor">
              {item.actorUsername} · {item.actorRole} · tenant {item.tenantId}
            </p>
          </article>
        ))}
      </div>
    </PageMotion>
  )
}
