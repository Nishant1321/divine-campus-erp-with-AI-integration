import { useCallback, useEffect, useState } from 'react'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import { useTenantRealtime } from '../hooks/useTenantRealtime'
import PageMotion from '../components/PageMotion'

const emptyForm = { studentCode: '', name: '', email: '', mobile: '', courseId: '' }

export default function StudentsPage() {
  const { user, canWrite } = useAuth()
  const isSuper = user?.role === 'SUPER_ADMIN'
  const [tenants, setTenants] = useState([])
  const [selectedTenant, setSelectedTenant] = useState(isSuper ? '' : user?.tenantId || '')
  const [students, setStudents] = useState([])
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
      setStudents([])
      setCourses([])
      return
    }
    const params = isSuper ? { tenantId: selectedTenant } : {}
    const [s, c] = await Promise.all([
      api.get('/api/students', { params }),
      api.get('/api/courses', { params })
    ])
    setStudents(s.data)
    setCourses(c.data)
  }, [isSuper, selectedTenant])

  useEffect(() => {
    load().catch((err) => setError(apiErrorMessage(err, 'Failed to load students')))
  }, [load])

  useTenantRealtime({
    onStudentEvent: () => {
      setLive(true)
      load().catch(() => {})
    },
    onCourseEvent: () => {
      setLive(true)
      load().catch(() => {})
    }
  })

  const courseName = (id) => courses.find((c) => c.id === id)?.courseName || id || '—'

  const onSubmit = async (e) => {
    e.preventDefault()
    setError('')
    if (isSuper && !selectedTenant) {
      setError('Select a tenant first')
      return
    }
    const payload = {
      ...form,
      courseId: form.courseId ? Number(form.courseId) : null,
      ...(isSuper ? { tenantId: selectedTenant } : {})
    }
    try {
      if (editingId) {
        await api.put(`/api/students/${editingId}`, payload)
      } else {
        await api.post('/api/students', payload)
      }
      setForm(emptyForm)
      setEditingId(null)
      await load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Save failed'))
    }
  }

  const onEdit = (student) => {
    setEditingId(student.id)
    setForm({
      studentCode: student.studentCode,
      name: student.name,
      email: student.email,
      mobile: student.mobile || '',
      courseId: student.courseId || ''
    })
  }

  const onDelete = async (id) => {
    if (!window.confirm('Delete this student?')) return
    setError('')
    const params = isSuper ? { tenantId: selectedTenant } : {}
    try {
      await api.delete(`/api/students/${id}`, { params })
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
            Student management {live ? '· live' : ''}
          </p>
          <h2>Students</h2>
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
          <input placeholder="Student code" value={form.studentCode} onChange={(e) => setForm({ ...form, studentCode: e.target.value })} required />
          <input placeholder="Name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
          <input placeholder="Email" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
          <input placeholder="Mobile" value={form.mobile} onChange={(e) => setForm({ ...form, mobile: e.target.value })} />
          <select value={form.courseId} onChange={(e) => setForm({ ...form, courseId: e.target.value })}>
            <option value="">Select course</option>
            {courses.map((c) => (
              <option key={c.id} value={c.id}>{c.courseCode} — {c.courseName}</option>
            ))}
          </select>
          <button type="submit" disabled={isSuper && !selectedTenant}>
            {editingId ? 'Update student' : 'Add student'}
          </button>
        </form>
      )}

      {error && <p className="error">{error}</p>}

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Student Code</th>
              <th>Name</th>
              <th>Email</th>
              <th>Course</th>
              {canWrite && <th>Actions</th>}
            </tr>
          </thead>
          <tbody>
            {students.length === 0 ? (
              <tr>
                <td colSpan={canWrite ? 5 : 4} className="empty-state">
                  {isSuper && !selectedTenant ? 'Select a tenant to manage students.' : 'No students in this tenant yet.'}
                </td>
              </tr>
            ) : (
              students.map((s) => (
                <tr key={s.id}>
                  <td>{s.studentCode}</td>
                  <td>{s.name}</td>
                  <td>{s.email}</td>
                  <td>{courseName(s.courseId)}</td>
                  {canWrite && (
                    <td className="actions">
                      <button type="button" className="linkish" onClick={() => onEdit(s)}>Edit</button>
                      <button type="button" className="linkish danger" onClick={() => onDelete(s.id)}>Delete</button>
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
