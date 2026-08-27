import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts'
import api from '../api/client'
import { apiErrorMessage } from '../api/errors'
import { useAuth } from '../context/AuthContext'
import PageMotion from '../components/PageMotion'

const CHART_COLORS = ['#e07835', '#1f6f8b', '#2f5233', '#c45f1f', '#5b7c99', '#8b5e3c', '#3d5a5b']
const STATUS_COLORS = {
  ACTIVE: '#2f5233',
  PENDING: '#e07835',
  REJECTED: '#b33a2c',
  INACTIVE: '#5b7c99'
}

function AiInsightsCard() {
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [configured, setConfigured] = useState(null)

  const loadInsights = async () => {
    setBusy(true)
    setError('')
    try {
      const { data } = await api.post('/api/ai/insights')
      setText(data.answer || '')
    } catch (err) {
      setError(apiErrorMessage(err, 'Insights unavailable'))
    } finally {
      setBusy(false)
    }
  }

  useEffect(() => {
    let cancelled = false
    api.get('/api/ai/status')
      .then(({ data }) => {
        if (cancelled) return
        setConfigured(!!data.configured)
        if (data.configured) {
          loadInsights()
        }
      })
      .catch(() => {
        if (!cancelled) setConfigured(false)
      })
    return () => { cancelled = true }
  }, [])

  return (
    <div className="ai-insights">
      <div className="panel-head">
        <div>
          <p className="eyebrow">Gemini insights</p>
          <h2>AI dashboard brief</h2>
        </div>
        <button
          type="button"
          className="ghost-btn"
          disabled={busy || configured === false}
          onClick={loadInsights}
        >
          {busy ? 'Generating…' : 'Refresh insights'}
        </button>
      </div>
      {configured === false && (
        <p className="muted">
          Set <code>GEMINI_API_KEY</code> and restart auth-service to enable AI insights.
        </p>
      )}
      {error && <p className="form-error">{error}</p>}
      {configured !== false && !error && (
        <p className="ai-insights-body">{busy && !text ? 'Generating insight from live ERP stats…' : text}</p>
      )}
    </div>
  )
}

function ChartCard({ title, subtitle, children, empty, loading }) {
  return (
    <article className="chart-card">
      <header>
        <h3>{title}</h3>
        {subtitle && <p>{subtitle}</p>}
      </header>
      <div className="chart-body">
        {loading ? (
          <p className="muted chart-empty">Loading chart…</p>
        ) : empty ? (
          <p className="muted chart-empty">No data yet</p>
        ) : (
          children
        )}
      </div>
    </article>
  )
}

