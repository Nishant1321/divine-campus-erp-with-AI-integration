# Architecture Documentation

Project: Multi-Tenant ERP Application (Divine Campus Infotech)  
Requirement: Section 24 – Architecture Documentation

This document explains the system architecture, tenant isolation at each layer, and supporting features (audit trail, analytics, Gemini AI).

---

## 1. High-level architecture diagram

```
React
  ↓
API Gateway
  ↓
Auth Service / Student Service / Course Service
  ↓
PostgreSQL
  ↓
Tenant A / Tenant B / Tenant C
```

### Expanded runtime view

```
┌─────────────────────────────────────────────────────────────┐
│                         React UI                            │
│  Login, Signup, Dashboard (charts + AI insights),           │
│  Students, Courses, Users, Tenants, Activity, Assistant     │
│                         :3000                               │
└────────────────────────────┬────────────────────────────────┘
                             │  HTTP + Authorization: Bearer JWT
                             ▼
┌─────────────────────────────────────────────────────────────┐
│                       API Gateway                           │
│                         :8080                               │
│   • /api/auth/**, /api/tenants/**, /api/users/**            │
│   • /api/audit/**, /api/ai/**                               │
│   • /api/students/**, /api/courses/**                       │
│   • /ws/** (WebSocket / SockJS)                             │
│   • Validate JWT; forward Authorization                     │
└──────────────┬─────────────────┬─────────────────┬──────────┘
               │                 │                 │
               ▼                 ▼                 ▼
      ┌────────────────┐ ┌────────────────┐ ┌────────────────┐
      │  Auth Service  │ │Student Service │ │ Course Service │
      │     :8081      │ │     :8082      │ │     :8083      │
      │ login/signup   │ │ student CRUD   │ │ course CRUD    │
      │ tenants/users  │ │ stats          │ │ stats          │
      │ audit persist  │ │ WebSocket hub  │ │ RabbitMQ pub   │
      │ Gemini AI      │ │ audit WS fanout│ │ tenant filter  │
      │ JWT issue      │ │ tenant filter  │ │                │
      └───────┬────────┘ └───────┬────────┘ └───────┬────────┘
              │                  │                  │
              │         ┌────────┴────────┐         │
              │         │    RabbitMQ     │         │
              │         │  erp.events     │         │
              │         │ course/student/ │         │
              │         │ tenant/audit    │         │
              │         └────────┬────────┘         │
              │                  │                  │
              └──────────────────┼──────────────────┘
                                 ▼
┌─────────────────────────────────────────────────────────────┐
│                     PostgreSQL (erp_db)                     │
│              Shared database + tenant_id column             │
│   tenants, users, refresh_tokens, audit_logs,               │
│   students, courses                                         │
│   ┌─────────────┐  ┌─────────────┐  ┌─────────────┐         │
│   │  Tenant A   │  │  Tenant B   │  │  Tenant C   │         │
│   │ COLLEGE001  │  │ COLLEGE002  │  │ COLLEGE003  │         │
│   └─────────────┘  └─────────────┘  └─────────────┘         │
└─────────────────────────────────────────────────────────────┘
```

### Request flow (as required)

```
React
  → Authorization: Bearer JWT
  → API Gateway
  → Microservice
  → JWT Validation
  → Extract tenantId
  → Database Query (filtered by tenantId)
```

---

## 2. Component responsibilities

| Component | Responsibility |
|---|---|
| React | Login/signup, dashboard charts, students/courses/users/tenants, Activity feed, AI Assistant; stores JWT; never trusted for tenant filtering |
| API Gateway | Single entry; JWT validation; routes including `/api/audit/**` and `/api/ai/**`; WebSocket proxy |
| Auth Service | Login, campus signup, verification, passwords, JWT, tenants, users, **audit_logs API**, **Gemini AI**, tenant stats |
| Student Service | Tenant-scoped student CRUD + stats; WebSocket hub (students/courses/activity); consumes course/tenant/audit events |
| Course Service | Tenant-scoped course CRUD + stats; publishes course events |
| PostgreSQL | Shared schema; business rows tagged with `tenant_id`; `audit_logs` in auth schema migrations |
| RabbitMQ | Async domain + audit events (`erp.events`) |
| Google Gemini | Optional LLM for chat, dashboard insights, audit summary (called only from Auth Service) |

---

## 3. Tenant isolation at each layer

### 3.1 React (presentation layer)

- UI shows user name, role, and tenant.
- Lists come only from backend APIs.
- Frontend must not decide tenant scope by spoofing body `tenantId` (except SUPER_ADMIN working-tenant picker, which the backend still authorizes).
- WebSocket topics: `/topic/tenant.{tenantId}.students|courses|activity`. Super admin may use `/topic/platform.activity`.

Isolation rule: React is untrusted for tenancy.

### 3.2 API Gateway (edge layer)

- Entry on `:8080`.
- Missing/invalid JWT → 401.
- Public: `/api/auth/login`, `/api/auth/refresh`, `/api/auth/signup/**`.
- Tenant self-signup → **PENDING** until SUPER_ADMIN verifies.
- Student self-signup → inactive until TENANT_ADMIN (same college) or SUPER_ADMIN verifies.
- Routes:
  - Auth: `/api/auth/**`, `/api/tenants/**`, `/api/users/**`, `/api/audit/**`, `/api/ai/**`
  - Students: `/api/students/**`
  - Courses: `/api/courses/**`
  - WS: `/ws/**`

