# Airline Commercial Intelligence Platform

[![CI](https://github.com/ashharfatmi/airline-ci-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/ashharfatmi/airline-ci-platform/actions/workflows/ci.yml)

An end-to-end airline commercial intelligence platform for route analytics, live scarcity pricing, fare elasticity simulation, flight inventory management, competitor capacity benchmarking, Auth0 RBAC, and grounded AI analysis.

The platform is designed as a portfolio-ready demonstration of a production-style commercial intelligence workflow:

1. Authenticated users select a route and date range.
2. Spring Boot analytics read PostgreSQL booking, fare, schedule, and competitor capacity data.
3. A live ingestion/simulation process changes upcoming seat inventory and streams scarcity updates over SSE.
4. Revenue managers can run fare simulations, reset inventory, replace configured competitor capacity, and update benchmark baselines.
5. The **Ask AI Analyst Co-Pilot** retrieves deterministic PostgreSQL grounding, calls Google Gemini, and falls back to a rule-based diagnostic if Gemini is unavailable.

## Live Cloud Deployment

The live production deployment runs on **Vercel**, **Render**, and **Neon PostgreSQL**, secured with **Auth0**:

| Layer | Provider | Live Endpoint / Deployment |
|---|---|---|
| **Frontend SPA (Nuxt 3 + PrimeVue)** | Vercel | `https://airline-ci-platform.vercel.app` |
| **Backend API + SSE (Spring Boot 3.4)** | Render | `https://airline-ci-api.onrender.com/api/v1` |
| **Backend Health Check** | Render | `https://airline-ci-api.onrender.com/actuator/health` |
| **PostgreSQL 16 Database** | Neon | Serverless PostgreSQL (`ap-southeast-1`, SSL enabled, Flyway `V1`–`V6`) |
| **Authentication & RBAC** | Auth0 | SPA PKCE login + JWT RBAC (`ROLE_ANALYST` / `ROLE_REVENUE_MANAGER`) |

> **Free-Tier Cold Start Note:** The backend runs on Render's free tier and spins down after 15 minutes of inactivity. Please allow ~30–40 seconds on the first request after a pause for the container to wake up.

### Portfolio Demo Accounts

Use either pre-configured Auth0 account on the live login screen (`https://airline-ci-platform.vercel.app`) to explore Role-Based Access Control (RBAC):

| Role | Email | Password | Permissions |
| :--- | :--- | :--- | :--- |
| **Revenue Manager** (`ROLE_REVENUE_MANAGER`) | `manager.demo@airline-ci.app` | `DemoManager@2026` | Full read/write access (apply fare adjustments, reset/update seat inventory, configure competitor benchmarks, and run Gemini AI Analyst briefings) |
| **Commercial Analyst** (`ROLE_ANALYST`) | `analyst.demo@airline-ci.app` | `DemoAnalyst@2026` | Read-only commercial analytics, fare elasticity simulation previews, and Gemini AI Analyst briefings |

> **Free-Tier Cold Start Note:** The backend runs on Render's free tier and spins down after 15 minutes of inactivity. If the server is asleep on first login, the dashboard displays an automatic wake-up banner and retries for ~30–40 seconds until the container is ready.


### Deployment Architecture & Configuration

#### 1. Neon PostgreSQL
* Hosted on Neon Serverless Postgres 16 with SSL enabled (`sslmode=require`).
* Flyway automatically applies all schema, seasonal seed data, and index migrations (`V1` through `V6`) on backend startup:

```text

SPRING_DATASOURCE_URL=jdbc:postgresql://<neon-host>/<database>?sslmode=require
SPRING_DATASOURCE_USERNAME=<neon-user>
SPRING_DATASOURCE_PASSWORD=<neon-password>

```

#### 2. Render Backend
* Deployed as a Dockerized Java 21 / Spring Boot 3.4 Web Service built from `backend/Dockerfile` (`Root Directory: backend`) in the Singapore (`ap-southeast-1`) region.
* Dynamically binds to Render's `PORT` environment variable (`server.port: ${PORT:${SERVER_PORT:8080}}`), serves Gzip-compressed JSON and Server-Sent Events (SSE) streams, and enforces CORS for both local development and the live Vercel domain:

```text

AUTH0_FRONTEND_ORIGIN=http://localhost:3000,https://vercel.app
GEMINI_MODEL=gemini-3.5-flash-lite

```

### Vercel Frontend

* Deployed as a Nuxt 3 SPA (ssr: false, Root Directory: frontend) backed by Pinia route caching and deferred SSE stream initialization.
* Connects directly to the live Render REST/SSE API and authenticates users via Auth0 OAuth2/OIDC PKCE:

```text

NUXT_PUBLIC_API_BASE=https://onrender.com
NUXT_PUBLIC_AUTH0_DOMAIN=<tenant>.us.auth0.com
NUXT_PUBLIC_AUTH0_CLIENT_ID=<spa-client-id>
NUXT_PUBLIC_AUTH0_AUDIENCE=<auth0-api-audience>
NUXT_PUBLIC_AUTH0_ROLES_CLAIM=https://example.com
NUXT_PUBLIC_AUTH0_REDIRECT_URI=https://vercel.app

```

## Project Overview & Key Capabilities

### Commercial Dashboard & Live Scarcity Pricing

- Route-level load factor, passenger, seat, revenue, and yield analytics.
- Historical charting with Chart.js.
- Live 7-day rolling flight schedules with open-seat counts and inventory health.
- Scarcity tiers (`NORMAL`, `LOW`, `CRITICAL`) drive fare/yield uplift during live simulation ticks.
- Server-Sent Events stream seat and scarcity updates to the dashboard without polling.
- Revenue managers can restock upcoming flight inventory for repeatable simulations.

### Elasticity & Fuel Fare Simulator

- Revenue-manager-controlled fare/yield simulation runs.
- Configurable cabin, interval, observation count, base fare, currency, and seed.
- Deterministic seeded random variation for repeatable runs.
- Fare observations are explicitly labeled `SIMULATION`; no external market feed is used.
- Latest observation and historical fare/yield views support commercial decision-making.

### Corridor Competitor Benchmarks

- Configured competitor capacity records by airline, route, period, frequency, and seats.
- Competitor capacity list and share calculations.
- Revenue-manager write actions to replace competitor records and owned benchmark baselines.
- Benchmark records are explicitly labeled `CONFIGURED_BENCHMARK`.

### Auth0 OAuth2/OIDC RBAC

- Nuxt SPA login through Auth0.
- Spring Security OAuth2 Resource Server validates JWT issuer, audience, and signatures.
- Custom Auth0 role claim support plus standard `roles` claim support.
- `read:analytics` maps to `ROLE_ANALYST`.
- `manage:revenue` maps to `ROLE_REVENUE_MANAGER`.
- Endpoint method security enforces analyst reads and revenue-manager writes.

### Ask AI Analyst Co-Pilot

- Dedicated `/ai-analyst` Nuxt page protected by Auth0 middleware.
- Route/date selector and four quick-prompt chips.
- PostgreSQL deterministic grounding for the selected route and date range.
- Equal-length immediately preceding period used to calculate exact Java-side deltas.
- Grounded metrics include revenue, load factor, average fare, upcoming open seats, competitor capacity, own capacity share, corridor total seats, and per-carrier capacity.
- Google Gemini REST call using `gemini-3.5-flash-lite` by default.
- Transient Gemini `429` / `503` failures retry once after a short delay.
- Missing API key or any external API failure returns a deterministic rule-based diagnostic.
- The response shows `Gemini 3.5 Flash Lite` or `Deterministic Fallback`, plus expandable exact grounded metrics JSON/table.

## End-to-End System Architecture

```mermaid
flowchart LR
    User[Commercial Analyst / Revenue Manager]

    subgraph Frontend["Frontend - Nuxt 3 + Vue 3"]
        Nuxt[Nuxt 3 SPA / SSR]
        Vue[Vue 3 Pages & Components]
        Prime[PrimeVue UI]
        Chart[Chart.js]
        Pinia[Pinia Commercial/Auth Stores]
        Nuxt --> Vue
        Vue --> Prime
        Vue --> Chart
        Vue --> Pinia
    end

    subgraph Auth["Auth0"]
        Auth0[Auth0 OAuth2 / OIDC]
        Auth0JWT[JWT Access Token]
        Auth0 --> Auth0JWT
    end

    subgraph Backend["Backend - Spring Boot 3.4 + Java 21"]
        Security[Spring Security Resource Server]
        Controller[ApiController / REST + SSE]
        Analytics[Commercial Analytics]
        Simulation[Live Scarcity Simulation Ticks]
        Inventory[Schedule Inventory Updates]
        Benchmark[Competitor Benchmark Service]
        AI[AiAnalystService Deterministic RAG Grounding]
        Retry[Transient Retry 429 / 503]
        Fallback[Rule-Based Diagnostic Fallback]
        Flyway[Flyway]
        Security --> Controller
        Controller --> Analytics
        Controller --> Simulation
        Controller --> Inventory
        Controller --> Benchmark
        Controller --> AI
        AI --> Retry
        Retry --> Fallback
        Flyway --> DB
    end

    subgraph Database["PostgreSQL 16"]
        DB[(PostgreSQL)]
        V1[V1 Initial Schema]
        V2[V2 Flight Schedules]
        V3[V3 Indian / International Routes]
        V4[V4 Historical Metrics]
        V5[V5 Full-Year Migration - Apr-Dec 2026 Seasonal Metrics / 8 Corridors]
        DB --> V1
        DB --> V2
        DB --> V3
        DB --> V4
        DB --> V5
    end

    subgraph Gemini["Google Gemini API"]
        GeminiAPI[Google Gemini REST API]
        GeminiModel[gemini-3.5-flash-lite]
        GeminiAPI --> GeminiModel
    end

    User --> Auth0
    Auth0JWT -->|Bearer JWT| Security
    User --> Nuxt
    Nuxt -->|REST JSON| Controller
    Nuxt -->|SSE commercial-update| Controller
    Analytics --> DB
    Simulation --> DB
    Inventory --> DB
    Benchmark --> DB
    AI --> DB
    AI -->|generateContent REST| GeminiAPI
    Controller -->|SSE seat / scarcity updates| Nuxt
```

## Frontend Performance Benchmarks (Before vs. After)

To eliminate redundant SSR hydration passes, reduce main-thread JavaScript blocking, and prevent persistent SSE connections from stalling initial network quiet, the frontend was optimized with **SPA mode (`ssr: false`)**, **Pinia route caching**, and **deferred SSE stream initialization**:

| Metric (Desktop Lighthouse) | Before (SSR + Eager SSE) | After (SPA + Cached Routes + Deferred SSE) | Improvement |
| :--- | :--- | :--- | :--- |
| **Lighthouse Performance Score** | `75 / 100` *(timed out on SSE)* | **`98 / 100`** | **+23 pts (Near-perfect)** |
| **Total Blocking Time (TBT)** | `560 ms` | **`0 ms`** | **-100% (Zero blocking)** |
| **First Contentful Paint (FCP)** | `0.7 s` | **`0.7 s`** | **Instant paint** |
| **Largest Contentful Paint (LCP)** | `0.7 s` | **`0.7 s`** | **Instant paint** |
| **Speed Index** | `1.6 s` | **`1.5 s`** | **-6.3%** |
| **Cumulative Layout Shift (CLS)** | `0.003` | **`0.001`** | **-66.7%** |

### Lighthouse Audit Evidence

**Before Optimization (`docs/Unoptimized.png` — Score: 75, TBT: 560 ms):**
![Lighthouse Before Optimization](docs/Unoptimized.png)

**After Optimization (`docs/Optimized(SPA_Mode+Route_Caching+Deferred_SSE).png` — Score: 98, TBT: 0 ms):**
![Lighthouse After Optimization](docs/Optimized(SPA_Mode+Route_Caching+Deferred_SSE).png)


## Backend Performance Benchmarks (Before vs. After)

To eliminate N+1 ORM lazy-loading queries, compress JSON/SSE payloads over the wire, prevent blocking external Gemini API calls from tying up platform threads, and accelerate repeated analytical queries, four targeted optimizations were implemented across Spring Boot 3.4 and PostgreSQL 16:

1. **Java 21 Virtual Threads (`spring.threads.virtual.enabled: true`)**: Offloads blocking JDBC and Google Gemini REST I/O onto lightweight virtual threads.
2. **HTTP Gzip Compression (`server.compression`)**: Compresses `application/json` and `text/event-stream` responses larger than 1 KB.
3. **JPA `@EntityGraph` Join Fetching & Composite PostgreSQL Indexes (`V6__add_performance_indexes.sql`)**: Eliminates N+1 queries on `CompetitorCapacity` / `FlightSchedule` and adds composite B-tree indexes on `(route_id, period_start)`, `(route_id, observed_at DESC)`, and `(route_id, departure_utc)`.
4. **Caffeine In-Memory Caching (`@Cacheable`)**: Caches active route lookups (`routes`) and non-fallback Gemini AI briefings (`aiInsights`, 5-minute TTL) so repeated prompt queries return from memory without consuming Gemini API quota.

| Optimization Area | Before | After | Impact |
| :--- | :--- | :--- | :--- |
| **Repeated AI Analyst Prompt (`POST /api/v1/ai/analyze`)** | `~900–1,400 ms` *(every click hit Gemini REST API)* | **`< 10 ms`** *(Caffeine cache hit; `unless = "#result.fallbackUsed()"`) * | **~99% latency reduction & zero duplicate quota usage** |
| **Competitor & Schedule Queries** | `1 + N` SQL queries *(lazy-loaded per competitor/route)* | **Single `LEFT JOIN` query** *(`@EntityGraph`)* + composite B-tree indexes (`V6`) | **Eliminated N+1 database round-trips** |
| **JSON API Payload Size (`/load-factor`, `/fare-yield`)** | Uncompressed JSON | **Gzip-compressed (`Content-Encoding: gzip`)** | **~70–80% smaller wire payloads** |
| **Concurrency Model** | Fixed platform thread pool blocked during Gemini I/O | **Java 21 Virtual Threads** | **High-concurrency non-blocking I/O** |



### Data & Runtime Flow

- Nuxt obtains an Auth0 access token and sends `Authorization: Bearer <JWT>` to Spring.
- Spring Security Resource Server validates the token and converts roles/permissions into Spring authorities.
- `ApiController` exposes REST endpoints and SSE subscription endpoints.
- Analytics services query PostgreSQL through Spring Data repositories.
- Live ingestion/simulation ticks decrement upcoming seat inventory, update scarcity tiers, create fare observations, and publish commercial updates.
- `AiAnalystService` retrieves route metrics, previous-period metrics, fare observations, upcoming open seats, and competitor capacity.
- Java calculates exact previous-period percentage changes deterministically.
- Gemini receives a strict system instruction and grounded metrics JSON; the response is parsed from the Gemini candidates/text payload.
- If Gemini is missing/unavailable or returns a transient failure after retry, the service returns the deterministic rule-based fallback with `fallbackUsed=true`.

## Screenshots Showcase

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/dashboard-overview_1.png" alt="Commercial Dashboard and Live Scarcity Pricing" width="100%">
      <br><strong>Commercial Dashboard & Live Scarcity Pricing</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/fare-simulator_1.png" alt="Elasticity and Fuel Fare Simulator" width="100%">
      <br><strong>Elasticity & Fuel Fare Simulator</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/competitor-benchmarks_1.png" alt="Corridor Competitor Benchmarks" width="100%">
      <br><strong>Corridor Competitor Benchmarks</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/ai-analyst.png" alt="Grounded Gemini AI Commercial Analyst" width="100%">
      <br><strong>Grounded Gemini AI Commercial Analyst</strong>
    </td>
  </tr>
</table>

## Role-Based Access Control

The SPA hides revenue-manager controls from analysts, while Spring method security remains the authoritative authorization boundary.

| Capability / Endpoint | `ROLE_ANALYST` | `ROLE_REVENUE_MANAGER` |
|---|---|---|
| Sign in, Auth0 callback, authenticated navigation | ✅ | ✅ |
| View commercial dashboard / route analytics | ✅ | ✅ |
| View load factor and yield metrics | ✅ | ✅ |
| View fare/yield observations and latest fare | ✅ | ✅ |
| View flight schedules and open-seat inventory | ✅ | ✅ |
| Subscribe to `/api/v1/commercial/stream` SSE | ✅ | ✅ |
| View competitor capacity benchmarks | ✅ | ✅ |
| Ask AI Analyst / `POST /api/v1/ai/analyze` | ✅ | ✅ |
| View ingestion status | ✅ | ✅ |
| Start fare/yield simulation | ❌ | ✅ |
| Read simulation run status | ❌ | ✅ |
| Reset upcoming flight seat inventory | ❌ | ✅ |
| Replace competitor capacity record | ❌ | ✅ |
| Replace owned benchmark baseline | ❌ | ✅ |
| Change ingestion enabled status | ❌ | ✅ |
| UI: start simulation card | Hidden | Visible |
| UI: restock inventory action | Hidden | Visible |
| UI: benchmark write forms | Hidden | Visible |

`ROLE_REVENUE_MANAGER` does not inherit `ROLE_ANALYST` through Spring role hierarchy in this codebase; the controller uses `hasAnyRole('ANALYST','REVENUE_MANAGER')` for shared read endpoints. Revenue managers receive their own `ROLE_REVENUE_MANAGER` authority and are explicitly allowed by those shared read rules.

## REST & Streaming API Reference

Controller aliases include compatibility `/api/**` and `/api/v1/commercial/**` mappings. The table focuses on canonical `/api/v1/**` paths.

| Method | Canonical `/api/v1/**` path | Access | Purpose |
|---|---|---|---|
| GET | `/routes` | Analyst / Revenue Manager | Paginated routes; `active=true` default |
| GET | `/routes/{routeId}/load-factor?from=&to=` | Analyst / Revenue Manager | Seats, passengers, load factor, revenue, yield |
| GET | `/routes/{routeId}/yield?from=&to=` | Analyst / Revenue Manager | Daily revenue/passenger/yield rows |
| GET | `/routes/{routeId}/fare-yield/latest?cabin=` | Analyst / Revenue Manager | Latest fare observation |
| GET | `/routes/{routeId}/fare-yield?from=&to=&cabin=&page=&size=` | Analyst / Revenue Manager | Paginated fare observations |
| GET | `/routes/{routeId}/schedules` | Analyst / Revenue Manager | Upcoming schedules, block duration, open seats |
| POST | `/routes/{routeId}/schedules/reset` | Revenue Manager | Restore upcoming schedule inventory |
| POST | `/simulations/fare-yield` | Revenue Manager | Start fare/yield simulation |
| GET | `/simulations/fare-yield/{runId}` | Revenue Manager | Read simulation run status |
| GET | `/routes/{routeId}/competitors/capacity?from=&to=` | Analyst / Revenue Manager | Configured corridor capacity/benchmark rows |
| POST | `/routes/{routeId}/competitors/capacity` | Revenue Manager | Replace one configured competitor capacity row |
| POST | `/routes/{routeId}/benchmark-baseline` | Revenue Manager | Replace owned baseline |
| GET | `/ingestion/status` | Analyst / Revenue Manager | Read ingestion/simulation enabled status |
| POST | `/ingestion/status` | Revenue Manager | Enable/disable ingestion/simulation |
| POST | `/ai/analyze` | Analyst / Revenue Manager | Grounded Gemini AI analysis |
| GET | `/commercial/stream` | Analyst / Revenue Manager | SSE `commercial-update` events |
| GET | `/commercial/events` | Analyst / Revenue Manager | SSE compatibility alias |

The controller also exposes `GET /api/me` for subject, issuer, audience, and filtered role information. It is not under `/api/v1`.

### Compatibility Aliases

The controller also maps older compatibility paths:

- `/api/routes` and `/api/v1/commercial/routes`
- `/api/routes/{routeId}/load-factor` and `/api/v1/commercial/routes/{routeId}/load-factor`
- `/api/routes/{routeId}/yield` and `/api/v1/commercial/routes/{routeId}/yield`
- `/api/routes/{routeId}/fare-yield` / `latest` and `/api/v1/commercial/routes/{routeId}/fare-yield` / `latest`
- `/api/simulations/fare-yield` and `/api/v1/commercial/simulations/fare-yield`
- `/api/simulations/fare-yield/{runId}` and `/api/v1/commercial/simulations/fare-yield/{runId}`
- `/api/routes/{routeId}/competitors/capacity` and `/api/v1/commercial/routes/{routeId}/competitors/capacity`
- `/api/routes/{routeId}/benchmark-baseline` and `/api/v1/commercial/routes/{routeId}/benchmark-baseline`
- `/api/v1/commercial/ingestion/status`
- `/api/v1/commercial/events`

### AI Analyze Request / Response

```json
{
  "routeId": 1,
  "from": "2026-04-01",
  "to": "2026-04-30",
  "prompt": "Why has revenue changed on this route?"
}
```

```json
{
  "answer": "Executive briefing...",
  "groundedMetrics": {},
  "modelUsed": "gemini-3.5-flash-lite",
  "fallbackUsed": false
}
```

If Gemini is unavailable or the API key is blank, `modelUsed` is `RULE_BASED_FALLBACK` and `fallbackUsed` is `true`.

## Local Development & Docker Compose Quickstart

### Prerequisites

- Java 21
- Node.js 20+ / npm
- Docker Desktop with Docker Compose, or local PostgreSQL 16
- Auth0 SPA application and API
- Optional Google Gemini API key

### 1. Create `.env`

```powershell
Copy-Item .env.example .env
```

Set strong PostgreSQL credentials, Auth0 issuer/audience/roles claim, frontend Auth0 values, and Gemini:

```dotenv
POSTGRES_DB=airline_ci
POSTGRES_USER=airline
POSTGRES_PASSWORD=<strong-password>

AUTH0_ISSUER_URI=https://<tenant>.auth0.com/
AUTH0_AUDIENCE=https://api.<domain>/airline-ci
AUTH0_ROLES_CLAIM=https://airline-ci.example.com/roles
AUTH0_FRONTEND_ORIGIN=http://localhost:3000

NUXT_PUBLIC_API_BASE=http://localhost:8080/api/v1
NUXT_PUBLIC_AUTH0_DOMAIN=<tenant>.auth0.com
NUXT_PUBLIC_AUTH0_CLIENT_ID=<spa-client-id>
NUXT_PUBLIC_AUTH0_AUDIENCE=https://api.<domain>/airline-ci
NUXT_PUBLIC_AUTH0_ROLES_CLAIM=https://airline-ci.example.com/roles
NUXT_PUBLIC_AUTH0_REDIRECT_URI=http://localhost:3000/callback

GEMINI_API_KEY=<google-ai-studio-key>
GEMINI_MODEL=gemini-3.5-flash-lite
```

For Docker Compose, keep:

```dotenv
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/airline_ci
SPRING_DATASOURCE_USERNAME=airline
SPRING_DATASOURCE_PASSWORD=<same-password>
```

Never commit `.env`; it contains secrets.

### 2. Configure Auth0

1. Create an Auth0 SPA application.
2. Add `http://localhost:3000/callback` to Allowed Callback URLs.
3. Add `http://localhost:3000` to Allowed Logout URLs and Allowed Web Origins.
4. Create an Auth0 API whose identifier equals `AUTH0_AUDIENCE` / `NUXT_PUBLIC_AUTH0_AUDIENCE`.
5. Add a Post Login Action that writes supported roles to the configured custom namespace claim.
6. Assign users `ROLE_ANALYST`, `ROLE_REVENUE_MANAGER`, or both.

Supported role values:

- `ROLE_ANALYST`
- `ROLE_REVENUE_MANAGER`

The backend also reads standard `roles` claims and maps `read:analytics` / `manage:revenue` permissions.

### 3. Docker Compose Quickstart

```powershell
docker compose --env-file .env up --build
```

This starts PostgreSQL 16, Spring Boot, and the Nuxt frontend containers.

Open:

- Frontend: `http://localhost:3000`
- Backend: `http://localhost:8080`
- PostgreSQL: `127.0.0.1:5432`

Flyway runs V1–V5 automatically when the backend starts.

Stop:

```powershell
docker compose --env-file .env down
```

Remove the named PostgreSQL volume only when intentionally resetting all database data:

```powershell
docker compose --env-file .env down -v
```

### 4. Local Gradle + Nuxt Quickstart

Start PostgreSQL 16 locally or with Docker:

```powershell
docker compose --env-file .env up -d postgres
```

For local Gradle, override the datasource URL to `127.0.0.1`:

```powershell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5432/airline_ci"
$env:SPRING_DATASOURCE_USERNAME="airline"
$env:SPRING_DATASOURCE_PASSWORD="<strong-password>"
```

Load other `.env` values into PowerShell, then run:

```powershell
cd backend
.\gradlew.bat bootRun
```

In another terminal:

```powershell
cd frontend
npm install
npm run dev
```

The frontend expects `NUXT_PUBLIC_API_BASE=http://localhost:8080/api/v1`.

### 5. Build & Test

```powershell
cd backend
.\gradlew.bat test
.\gradlew.bat clean build

cd ../frontend
npm install
npm run build
```

## Database Migrations

Flyway migration history:

| Migration | Purpose |
|---|---|
| V1 | Initial schema: airports, routes, schedules, booking metrics, fare observations, simulation runs/configs, competitors, competitor capacity, baselines |
| V2 | 7-day rolling flight schedule seed data |
| V3 | BOM / DEL airports, activated DXB → LHR, and Indian/international routes |
| V4 | Historical January 2026 metrics/fares/competitor capacity for all routes |
| V5 | Full-year migration named `V5__seed_full_year_2026_metrics.sql`; seeds seasonal daily booking metrics, fare observations, and competitor capacity from April through December across 8 corridors |

V5 uses `WHERE NOT EXISTS` checks to avoid duplicating existing booking, fare, or competitor capacity rows.
