# Multi-Tenant ERP Application

Java 21 microservices ERP for multiple colleges (tenants) with JWT authentication, tenant-isolated PostgreSQL data, React UI, RabbitMQ events, live audit activity, analytics charts, and optional Google Gemini AI.

**Brand:** Divine Campus Infotech

## Table of contents

1. [Project Overview](#1-project-overview)
2. [Architecture](#2-architecture)
3. [Technology Stack](#3-technology-stack)
4. [Modules Overview](#4-modules-overview)
5. [Setup Instructions](#5-setup-instructions)
6. [Database Configuration](#6-database-configuration)
7. [Running Backend Services Locally](#7-running-backend-services-locally)
8. [Running React Frontend](#8-running-react-frontend)
9. [API Documentation](#9-api-documentation)
10. [JWT Implementation](#10-jwt-implementation)
11. [Multi-Tenancy Implementation](#11-multi-tenancy-implementation)
12. [Roles, Signup & Verification](#12-roles-signup--verification)
13. [Sample Login Credentials](#13-sample-login-credentials)
14. [RabbitMQ](#14-rabbitmq)
15. [Audit Log & Live Activity Feed](#15-audit-log--live-activity-feed)
16. [Analytics Charts](#16-analytics-charts)
17. [Gemini AI Features](#17-gemini-ai-features)
18. [WebSocket Real-Time Updates](#18-websocket-real-time-updates)
19. [Testing](#19-testing)
20. [Repository Layout](#20-repository-layout)
21. [Overall Request Flow](#21-overall-request-flow)

---

## 1. Project Overview

A multi-tenant campus ERP where College A, B, and C share one deployment but never see each other’s data.

Tenant identity comes from the **JWT**, not from the frontend request body.

Main capabilities:

- Microservices behind an API Gateway
- Shared PostgreSQL + `tenant_id` isolation
- Signup + login with pending verification workflows
- Students & courses CRUD
- Event-driven audit log + live Activity feed
- Dashboard analytics charts
- Optional Google Gemini assistant, insights, and audit summary

---

## 2. Architecture

Full architecture write-up (assessment §24): see [ARCHITECTURE.md](ARCHITECTURE.md).

```text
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

Detailed request flow:

```text
React (port 3000)
        │
        ▼
API Gateway (8080)
        │
        ├── JWT validation
        ├── Request routing
        └── Unauthorized error responses
        │
        ├── /api/auth/**, /api/tenants/**, /api/users/**, /api/audit/**, /api/ai/**
        │                         ↓
        │                   Auth Service (8081)
        │
        ├── /api/students/** → Student Service (8082)
        │                         │
        │                         └── WebSocket /ws/**
        │
        └── /api/courses/** → Course Service (8083)
                                  │
                                  ├── PostgreSQL
                                  │
                                  └── RabbitMQ
```

### Tenant isolation by layer

| Layer         | How isolation is maintained                                                                                |
| ------------- | ---------------------------------------------------------------------------------------------------------- |
| React         | Displays only API data for the logged-in tenant. Never trusted for tenant filtering.                       |
| API Gateway   | Validates JWT, blocks missing/invalid tokens, forwards Authorization.                                      |
| Microservices | JWT filter → `TenantContext`. Queries filter by JWT `tenantId`.                                            |
| PostgreSQL    | Shared database with `tenant_id` on business tables.                                                       |
| Tenants       | COLLEGE001 / COLLEGE002 / COLLEGE003 data never mixed in service queries.                                  |

---

## 3. Technology Stack

- Java 21, Spring Boot 3.4, Spring Security, Spring Data JPA
- Spring Cloud Gateway
- PostgreSQL 16, Flyway
- RabbitMQ (topic exchange `erp.events`)
- JWT (JJWT) access + refresh tokens
- React 18, Vite, React Router, Axios
- STOMP / SockJS WebSockets
- Recharts (dashboard analytics)
- Google Gemini API (optional AI features)
- Docker Compose

---

## 4. Modules Overview

| Module | Port | Responsibility |
| --- | --- | --- |
| **frontend** | 3000 | Login/signup, dashboard charts, students, courses, users, tenants, activity, AI assistant, account |
| **api-gateway** | 8080 | JWT gate, routing to services, WebSocket proxy |
| **auth-service** | 8081 | Login/signup, tenants, users, verification, passwords, JWT, **audit persistence**, **Gemini AI**, tenant stats |
| **student-service** | 8082 | Student CRUD, student stats, WebSocket hub (students/courses/activity), consumes course/tenant/audit events |
| **course-service** | 8083 | Course CRUD, course stats, publishes course events |
| **common** | — | JWT, `TenantContext`, RabbitMQ config, shared events (`AuditEvent`, `StudentEvent`, …) |

---

## 5. Setup Instructions

### Prerequisites

- JDK 21
- Maven Wrapper (`./mvnw`)
- Docker and Docker Compose
- Node.js 20+ for local frontend
- (Optional) Google AI Studio key for Gemini features

### Quick start using Docker

```bash
cd Multi-Tenant-ERP-Application

# Optional — enable Gemini AI (assistant, dashboard insights, audit summary)
cp .env.example .env
# Edit .env and set GEMINI_API_KEY=your_key
# Change GEMINI_MODEL if the default model is busy (e.g. gemini-1.5-flash)

docker compose up --build
```

`docker-compose.yml` passes `GEMINI_API_KEY`, `GEMINI_MODEL`, and `GEMINI_BASE_URL` into **auth-service** only. Without a key, the stack still runs; AI endpoints return `configured: false` / **503**.

To change model after start: update `.env` → `docker compose up -d --force-recreate auth-service`.

Services:

- Frontend: http://localhost:3000
- API Gateway: http://localhost:8080
- RabbitMQ Management UI: http://localhost:15672 (guest / guest)

---

## 6. Database Configuration

| Property  | Value                                |
| --------- | ------------------------------------ |
| Host      | localhost, or `postgres` in Docker   |
| Port      | 5432 inside containers               |
| Host Port | **15432**                            |
| Database  | erp_db                               |
| Username  | erp                                  |
| Password  | erp                                  |

Flyway history tables:

- `flyway_auth_history` (includes `V5__audit_logs.sql`)
- `flyway_student_history`
- `flyway_course_history`

Reference SQL:

```text
database/schema.sql
database/seed.sql
```

---

## 7. Running Backend Services Locally

Start infrastructure:

```bash
docker compose up -d postgres rabbitmq
```

Build:

```bash
./mvnw clean package -DskipTests
```

Environment variables (every terminal that starts a service):

```bash
export DB_HOST=localhost
export DB_PORT=15432
export DB_NAME=erp_db
export DB_USER=erp
export DB_PASSWORD=erp
export RABBITMQ_HOST=localhost

# Optional — enables Gemini (assistant, insights, audit summary)
export GEMINI_API_KEY=your_google_ai_studio_key
export GEMINI_MODEL=gemini-2.0-flash
```

Start jars (separate terminals):

```bash
java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
java -jar student-service/target/student-service-1.0.0-SNAPSHOT.jar
java -jar course-service/target/course-service-1.0.0-SNAPSHOT.jar
java -jar api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar
```

### IntelliJ

For **auth-service** Run Configuration → Environment variables, include at least:

```text
DB_HOST=localhost;DB_PORT=15432;DB_NAME=erp_db;DB_USER=erp;DB_PASSWORD=erp;RABBITMQ_HOST=localhost;GEMINI_API_KEY=your_key;GEMINI_MODEL=gemini-2.0-flash
```

---

## 8. Running React Frontend

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/api` and `/ws` to http://localhost:8080.

UI routes:

| Path | Page |
| --- | --- |
| `/login`, `/signup` | Auth |
| `/` | Dashboard (charts + Gemini insights) |
| `/students`, `/courses` | CRUD |
| `/activity` | Audit feed + Gemini summary |
| `/assistant` | Gemini chat |
| `/users`, `/tenants` | Admin / super-admin |
| `/account` | Change password |

---

## 9. API Documentation

All protected APIs require:

```http
Authorization: Bearer <accessToken>
```

### Authentication & account

```text
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/signup/tenant
POST /api/auth/signup/user
GET  /api/auth/signup/tenants
POST /api/auth/change-password
GET  /api/auth/me
```

### Tenants (SUPER_ADMIN)

```text
GET    /api/tenants
GET    /api/tenants/stats
POST   /api/tenants
PUT    /api/tenants/{code}
POST   /api/tenants/{code}/verify
POST   /api/tenants/{code}/reject
PATCH  /api/tenants/{code}/status
DELETE /api/tenants/{code}
```

### Users (SUPER_ADMIN / TENANT_ADMIN)

```text
GET    /api/users
POST   /api/users
PUT    /api/users/{id}
POST   /api/users/{id}/verify
POST   /api/users/{id}/reject
PATCH  /api/users/{id}/password
DELETE /api/users/{id}
```

### Students & courses

```text
GET    /api/students
GET    /api/students/stats
GET    /api/students/{id}
POST   /api/students
PUT    /api/students/{id}
DELETE /api/students/{id}

GET    /api/courses
GET    /api/courses/stats
GET    /api/courses/{id}
POST   /api/courses
PUT    /api/courses/{id}
DELETE /api/courses/{id}
```

`SUPER_ADMIN` must pass `tenantId` (query or body) when listing/managing students or courses.

### Audit

```text
GET /api/audit?limit=80
GET /api/audit?tenantId=COLLEGE001&limit=40   (SUPER_ADMIN filter)
```

### Gemini AI

```text
GET  /api/ai/status
POST /api/ai/ask                 body: { "question": "..." }
POST /api/ai/insights
POST /api/ai/audit-summary
POST /api/ai/audit-summary?tenantId=COLLEGE001
```

Without `GEMINI_API_KEY`, status returns `configured: false` and ask/insights/audit-summary return **503**.

---

## 10. JWT Implementation

Access token claims:

```json
{
  "sub": "admin@collegeA.com",
  "userId": 2,
  "tenantId": "COLLEGE001",
  "role": "TENANT_ADMIN",
  "iat": "...",
  "exp": "..."
}
```

- Access token TTL: 1 hour
- Refresh token TTL: 7 days (stored in `refresh_tokens`)
- Secret: `JWT_SECRET` or `app.jwt.secret`

---

## 11. Multi-Tenancy Implementation

Shared-database multi-tenancy. Business tables include `tenant_id`.

```text
Login → Auth → JWT (tenantId) → Frontend
Request → Gateway JWT check → Service JWT filter → TenantContext → Repository (tenant filter) → PostgreSQL
```

**Never trust `tenantId` from the frontend body** (except SUPER_ADMIN choosing a working tenant for students/courses).

---

## 12. Roles, Signup & Verification

| Role | Permissions |
| --- | --- |
| SUPER_ADMIN | Platform: tenants, all users, passwords, students/courses under chosen tenant, all audit, AI |
| TENANT_ADMIN | Own college: users (students), students/courses, verify pending students, audit, AI |
| USER | View students/courses; own-college audit/AI read; no write |

Verification chain:

1. College self-signup → tenant **PENDING** → SUPER_ADMIN must **verify** before admin login.
2. Student self-signup → user **inactive** → TENANT_ADMIN (same college) or SUPER_ADMIN must **verify** before student login.
3. Admin-created users via `POST /api/users` are active immediately.
4. Super-admin account is fixed; no public SUPER_ADMIN signup. Code `PLATFORM` is reserved.

---

## 13. Sample Login Credentials

Password for all seeded users: `password`

| Username | Role | Tenant |
| --- | --- | --- |
| superadmin@erp.local | SUPER_ADMIN | PLATFORM |
| admin@collegeA.com | TENANT_ADMIN | COLLEGE001 |
| user@collegeA.com | USER | COLLEGE001 |
| admin@collegeB.com | TENANT_ADMIN | COLLEGE002 |
| user@collegeB.com | USER | COLLEGE002 |
| admin@collegeC.com | TENANT_ADMIN | COLLEGE003 |

Seeded tenants: COLLEGE001 (ABC), COLLEGE002 (XYZ), COLLEGE003 (PQR).

---

## 14. RabbitMQ

Exchange: `erp.events` (topic)

| Routing key | Purpose |
| --- | --- |
| `course.event` | Course created/updated/deleted |
| `student.event` | Student created/updated/deleted |
| `tenant.event` | Tenant lifecycle |
| `audit.event` | Cross-service audit trail |

Queues (examples):

- `student.course.events`, `student.tenant.events`, `student.audit.events`
- `auth.audit.events`
- `course.tenant.events`

Flow:

```text
Auth / Student / Course  →  publish audit.event  →  Auth persists audit_logs
                                              →  Student fans out WebSocket activity
```

---

## 15. Audit Log & Live Activity Feed

### What it is

Every important governance/data action publishes an `AuditEvent`. Auth Service stores rows in `audit_logs`. Student Service pushes live updates to Activity UI.

### Tracked actions (examples)

- Tenant signup / create / verify / reject / update / delete / status
- Student signup / verify / reject
- User create / update / delete
- Password change / reset
- Student & course create / update / delete

### Storage

- Table: `audit_logs` (Flyway `V5__audit_logs.sql` on auth-service)
- Fields: action, category, tenant_id, actor_username, actor_role, summary, entity_id, occurred_at

### APIs & UI

- `GET /api/audit` — tenant-scoped for college users; SUPER_ADMIN can filter by `tenantId`
- UI: Activity page (sidebar)
- Live: WebSocket `/topic/tenant.{id}.activity` and `/topic/platform.activity` (super admin)

### Demo

1. Open Activity as `admin@collegeA.com`
2. In another tab, create a student or verify a user
3. Feed updates live (and appears in `GET /api/audit`)

---

## 16. Analytics Charts

Dashboard loads stats APIs and renders Recharts:

| Role | Charts |
| --- | --- |
| SUPER_ADMIN | Students by college, courses by college, tenants by status |
| TENANT_ADMIN / USER | Students by course, courses by status |

APIs:

- `GET /api/tenants/stats` (super admin)
- `GET /api/students/stats`
- `GET /api/courses/stats`

---

## 17. Gemini AI Features

Three features (all JWT-scoped; tenant chosen by backend context, not by the model):

| Feature | UI | API |
| --- | --- | --- |
| Assistant chat | **AI Assistant** | `POST /api/ai/ask` |
| Dashboard insights | Dashboard **AI brief** | `POST /api/ai/insights` |
| Audit summary | Activity **Gemini summary** | `POST /api/ai/audit-summary` |

Also: `GET /api/ai/status` → `{ configured, model, answer }`.

Config in `auth-service` (`application.yml`):

```yaml
app:
  ai:
    gemini-api-key: ${GEMINI_API_KEY:}
    gemini-model: ${GEMINI_MODEL:gemini-2.0-flash}
    gemini-base-url: ${GEMINI_BASE_URL:https://generativelanguage.googleapis.com/v1beta}
    student-service-url: ${STUDENT_SERVICE_URL:http://localhost:8082}
    course-service-url: ${COURSE_SERVICE_URL:http://localhost:8083}
    max-output-tokens: 1024
```

### 17.1 How to create a Gemini API key

1. Open [Google AI Studio](https://aistudio.google.com/).
2. Sign in with a Google account.
3. Go to API keys (or [https://aistudio.google.com/apikey](https://aistudio.google.com/apikey)).
4. Click Create API key.
5. Copy the key (keep it secret — do not commit it to git).

Free tier / quota notes:

- New keys may have rate limits.
- If a model is overloaded or unavailable, switch model (see below).

### 17.2 How to set the Gemini API key

**Option A — Docker Compose (full stack)**

```bash
cp .env.example .env
# edit .env:
#   GEMINI_API_KEY=paste_your_key_here
#   GEMINI_MODEL=gemini-2.0-flash
docker compose up -d --force-recreate auth-service
```

`docker-compose.yml` injects `GEMINI_*` only into **auth-service**. Also sets Docker-network URLs for student/course stats used by AI context.

**Option B — shell (local jars)**

```bash
export GEMINI_API_KEY=paste_your_key_here
export GEMINI_MODEL=gemini-2.0-flash
```

Then restart **auth-service**:

```bash
java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
```

**Option C — IntelliJ Run Configuration**

Auth Service → Edit Configurations → Environment variables:

```text
GEMINI_API_KEY=paste_your_key_here;GEMINI_MODEL=gemini-2.0-flash
```

**Option D — one-shot when starting the jar**

```bash
GEMINI_API_KEY=paste_your_key_here GEMINI_MODEL=gemini-2.0-flash \
  java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
```

Do **not** hard-code the key in `application.yml` and push it to a repository.

Verify:

```bash
curl -s http://localhost:8080/api/ai/status \
  -H "Authorization: Bearer <accessToken>"
```

Expect `"configured": true`.

### 17.3 How to change the Gemini model (busy / errors / upgrade)

If the UI shows Gemini failures, or logs say the model is overloaded / not found:

1. Pick another model id from AI Studio or Google docs (examples):
   - `gemini-2.0-flash` (default in this project)
   - `gemini-2.0-flash-lite`
   - `gemini-1.5-flash`
   - `gemini-1.5-pro`
   - `gemini-3.6-pro`
2. Set the env var and restart auth-service:

```bash
# Docker
# edit .env → GEMINI_MODEL=gemini-1.5-flash
docker compose up -d --force-recreate auth-service

# Local shell
export GEMINI_MODEL=gemini-1.5-flash
# keep GEMINI_API_KEY as before
```

Or in IntelliJ env:

```text
GEMINI_MODEL=gemini-1.5-flash
```

Optional base URL override (rarely needed):

```bash
export GEMINI_BASE_URL=https://generativelanguage.googleapis.com/v1beta
```

### 17.4 How to add / try a new Gemini model

1. Confirm the model id works in AI Studio (prompt test).
2. Export `GEMINI_MODEL=<new-model-id>`.
3. Restart auth-service.
4. Call `GET /api/ai/status` — response includes `"model": "<new-model-id>"`.
5. Test **AI Assistant**, Dashboard insights, and Activity summary.

No Java code change is required for a normal model swap; configuration is env-driven.

If you need a permanent project default, change:

```yaml
# auth-service/src/main/resources/application.yml
app.ai.gemini-model: ${GEMINI_MODEL:gemini-2.0-flash}
```

### 17.5 Troubleshooting Gemini

| Symptom | What to do |
| --- | --- |
| `configured: false` | Set `GEMINI_API_KEY` and restart auth-service |
| 503 “Gemini is not configured” | Same as above |
| 502 / “Gemini request failed” | Check key validity, billing/quota, or change `GEMINI_MODEL` |
| Model not found | Use a current model id; update `GEMINI_MODEL` |
| Insights empty on dashboard | Key missing → UI shows setup hint; set key and refresh |
| Answers invent data | Should not — context is server-built from JWT-scoped stats/audit; report if it does |

---

## 18. WebSocket Real-Time Updates

Endpoint: `/ws` (SockJS), via gateway.

```text
SockJS(/ws?access_token=<JWT>)
```

Topics:

```text
/topic/tenant.{tenantId}.students
/topic/tenant.{tenantId}.courses
/topic/tenant.{tenantId}.activity
/topic/platform.activity    (SUPER_ADMIN only)
```

React hook: `useTenantRealtime` — no polling.

---

## 19. Testing

```bash
./mvnw test
cd frontend && npm run build
```

Coverage includes JWT, login, tenant isolation, student/course RBAC, audit stats helpers, and AI service unit tests (mocked Gemini).

---

## 20. Repository Layout

```text
multi-tenant-erp/
├── api-gateway/
├── auth-service/          # auth, tenants, users, audit, Gemini
├── student-service/       # students, WebSocket, audit fan-out
├── course-service/
├── common/
├── frontend/
├── database/
├── docker/
├── docker-compose.yml
├── ARCHITECTURE.md
└── README.md
```

---

## 21. Overall Request Flow

```text
React :3000  →  JWT  →  API Gateway :8080
                           ├─ Auth :8081   (/api/auth, tenants, users, audit, ai)
                           ├─ Student :8082 (/api/students, /ws)
                           └─ Course :8083  (/api/courses)
                                    ↓
                              PostgreSQL (tenant_id)
                                    ↕
                              RabbitMQ erp.events
```

### Key security principle

```text
Never trust tenantId from the frontend.
```

Tenant comes from the authenticated JWT → `TenantContext` → repository filters.
