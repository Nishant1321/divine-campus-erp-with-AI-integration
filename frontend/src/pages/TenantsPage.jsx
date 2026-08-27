import { useEffect, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import PageMotion from '../components/PageMotion'

const emptyForm = { tenantCode: '', tenantName: '', email: '', adminName: '', adminUsername: '', adminPassword: '' }

export default function TenantsPage() {
  const [tenants, setTenants] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [editCode, setEditCode] = useState(null)
  const [editForm, setEditForm] = useState({ tenantName: '', email: '' })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const load = async () => {
    const { data } = await api.get('/api/tenants')
    setTenants(data)
  }

  useEffect(() => {
    load().catch((err) => setError(apiErrorMessage(err, 'Failed to load tenants')))
  }, [])

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setNotice('')
    try {
      const payload = {
        tenantCode: form.tenantCode,
        tenantName: form.tenantName,
        email: form.email
      }
      if (form.adminName && form.adminUsername && form.adminPassword) {
        payload.adminName = form.adminName
        payload.adminUsername = form.adminUsername
        payload.adminPassword = form.adminPassword
      }
      await api.post('/api/tenants', payload)
      setForm(emptyForm)
      setNotice('Tenant created and active.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Create failed'))
    }
  }

  const verify = async (tenant) => {
    setError('')
    setNotice('')
    try {
      await api.post(`/api/tenants/${tenant.tenantCode}/verify`)
      setNotice(`${tenant.tenantCode} verified — they can sign in now.`)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Verify failed'))
    }
  }

  const reject = async (tenant) => {
    if (!window.confirm(`Reject ${tenant.tenantCode}? Their admins will not be able to sign in.`)) return
    setError('')
    try {
      await api.post(`/api/tenants/${tenant.tenantCode}/reject`)
      setNotice(`${tenant.tenantCode} rejected.`)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Reject failed'))
    }
  }

  const startEdit = (tenant) => {
    setEditCode(tenant.tenantCode)
    setEditForm({ tenantName: tenant.tenantName, email: tenant.email })
  }

  const saveEdit = async () => {
    setError('')
    try {
      await api.put(`/api/tenants/${editCode}`, editForm)
      setEditCode(null)
      setNotice('Tenant updated.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Update failed'))
    }
  }

  const remove = async (tenant) => {
    if (tenant.tenantCode === 'PLATFORM') return
    if (!window.confirm(`Delete tenant ${tenant.tenantCode} and all of its login users?`)) return
    setError('')
    try {
      await api.delete(`/api/tenants/${tenant.tenantCode}`)
      setNotice('Tenant deleted.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Delete failed'))
    }
  }

  const pending = tenants.filter((t) => t.status === 'PENDING')

  return (
    <PageMotion as="section" className="panel">
      <div className="panel-head">
        <div>
          <p className="eyebrow">Platform administration</p>
          <h2>Tenants</h2>
        </div>
      </div>

      {pending.length > 0 && (
        <div className="verify-banner">
          <strong>{pending.length} signup{pending.length > 1 ? 's' : ''} waiting for verification</strong>
          <p className="hint">Approve a college before its tenant admin can log in.</p>
        </div>
      )}

      <form className="form-grid" onSubmit={onSubmit}>
        <input placeholder="Tenant code" value={form.tenantCode} onChange={(e) => setForm({ ...form, tenantCode: e.target.value })} required />
        <input placeholder="Tenant name" value={form.tenantName} onChange={(e) => setForm({ ...form, tenantName: e.target.value })} required />
        <input placeholder="College email" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
        <input placeholder="Admin name" value={form.adminName} onChange={(e) => setForm({ ...form, adminName: e.target.value })} />
        <input placeholder="Admin username (email)" type="email" value={form.adminUsername} onChange={(e) => setForm({ ...form, adminUsername: e.target.value })} />
        <input placeholder="Admin password" type="password" minLength={6} value={form.adminPassword} onChange={(e) => setForm({ ...form, adminPassword: e.target.value })} />
        <button type="submit">Create active tenant</button>
      </form>
      <p className="hint">Direct create is ACTIVE immediately. Public signup creates PENDING tenants that need Verify.</p>

      {notice && <p className="success">{notice}</p>}
      {error && <p className="error">{error}</p>}

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Code</th>
              <th>Name</th>
              <th>Email</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {tenants.map((t) => (
              <tr key={t.id} className={t.status === 'PENDING' ? 'row-pending' : ''}>
                <td>{t.tenantCode}</td>
                <td>
                  {editCode === t.tenantCode ? (
                    <input value={editForm.tenantName} onChange={(e) => setEditForm({ ...editForm, tenantName: e.target.value })} />
                  ) : (
                    t.tenantName
                  )}
                </td>
                <td>
                  {editCode === t.tenantCode ? (
                    <input type="email" value={editForm.email} onChange={(e) => setEditForm({ ...editForm, email: e.target.value })} />
                  ) : (
                    t.email
                  )}
                </td>
                <td><span className={`status-pill status-${t.status?.toLowerCase()}`}>{t.status}</span></td>
                <td className="actions">
                  {t.tenantCode === 'PLATFORM' ? (
                    <span className="hint">Protected</span>
                  ) : editCode === t.tenantCode ? (
                    <>
                      <button type="button" className="linkish" onClick={saveEdit}>Save</button>
                      <button type="button" className="linkish" onClick={() => setEditCode(null)}>Cancel</button>
                    </>
                  ) : (
                    <>
                      {t.status === 'PENDING' && (
                        <>
                          <button type="button" className="linkish" onClick={() => verify(t)}>Verify</button>
                          <button type="button" className="linkish danger" onClick={() => reject(t)}>Reject</button>
                        </>
                      )}
                      {t.status === 'REJECTED' && (
                        <button type="button" className="linkish" onClick={() => verify(t)}>Re-verify</button>
                      )}
                      {t.status === 'ACTIVE' && (
                        <button type="button" className="linkish danger" onClick={() => reject(t)}>Deactivate</button>
                      )}
                      {t.status === 'INACTIVE' && (
                        <button type="button" className="linkish" onClick={() => verify(t)}>Activate</button>
                      )}
                      <button type="button" className="linkish" onClick={() => startEdit(t)}>Edit</button>
                      <button type="button" className="linkish danger" onClick={() => remove(t)}>Delete</button>
                    </>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </PageMotion>
  )
}
