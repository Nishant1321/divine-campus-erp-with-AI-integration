import { useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import PageMotion from '../components/PageMotion'

export default function AccountPage() {
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [loading, setLoading] = useState(false)

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setNotice('')
    if (newPassword !== confirm) {
      setError('New passwords do not match')
      return
    }
    setLoading(true)
    try {
      await api.post('/api/auth/change-password', { currentPassword, newPassword })
      setCurrentPassword('')
      setNewPassword('')
      setConfirm('')
      setNotice('Password updated.')
    } catch (err) {
      setError(apiErrorMessage(err, 'Update failed'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <PageMotion as="section" className="panel">
      <div className="panel-head">
        <div>
          <p className="eyebrow">Security</p>
          <h2>Change password</h2>
        </div>
      </div>
      <p className="lede">Use your current password to set a new one. Super admin can also reset tenant and student passwords from Users.</p>
      <form className="form-grid account-form" onSubmit={onSubmit}>
        <label>
          Current password
          <input
            type="password"
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            required
          />
        </label>
        <label>
          New password
          <input
            type="password"
            minLength={6}
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            required
          />
        </label>
        <label>
          Confirm new password
          <input
            type="password"
            minLength={6}
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
            required
          />
        </label>
        <button type="submit" disabled={loading}>{loading ? 'Saving…' : 'Update password'}</button>
      </form>
      {notice && <p className="success">{notice}</p>}
      {error && <p className="error">{error}</p>}
    </PageMotion>
  )
}