### 3.3 Microservices (application layer)

JWT → `TenantContext` (`userId`, `username`, `tenantId`, `role`).

Repositories use `findByTenantId` / `findByIdAndTenantId`.

| Role | Permissions |
|---|---|
| `SUPER_ADMIN` | All tenants/users; students/courses under chosen `tenantId`; full audit; AI |
| `TENANT_ADMIN` | Own tenant users/students/courses; verify students; own audit; AI |
| `USER` | View students/courses; own-tenant audit/AI; no writes |

### 3.4 PostgreSQL (data layer)

Shared DB + `tenant_id` column.

Key tables: `tenants`, `users`, `roles`, `refresh_tokens`, `students`, `courses`, **`audit_logs`**.

Example filter:

```sql
SELECT * FROM students WHERE tenant_id = 'COLLEGE001';
```

### 3.5 Logical tenants

| Code | Name | Example admin |
|---|---|---|
| COLLEGE001 | ABC College | admin@collegeA.com |
| COLLEGE002 | XYZ College | admin@collegeB.com |
| COLLEGE003 | PQR College | admin@collegeC.com |
| PLATFORM | Platform | superadmin@erp.local |

---

## 4. Audit log architecture

```
Action (auth/student/course)
   → afterCommit publish AuditEvent (routing key audit.event)
   → Auth Service queue auth.audit.events → persist audit_logs
   → Student Service queue student.audit.events → STOMP activity topics
   → React Activity page (REST load + live push)
```

- Categories: AUTH, TENANT, USER, STUDENT, COURSE
- Isolation: `GET /api/audit` uses JWT role/tenant; SUPER_ADMIN may pass `tenantId`
- AI audit summary reuses the same scoped audit list as context for Gemini

---

## 5. Analytics architecture

```
Dashboard
  → GET /api/students/stats
  → GET /api/courses/stats
  → GET /api/tenants/stats   (SUPER_ADMIN)
  → Recharts bar/pie charts
```

- SUPER_ADMIN: platform aggregates (by tenant / tenant status)
- College roles: own-tenant breakdowns (by course / course status)

---

## 6. Gemini AI architecture

```
React (Assistant / Insights / Audit summary)
  → Gateway /api/ai/**
  → Auth Service AiController
  → CampusContextBuilder (JWT-scoped stats + audit; may call student/course stats with forwarded JWT)
  → GeminiClient → Google Generative Language API
  → AiResponse { feature, answer, model, configured }
```

Security rules:

1. Tenancy is enforced **before** the prompt (server builds JSON context).
2. Gemini is instructed to use only that context (no invented tenants/numbers).
3. API key lives in env `GEMINI_API_KEY` (never in the browser).
4. Model id is env `GEMINI_MODEL` (default `gemini-2.0-flash`).

Configuration (`auth-service`):

| Property / env | Purpose |
|---|---|
| `GEMINI_API_KEY` / `app.ai.gemini-api-key` | API key |
| `GEMINI_MODEL` / `app.ai.gemini-model` | Model id |
| `GEMINI_BASE_URL` / `app.ai.gemini-base-url` | API base URL |
| `STUDENT_SERVICE_URL` | Context fetch for student stats |
| `COURSE_SERVICE_URL` | Context fetch for course stats |

**Docker Compose:** `auth-service` reads these from the host `.env` / shell (`GEMINI_*`). Inside the compose network it also sets `STUDENT_SERVICE_URL=http://student-service:8082` and `COURSE_SERVICE_URL=http://course-service:8083`. See `.env.example`.

If the key is missing: `GET /api/ai/status` → `configured: false`; mutating AI calls → **503**.

Changing model when busy/unavailable: set `GEMINI_MODEL` to another supported id and recreate auth-service (`docker compose up -d --force-recreate auth-service` or local restart). See README §17.

---

## 7. Security attacks the architecture prevents

| Attack | Why it fails |
|---|---|
| Body spoof `"tenantId":"COLLEGE002"` | Backend uses JWT tenant (except authorized SUPER_ADMIN picker) |
| Call APIs without token | Gateway 401 |
| Expired / tampered JWT | Validation fails |
| USER `POST /api/students` | 403 |
| WS subscribe to another tenant | Interceptor rejects |
| Ask Gemini about another college as TENANT_ADMIN | Context only contains own tenant data |

---

## 8. Supporting infrastructure

### RabbitMQ

- Exchange: `erp.events` (topic)
- Keys: `course.event`, `student.event`, `tenant.event`, `audit.event`

### WebSocket

```
React → SockJS /ws?access_token=JWT → Gateway → Student Service
         /topic/tenant.{id}.students|courses|activity
         /topic/platform.activity
```

---

## 9. Summary

| Layer | Isolation mechanism |
|---|---|
| React | No trusted tenant input; displays API-scoped data |
| API Gateway | JWT required; routes auth/students/courses/audit/ai/ws |
| Services | JWT → TenantContext → filtered queries + RBAC |
| PostgreSQL | Shared DB + `tenant_id` (+ `audit_logs`) |
| Audit / AI | Same JWT scope; AI never chooses tenant |

This design satisfies:

**React → API Gateway → Auth/Student/Course Services → PostgreSQL → Tenant A / Tenant B / Tenant C**, with isolation at every layer, plus event-driven audit and optional Gemini intelligence.
