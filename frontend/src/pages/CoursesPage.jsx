import { useCallback, useEffect, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import { useTenantRealtime } from '../hooks/useTenantRealtime'
import PageMotion from '../components/PageMotion'

const emptyForm = { courseCode: '', courseName: '', duration: 12, status: 'ACTIVE' }

export default function CoursesPage() {
  const { user, canWrite } = useAuth()
  const isSuper = user?.role === 'SUPER_ADMIN'
  const [tenants, setTenants] = useState([])
  const [selectedTenant, setSelectedTenant] = useState(isSuper ? '' : user?.tenantId || '')
  const [courses, setCourses] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [editingId, setEditingId] = useState(null)
  const [error, setError] = useState('')
  const [live, setLive] = useState(false)

  useEffect(() => {
    if (!isSuper) return
    api.get('/api/tenants')
      .then(({ data }) => {
        const active = data.filter((t) => t.tenantCode !== 'PLATFORM' && t.status === 'ACTIVE')
        setTenants(active)
        if (!selectedTenant && active[0]) setSelectedTenant(active[0].tenantCode)
      })
      .catch(() => {})
  }, [isSuper])

  const load = useCallback(async () => {
    if (isSuper && !selectedTenant) {
      setCourses([])
      return
    }
    const params = isSuper ? { tenantId: selectedTenant } : {}
    const { data } = await api.get('/api/courses', { params })
    setCourses(data)
  }, [isSuper, selectedTenant])

  useEffect(() => {
    load().catch((err) => setError(apiErrorMessage(err, 'Failed to load courses')))
  }, [load])

  useTenantRealtime({
    onCourseEvent: () => {
      setLive(true)
      load().catch(() => {})
    }
  })

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (isSuper && !selectedTenant) {
      setError('Select a tenant first')
      return
    }
    const payload = {
      ...form,
      duration: Number(form.duration),
      ...(isSuper ? { tenantId: selectedTenant } : {})
    }
    try {
      if (editingId) {
        await api.put(`/api/courses/${editingId}`, payload)
      } else {
        await api.post('/api/courses', payload)
      }
      setForm(emptyForm)
      setEditingId(null)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Save failed'))
    }
  }

  const onEdit = (course) => {
    setEditingId(course.id)
    setForm({
      courseCode: course.courseCode,
      courseName: course.courseName,
      duration: course.duration,
      status: course.status
    })
  }

  const onDelete = async (id) => {
    if (!window.confirm('Delete this course?')) return
    setError('')
    const params = isSuper ? { tenantId: selectedTenant } : {}
    try {
      await api.delete(`/api/courses/${id}`, { params })
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Delete failed'))
    }
  }

  return (
    <PageMotion as="section" className="panel">
      <div className="panel-head">
        <div>
          <p className={`eyebrow ${live ? 'live-badge' : ''}`}>
            Course management {live ? '· live' : ''}
          </p>
          <h2>Courses</h2>
        </div>
        {isSuper && (
          <label className="tenant-picker">
            Working tenant
            <select value={selectedTenant} onChange={(e) => { setSelectedTenant(e.target.value); setEditingId(null); setForm(emptyForm) }}>
              <option value="">Select tenant</option>
              {tenants.map((t) => (
                <option key={t.tenantCode} value={t.tenantCode}>{t.tenantName} ({t.tenantCode})</option>
              ))}
            </select>
          </label>
        )}
      </div>

      {canWrite && (
        <form className="form-grid" onSubmit={onSubmit}>
          <input placeholder="Course code" value={form.courseCode} onChange={(e) => setForm({ ...form, courseCode: e.target.value })} required />
          <input placeholder="Course name" value={form.courseName} onChange={(e) => setForm({ ...form, courseName: e.target.value })} required />
          <input type="number" min="1" placeholder="Duration (months)" value={form.duration} onChange={(e) => setForm({ ...form, duration: e.target.value })} required />
          <select value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value })}>
            <option value="ACTIVE">ACTIVE</option>
            <option value="INACTIVE">INACTIVE</option>
          </select>
          <button type="submit" disabled={isSuper && !selectedTenant}>
            {editingId ? 'Update course' : 'Add course'}
          </button>
        </form>
      )}

      {error && <p className="error">{error}</p>}

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Course Code</th>
              <th>Course Name</th>
              <th>Duration</th>
              <th>Status</th>
              {canWrite && <th>Action</th>}
            </tr>
          </thead>
          <tbody>
            {courses.length === 0 ? (
              <tr>
                <td colSpan={canWrite ? 5 : 4} className="empty-state">
                  {isSuper && !selectedTenant ? 'Select a tenant to manage courses.' : 'No courses in this tenant yet.'}
                </td>
              </tr>
            ) : (
              courses.map((c) => (
                <tr key={c.id}>
                  <td>{c.courseCode}</td>
                  <td>{c.courseName}</td>
                  <td>{c.duration} months</td>
                  <td>{c.status}</td>
                  {canWrite && (
                    <td className="actions">
                      <button type="button" className="linkish" onClick={() => onEdit(c)}>Edit</button>
                      <button type="button" className="linkish danger" onClick={() => onDelete(c.id)}>Delete</button>
                    </td>
                  )}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </PageMotion>
  )
}
