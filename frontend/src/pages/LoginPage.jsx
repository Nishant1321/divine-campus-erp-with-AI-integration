import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import AuthShell from '../components/AuthShell'
import { apiErrorMessage } from '../api/errors'

export default function LoginPage() {
  const { login, user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams, setSearchParams] = useSearchParams()
  const mode = searchParams.get('as') === 'admin' ? 'admin' : 'campus'

  const [username, setUsername] = useState(mode === 'admin' ? 'superadmin@erp.local' : '')
  const [password, setPassword] = useState(mode === 'admin' ? 'password' : '')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const notice = location.state?.message

  useEffect(() => {
    if (user) navigate('/', { replace: true })
  }, [user, navigate])

  useEffect(() => {
    if (mode === 'admin') {
      setUsername('superadmin@erp.local')
      setPassword('password')
    } else {
      setUsername('')
      setPassword('')
    }
    setError('')
  }, [mode])

  const setMode = (next) => {
    setSearchParams(next === 'admin' ? { as: 'admin' } : {})
  }

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      await login(username, password)
      navigate('/')
    } catch (err) {
      setError(apiErrorMessage(err, 'Login failed'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthShell>
      <form className="login-card" onSubmit={onSubmit}>
        <div className="auth-tabs" role="tablist">
          <button type="button" className={mode === 'campus' ? 'active' : ''} onClick={() => setMode('campus')}>
            Campus login
          </button>
          <button type="button" className={mode === 'admin' ? 'active' : ''} onClick={() => setMode('admin')}>
            Super admin
          </button>
        </div>

        <h2>{mode === 'admin' ? 'Platform sign in' : 'Campus sign in'}</h2>
        <p className="hint">
          {mode === 'admin'
            ? 'Fixed super admin account. This login cannot be created from signup.'
            : 'Tenant admins and students sign in here after creating an account.'}
        </p>

        {notice && <p className="success">{notice}</p>}

        <label>
          Username
          <input
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            autoComplete="username"
            required
          />
        </label>
        <label>
          Password
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
        </label>
        {error && <p className="error">{error}</p>}
        <button type="submit" disabled={loading}>
          {loading ? (
            <span className="btn-loading">
              <span className="spinner" aria-hidden="true" />
              Signing in…
            </span>
          ) : (
            'Sign in'
          )}
        </button>

        {mode === 'campus' ? (
          <p className="hint auth-switch">
            New here? <Link to="/signup">Create a tenant or student account</Link>
          </p>
        ) : (
          <p className="hint">Demo: superadmin@erp.local / password</p>
        )}
      </form>
    </AuthShell>
  )
}
