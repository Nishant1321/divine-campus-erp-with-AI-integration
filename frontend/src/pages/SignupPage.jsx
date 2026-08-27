import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import AuthShell from '../components/AuthShell'

const emptyTenant = {
  tenantCode: '',
  tenantName: '',
  email: '',
  adminName: '',
  adminUsername: '',
  password: ''
}

const emptyUser = {
  tenantCode: '',
  name: '',
  username: '',
  password: ''
}

export default function SignupPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [kind, setKind] = useState('tenant')
  const [tenantForm, setTenantForm] = useState(emptyTenant)
  const [userForm, setUserForm] = useState(emptyUser)
  const [colleges, setColleges] = useState([])
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (user) navigate('/', { replace: true })
  }, [user, navigate])

  useEffect(() => {
    api.get('/api/auth/signup/tenants')
      .then(({ data }) => setColleges(data))
      .catch(() => setColleges([]))
  }, [])

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      if (kind === 'tenant') {
        const { data } = await api.post('/api/auth/signup/tenant', tenantForm)
        navigate('/login', { replace: true, state: { message: data.message } })
      } else {
        const { data } = await api.post('/api/auth/signup/user', userForm)
        navigate('/login', { replace: true, state: { message: data.message } })
      }
    } catch (err) {
      setError(apiErrorMessage(err, 'Signup failed'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <AuthShell>
      <form className="login-card" onSubmit={onSubmit}>
        <div className="auth-tabs" role="tablist">
          <button type="button" className={kind === 'tenant' ? 'active' : ''} onClick={() => setKind('tenant')}>
            Tenant signup
          </button>
          <button type="button" className={kind === 'user' ? 'active' : ''} onClick={() => setKind('user')}>
            Student signup
          </button>
        </div>

        <h2>{kind === 'tenant' ? 'Register your college' : 'Create a student login'}</h2>
        <p className="hint">
          {kind === 'tenant'
            ? 'Creates a PENDING college registration. You can sign in only after the super admin verifies it.'
            : 'Join an existing verified college. Your college admin must verify you before you can sign in.'}
        </p>

        {kind === 'tenant' ? (
          <>
            <label>
              Tenant code
              <input
                value={tenantForm.tenantCode}
                onChange={(e) => setTenantForm({ ...tenantForm, tenantCode: e.target.value })}
                placeholder="COLLEGE004"
                required
              />
            </label>
            <label>
              College name
              <input
                value={tenantForm.tenantName}
                onChange={(e) => setTenantForm({ ...tenantForm, tenantName: e.target.value })}
                required
              />
            </label>
            <label>
              College email
              <input
                type="email"
                value={tenantForm.email}
                onChange={(e) => setTenantForm({ ...tenantForm, email: e.target.value })}
                required
              />
            </label>
            <label>
              Admin name
              <input
                value={tenantForm.adminName}
                onChange={(e) => setTenantForm({ ...tenantForm, adminName: e.target.value })}
                required
              />
            </label>
            <label>
              Admin username
              <input
                type="email"
                value={tenantForm.adminUsername}
                onChange={(e) => setTenantForm({ ...tenantForm, adminUsername: e.target.value })}
                required
              />
            </label>
            <label>
              Password
              <input
                type="password"
                minLength={6}
                value={tenantForm.password}
                onChange={(e) => setTenantForm({ ...tenantForm, password: e.target.value })}
                required
              />
            </label>
          </>
        ) : (
          <>
            <label>
              College
              <select
                value={userForm.tenantCode}
                onChange={(e) => setUserForm({ ...userForm, tenantCode: e.target.value })}
                required
              >
                <option value="">Select your college</option>
                {colleges.map((c) => (
                  <option key={c.tenantCode} value={c.tenantCode}>
                    {c.tenantName} ({c.tenantCode})
                  </option>
                ))}
              </select>
            </label>
            {colleges.length === 0 && (
              <p className="hint">No active colleges available yet. Register a tenant first, or ask a super admin to create one.</p>
            )}
            <label>
              Full name
              <input
                value={userForm.name}
                onChange={(e) => setUserForm({ ...userForm, name: e.target.value })}
                required
              />
            </label>
            <label>
              Username (email)
              <input
                type="email"
                value={userForm.username}
                onChange={(e) => setUserForm({ ...userForm, username: e.target.value })}
                required
              />
            </label>
            <label>
              Password
              <input
                type="password"
                minLength={6}
                value={userForm.password}
                onChange={(e) => setUserForm({ ...userForm, password: e.target.value })}
                required
              />
            </label>
          </>
        )}

        {error && <p className="error">{error}</p>}
        <button type="submit" disabled={loading}>
          {loading ? (
            <span className="btn-loading">
              <span className="spinner" aria-hidden="true" />
              Creating account…
            </span>
          ) : (
            'Create account'
          )}
        </button>
        <p className="hint auth-switch">
          Already registered? <Link to="/login">Sign in</Link>
        </p>
      </form>
    </AuthShell>
  )
}
