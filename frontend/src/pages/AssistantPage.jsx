import { useEffect, useRef, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import PageMotion from '../components/PageMotion'

const SUGGESTIONS = [
  'How many students do we have?',
  'Any pending verifications I should handle?',
  'Summarize student and course status for my scope',
  'What does my role allow me to do in this ERP?'
]

export default function AssistantPage() {
  const { user } = useAuth()
  const [configured, setConfigured] = useState(null)
  const [question, setQuestion] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [messages, setMessages] = useState([
    {
      role: 'assistant',
      text: `Hi ${user?.name || 'there'}. Ask about students, courses, tenants, or pending verifications. Answers use only your authorized ERP data.`
    }
  ])
  const bottomRef = useRef(null)

  useEffect(() => {
    api.get('/api/ai/status')
      .then(({ data }) => setConfigured(data.configured))
      .catch(() => setConfigured(false))
  }, [])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, busy])

  const ask = async (text) => {
    const q = (text || question).trim()
    if (!q || busy || configured === false) return
    setError('')
    setQuestion('')
    setMessages((prev) => [...prev, { role: 'user', text: q }])
    setBusy(true)
    try {
      const { data } = await api.post('/api/ai/ask', { question: q })
      setMessages((prev) => [...prev, { role: 'assistant', text: data.answer }])
    } catch (err) {
      const message = apiErrorMessage(err, 'Assistant request failed')
      setError(message)
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: message }
      ])
    } finally {
      setBusy(false)
    }
  }

  return (
    <PageMotion as="section" className="panel ai-panel">
      <p className="eyebrow">Gemini assistant</p>
      <h2>Campus AI chat</h2>
      <p className="lede">
        Tenant-aware answers for <strong>{user?.role}</strong>
        {user?.tenantId ? <> · {user.tenantName || user.tenantId}</> : null}.
        Context is built on the server from your JWT scope — not guessed by the model.
      </p>

      {configured === false && (
        <p className="form-error">
          Gemini is not configured. Set <code>GEMINI_API_KEY</code> and restart auth-service.
        </p>
      )}
      {error && <p className="form-error">{error}</p>}

      <div className="ai-suggestions">
        {SUGGESTIONS.map((s) => (
          <button key={s} type="button" className="chip-btn" disabled={busy || configured === false} onClick={() => ask(s)}>
            {s}
          </button>
        ))}
      </div>

      <div className="ai-chat">
        {messages.map((m, i) => (
          <div key={i} className={`ai-bubble ai-bubble--${m.role}`}>
            <span className="ai-bubble-label">{m.role === 'user' ? 'You' : 'Gemini'}</span>
            <p>{m.text}</p>
          </div>
        ))}
        {busy && <p className="muted">Thinking…</p>}
        <div ref={bottomRef} />
      </div>

      <form
        className="ai-ask-form"
        onSubmit={(e) => {
          e.preventDefault()
          ask(question)
        }}
      >
        <input
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={configured === false ? 'Configure GEMINI_API_KEY to enable chat…' : 'Ask about your campus data…'}
          maxLength={2000}
          disabled={busy || configured === false}
        />
        <button type="submit" disabled={busy || configured === false || !question.trim()}>
          Ask
        </button>
      </form>
    </PageMotion>
  )
}