export default function DashboardPage() {
  const { user, canWrite } = useAuth()
  const isSuper = user?.role === 'SUPER_ADMIN'
  const isTenantAdmin = user?.role === 'TENANT_ADMIN'
  const showAnalytics = isSuper || isTenantAdmin || user?.role === 'USER'

  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [studentStats, setStudentStats] = useState(null)
  const [tenantStats, setTenantStats] = useState(null)
  const [courseStats, setCourseStats] = useState(null)
  const [tenants, setTenants] = useState([])
  const [courses, setCourses] = useState([])

  useEffect(() => {
    let cancelled = false
    async function load() {
      setLoading(true)
      setError('')
      try {
        const studentReq = api.get('/api/students/stats')
        const courseReq = api.get('/api/courses/stats')
        const extra = []
        if (isSuper) {
          extra.push(api.get('/api/tenants/stats'), api.get('/api/tenants'))
        } else {
          extra.push(api.get('/api/courses'))
        }
        const results = await Promise.all([studentReq, courseReq, ...extra])
        if (cancelled) return
        setStudentStats(results[0].data)
        setCourseStats(results[1].data)
        if (isSuper) {
          setTenantStats(results[2].data)
          setTenants(results[3].data || [])
        } else {
          setCourses(results[2].data || [])
        }
      } catch (err) {
        if (!cancelled) setError(apiErrorMessage(err, 'Failed to load analytics'))
      } finally {
        if (!cancelled) setLoading(false)
      }
    }
    if (showAnalytics) load()
    else setLoading(false)
    return () => { cancelled = true }
  }, [isSuper, showAnalytics])

  const tenantNameByCode = useMemo(() => {
    const map = {}
    tenants.forEach((t) => {
      map[t.tenantCode] = t.tenantName || t.tenantCode
    })
    return map
  }, [tenants])

  const courseNameById = useMemo(() => {
    const map = {}
    courses.forEach((c) => {
      map[String(c.id)] = c.courseName || c.courseCode || `Course #${c.id}`
    })
    return map
  }, [courses])

  const studentsByTenant = useMemo(() => {
    if (!studentStats?.byTenant) return []
    return studentStats.byTenant.map((row) => ({
      name: tenantNameByCode[row.key] || row.label || row.key,
      students: row.count
    }))
  }, [studentStats, tenantNameByCode])

  const coursesByTenant = useMemo(() => {
    if (!courseStats?.byTenant) return []
    return courseStats.byTenant.map((row) => ({
      name: tenantNameByCode[row.key] || row.label || row.key,
      courses: row.count
    }))
  }, [courseStats, tenantNameByCode])

  const tenantsByStatus = useMemo(() => {
    if (!tenantStats?.byStatus) return []
    return tenantStats.byStatus.map((row) => ({
      name: row.status,
      value: row.count
    }))
  }, [tenantStats])

  const studentsByCourse = useMemo(() => {
    if (!studentStats?.byCourse) return []
    return studentStats.byCourse.map((row) => ({
      name: row.key === 'UNASSIGNED' ? 'Unassigned' : (courseNameById[row.key] || row.label || row.key),
      students: row.count
    }))
  }, [studentStats, courseNameById])

  const coursesByStatus = useMemo(() => {
    if (!courseStats?.byStatus) return []
    return courseStats.byStatus.map((row) => ({
      name: row.label || row.key,
      value: row.count
    }))
  }, [courseStats])

  return (
    <PageMotion as="section" className="panel dashboard-panel">
      <p className="eyebrow">Overview</p>
      <h2>Welcome back, {user?.name}</h2>
      <p className="lede">
        {isSuper ? (
          <>
            Platform analytics across colleges. Verify pending signups under <strong>Tenants</strong>,
            manage logins under <strong>Users</strong>, and use a <strong>Working tenant</strong> on
            Students/Courses when adding data.
          </>
        ) : isTenantAdmin ? (
          <>
            Analytics for <strong>{user?.tenantName || user?.tenantId}</strong>. Verify pending student
            signups under <strong>Users</strong> before those students can sign in.
          </>
        ) : (
          <>
            You are working inside tenant <strong>{user?.tenantName || user?.tenantId}</strong> with role{' '}
            <strong>{user?.role}</strong>. Charts below reflect your college only.
          </>
        )}
      </p>

      <div className="action-row">
        <Link className="primary-link" to="/students">Manage students</Link>
        <Link className="primary-link" to="/courses">Manage courses</Link>
        <Link className="primary-link" to="/activity">Activity feed</Link>
        <Link className="primary-link" to="/assistant">AI Assistant</Link>
        {['SUPER_ADMIN', 'TENANT_ADMIN'].includes(user?.role) && (
          <Link className="primary-link" to="/users">Manage users</Link>
        )}
        {isSuper && <Link className="primary-link" to="/tenants">Verify tenants</Link>}
        <Link className="primary-link" to="/account">Change password</Link>
      </div>

      <div className="stat-grid stagger">
        {isSuper ? (
          <>
            <article>
              <h3>Colleges</h3>
              <p>{loading ? '…' : (tenantStats?.totalTenants ?? 0)}</p>
            </article>
            <article>
              <h3>Pending colleges</h3>
              <p>{loading ? '…' : (tenantStats?.pendingTenants ?? 0)}</p>
            </article>
            <article>
              <h3>Students (all)</h3>
              <p>{loading ? '…' : (studentStats?.totalStudents ?? 0)}</p>
            </article>
            <article>
              <h3>Courses (all)</h3>
              <p>{loading ? '…' : (courseStats?.totalCourses ?? 0)}</p>
            </article>
          </>
        ) : (
          <>
            <article>
              <h3>Students</h3>
              <p>{loading ? '…' : (studentStats?.totalStudents ?? 0)}</p>
            </article>
            <article>
              <h3>Courses</h3>
              <p>{loading ? '…' : (courseStats?.totalCourses ?? 0)}</p>
            </article>
            <article>
              <h3>Role</h3>
              <p>{user?.role}</p>
            </article>
            <article>
              <h3>Access</h3>
              <p>{canWrite ? 'Create / update / delete' : 'View only'}</p>
            </article>
          </>
        )}
      </div>

      {error && <p className="form-error">{error}</p>}

      {showAnalytics && (
        <AiInsightsCard />
      )}

      {showAnalytics && (
        <div className="analytics-section">
          <p className="eyebrow">Analytics</p>
          <h2>{isSuper ? 'Platform charts' : 'College charts'}</h2>
          <div className="chart-grid">
            {isSuper ? (
              <>
                <ChartCard
                  title="Students by college"
                  subtitle="Enrollment volume per tenant"
                  loading={loading}
                  empty={studentsByTenant.length === 0}
                >
                  <ResponsiveContainer width="100%" height={260}>
                    <BarChart data={studentsByTenant} margin={{ top: 8, right: 8, left: 0, bottom: 8 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="rgba(31, 42, 55, 0.12)" />
                      <XAxis dataKey="name" tick={{ fontSize: 11 }} interval={0} angle={-15} textAnchor="end" height={60} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                      <Tooltip />
                      <Bar dataKey="students" fill="#e07835" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </ChartCard>

                <ChartCard
                  title="Courses by college"
                  subtitle="Course catalog size per tenant"
                  loading={loading}
                  empty={coursesByTenant.length === 0}
                >
                  <ResponsiveContainer width="100%" height={260}>
                    <BarChart data={coursesByTenant} margin={{ top: 8, right: 8, left: 0, bottom: 8 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="rgba(31, 42, 55, 0.12)" />
                      <XAxis dataKey="name" tick={{ fontSize: 11 }} interval={0} angle={-15} textAnchor="end" height={60} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                      <Tooltip />
                      <Bar dataKey="courses" fill="#1f6f8b" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </ChartCard>

                <ChartCard
                  title="Tenants by status"
                  subtitle="Active, pending, and rejected colleges"
                  loading={loading}
                  empty={tenantsByStatus.length === 0}
                >
                  <ResponsiveContainer width="100%" height={260}>
                    <PieChart>
                      <Pie
                        data={tenantsByStatus}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="50%"
                        innerRadius={55}
                        outerRadius={90}
                        paddingAngle={3}
                      >
                        {tenantsByStatus.map((entry) => (
                          <Cell
                            key={entry.name}
                            fill={STATUS_COLORS[entry.name] || CHART_COLORS[0]}
                          />
                        ))}
                      </Pie>
                      <Tooltip />
                      <Legend />
                    </PieChart>
                  </ResponsiveContainer>
                </ChartCard>
              </>
            ) : (
              <>
                <ChartCard
                  title="Students by course"
                  subtitle={`Distribution inside ${user?.tenantName || user?.tenantId}`}
                  loading={loading}
                  empty={studentsByCourse.length === 0}
                >
                  <ResponsiveContainer width="100%" height={260}>
                    <BarChart data={studentsByCourse} margin={{ top: 8, right: 8, left: 0, bottom: 8 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="rgba(31, 42, 55, 0.12)" />
                      <XAxis dataKey="name" tick={{ fontSize: 11 }} interval={0} angle={-12} textAnchor="end" height={60} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                      <Tooltip />
                      <Bar dataKey="students" radius={[6, 6, 0, 0]}>
                        {studentsByCourse.map((_, index) => (
                          <Cell key={index} fill={CHART_COLORS[index % CHART_COLORS.length]} />
                        ))}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                </ChartCard>

                <ChartCard
                  title="Courses by status"
                  subtitle="Active vs other course states"
                  loading={loading}
                  empty={coursesByStatus.length === 0}
                >
                  <ResponsiveContainer width="100%" height={260}>
                    <PieChart>
                      <Pie
                        data={coursesByStatus}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="50%"
                        innerRadius={55}
                        outerRadius={90}
                        paddingAngle={3}
                      >
                        {coursesByStatus.map((entry, index) => (
                          <Cell
                            key={entry.name}
                            fill={STATUS_COLORS[entry.name] || CHART_COLORS[index % CHART_COLORS.length]}
                          />
                        ))}
                      </Pie>
                      <Tooltip />
                      <Legend />
                    </PieChart>
                  </ResponsiveContainer>
                </ChartCard>
              </>
            )}
          </div>
        </div>
      )}
    </PageMotion>
  )
}
