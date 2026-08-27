import { useEffect, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import PageMotion from '../components/PageMotion'

const emptyForm = { name: '', username: '', password: '', role: 'USER', tenantId: '' }

export default function UsersPage() {
  const { user } = useAuth()
  const isSuper = user?.role === 'SUPER_ADMIN'
  const [users, setUsers] = useState([])
  const [tenants, setTenants] = useState([])
  const [form, setForm] = useState({ ...emptyForm, tenantId: isSuper ? '' : user?.tenantId || '' })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [resetId, setResetId] = useState(null)
  const [newPassword, setNewPassword] = useState('')
  const [editId, setEditId] = useState(null)
  const [editForm, setEditForm] = useState({ name: '', role: 'USER', active: true, tenantId: '' })

  const load = async () => {
    const { data } = await api.get('/api/users')
    setUsers(data)
  }

  useEffect(() => {
    load().catch((err) => setError(apiErrorMessage(err, 'Failed to load users')))
    if (isSuper) {
      api.get('/api/tenants')
        .then(({ data }) => setTenants(data.filter((t) => t.tenantCode !== 'PLATFORM')))
        .catch(() => {})
    }
  }, [isSuper])

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setNotice('')
    try {
      await api.post('/api/users', {
        ...form,
        tenantId: isSuper ? form.tenantId : undefined,
        role: isSuper ? form.role : 'USER'
      })
      setForm({ ...emptyForm, tenantId: isSuper ? '' : user?.tenantId || '', role: 'USER' })
      setNotice('User created.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Create failed'))
    }
  }

  const onReset = async (id) => {
    setError('')
    setNotice('')
    try {
      await api.patch(`/api/users/${id}/password`, { newPassword })
      setResetId(null)
      setNewPassword('')
      setNotice('Password updated.')
    } catch (err) {
      setError(apiErrorMessage(err, 'Password reset failed'))
    }
  }

  const startEdit = (row) => {
    setEditId(row.id)
    setEditForm({
      name: row.name,
      role: row.role,
      active: row.active,
      tenantId: row.tenantId
    })
  }

  const saveEdit = async (id) => {
    setError('')
    try {
      await api.put(`/api/users/${id}`, {
        name: editForm.name,
        role: isSuper ? editForm.role : 'USER',
        active: editForm.active,
        tenantId: isSuper ? editForm.tenantId : undefined
      })
      setEditId(null)
      setNotice('User updated.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Update failed'))
    }
  }

  const remove = async (row) => {
    if (!window.confirm(`Delete user ${row.username}?`)) return
    setError('')
    try {
      await api.delete(`/api/users/${row.id}`)
      setNotice('User deleted.')
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Delete failed'))
    }
  }

  const verifyStudent = async (row) => {
    setError('')
    setNotice('')
    try {
      await api.post(`/api/users/${row.id}/verify`)
      setNotice(`${row.username} verified — they can sign in now.`)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Verify failed'))
    }
  }

  const rejectStudent = async (row) => {
    if (!window.confirm(`Reject / deactivate ${row.username}?`)) return
    setError('')
    try {
      await api.post(`/api/users/${row.id}/reject`)
      setNotice(`${row.username} deactivated.`)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Reject failed'))
    }
  }

  const canManage = (row) => {
    if (row.role === 'SUPER_ADMIN') return false
    if (isSuper) return true
    return row.role === 'USER'
  }

  const pendingStudents = users.filter((u) => u.role === 'USER' && !u.active)

  return (
    <PageMotion as="section" className="panel">
      <div className="panel-head">
        <div>
          <p className="eyebrow">{isSuper ? 'Platform administration' : 'Tenant administration'}</p>
          <h2>Users</h2>
        </div>
      </div>

      {pendingStudents.length > 0 && (
        <div className="verify-banner">
          <strong>{pendingStudents.length} student signup{pendingStudents.length > 1 ? 's' : ''} waiting for verification</strong>
          <p className="hint">Verify a student before they can log in to this college.</p>
        </div>
      )}

      <form className="form-grid" onSubmit={onSubmit}>
        <input placeholder="Full name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
        <input type="email" placeholder="Username (email)" value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value })} required />
        <input type="password" minLength={6} placeholder="Password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required />
        {isSuper && (
          <select value={form.tenantId} onChange={(e) => setForm({ ...form, tenantId: e.target.value })} required>
            <option value="">Select tenant</option>
            {tenants.map((t) => (
              <option key={t.tenantCode} value={t.tenantCode}>
                {t.tenantName} ({t.tenantCode}) {t.status !== 'ACTIVE' ? `[${t.status}]` : ''}
              </option>
            ))}
          </select>
        )}
        {isSuper && (
          <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
            <option value="USER">USER (student login)</option>
            <option value="TENANT_ADMIN">TENANT_ADMIN</option>
          </select>
        )}
        <button type="submit">{isSuper ? 'Create user under tenant' : 'Create verified student login'}</button>
      </form>
      <p className="hint">
        Public student signup creates a pending account. Creating a user here activates them immediately.
      </p>

      {notice && <p className="success">{notice}</p>}
      {error && <p className="error">{error}</p>}

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Name</th>
              <th>Username</th>
              <th>Role</th>
              <th>Tenant</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {users.length === 0 ? (
              <tr>
                <td colSpan={6} className="empty-state">No users yet.</td>
              </tr>
            ) : (
              users.map((row) => (
                <tr key={row.id} className={!row.active && row.role === 'USER' ? 'row-pending' : ''}>
                  <td>
                    {editId === row.id ? (
                      <input value={editForm.name} onChange={(e) => setEditForm({ ...editForm, name: e.target.value })} />
                    ) : (
                      row.name
                    )}
                  </td>
                  <td>{row.username}</td>
                  <td>
                    {editId === row.id && isSuper ? (
                      <select value={editForm.role} onChange={(e) => setEditForm({ ...editForm, role: e.target.value })}>
                        <option value="USER">USER</option>
                        <option value="TENANT_ADMIN">TENANT_ADMIN</option>
                      </select>
                    ) : (
                      row.role
                    )}
                  </td>
                  <td>
                    {editId === row.id && isSuper ? (
                      <select value={editForm.tenantId} onChange={(e) => setEditForm({ ...editForm, tenantId: e.target.value })}>
                        {tenants.map((t) => (
                          <option key={t.tenantCode} value={t.tenantCode}>{t.tenantCode}</option>
                        ))}
                      </select>
                    ) : (
                      row.tenantId
                    )}
                  </td>
                  <td>
                    {editId === row.id ? (
                      <select
                        value={editForm.active ? 'true' : 'false'}
                        onChange={(e) => setEditForm({ ...editForm, active: e.target.value === 'true' })}
                      >
                        <option value="true">Active</option>
                        <option value="false">Pending</option>
                      </select>
                    ) : (
                      <span className={`status-pill ${row.active ? 'status-active' : 'status-pending'}`}>
                        {row.active ? 'ACTIVE' : 'PENDING'}
                      </span>
                    )}
                  </td>
                  <td>
                    {canManage(row) ? (
                      editId === row.id ? (
                        <div className="actions">
                          <button type="button" className="linkish" onClick={() => saveEdit(row.id)}>Save</button>
                          <button type="button" className="linkish" onClick={() => setEditId(null)}>Cancel</button>
                        </div>
                      ) : resetId === row.id ? (
                        <div className="inline-reset">
                          <input
                            type="password"
                            minLength={6}
                            placeholder="New password"
                            value={newPassword}
                            onChange={(e) => setNewPassword(e.target.value)}
                          />
                          <button type="button" onClick={() => onReset(row.id)} disabled={newPassword.length < 6}>Save</button>
                          <button type="button" className="linkish" onClick={() => { setResetId(null); setNewPassword('') }}>Cancel</button>
                        </div>
                      ) : (
                        <div className="actions">
                          {row.role === 'USER' && !row.active && (
                            <button type="button" className="linkish" onClick={() => verifyStudent(row)}>Verify</button>
                          )}
                          {row.role === 'USER' && row.active && (
                            <button type="button" className="linkish danger" onClick={() => rejectStudent(row)}>Deactivate</button>
                          )}
                          <button type="button" className="linkish" onClick={() => startEdit(row)}>Edit</button>
                          <button type="button" className="linkish" onClick={() => { setResetId(row.id); setNewPassword('') }}>Password</button>
                          <button type="button" className="linkish danger" onClick={() => remove(row)}>Delete</button>
                        </div>
                      )
                    ) : (
                      <span className="hint">Fixed</span>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </PageMotion>
  )
}
