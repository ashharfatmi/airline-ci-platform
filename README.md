# Airline Competitive Intelligence Platform

Phase 1 MVP for route analytics, scarcity-driven fare/yield simulation, live flight schedule seat depletion, and configured competitor capacity benchmarking.

## Prerequisites

- Java 21
- Node.js 20+ and npm
- Docker with Docker Compose (or local PostgreSQL 16)
- An Auth0 tenant

Fare observations are labeled `SIMULATION`; benchmark records are labeled `CONFIGURED_BENCHMARK`.
No external market feed is used.

## Key Features

- **Route & Load Factor Analytics:** Interactive KPI cards and historical charts tracking RASK, yield, load factor, and revenue across seeded routes.
- **Flight Schedule & Seat Inventory:** 7-day rolling departure schedules (`flight_schedules`) displaying block durations, open seat counts, and real-time inventory health statuses (`HEALTHY` > 45 seats, `MODERATE` 25–45 seats, `LOW` < 25 seats, `CRITICAL` < 15 seats).
- **Scarcity-Driven Dynamic Fare Surge & SSE Streaming:** Each scheduled simulation tick decrements `seats_available` (by 1–3 seats, clamped at `0`) on the earliest upcoming flight departure with open seats and applies a dynamic fare/yield multiplier based on remaining seat scarcity:
  - `NORMAL` (`>= 25` seats): Standard baseline variance
  - `LOW` (`15–24` seats): `+8%` to `+15%` fare uplift
  - `CRITICAL` (`< 15` seats): `+18%` to `+28%` fare surge
  - Live updates stream over `/api/v1/commercial/stream` (SSE), updating both historical fare charts and schedule table rows in place.
- **Revenue Manager Inventory Restock:** Role-protected action allowing `ROLE_REVENUE_MANAGER` users to restore upcoming flight seat inventory (`POST /api/v1/routes/{routeId}/schedules/reset`) for repeatable pricing simulations.

## 1. Copy environment files

```powershell
Copy-Item .env.example .env
Copy-Item frontend/.env.example frontend/.env
```

Never commit `.env` or `frontend/.env`. Set strong database credentials. Compose binds PostgreSQL only to `127.0.0.1`.

Example root `.env`:

```dotenv
POSTGRES_DB=airline_ci
POSTGRES_USER=airline
POSTGRES_PASSWORD=<strong-random-password>
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/airline_ci
SPRING_DATASOURCE_USERNAME=airline
SPRING_DATASOURCE_PASSWORD=<same-strong-random-password>

AUTH0_ISSUER_URI=https://<tenant>about:sanitized
AUTH0_AUDIENCE=https://api.<domain>/airline-ci
AUTH0_ROLES_CLAIM=https://example.com
AUTH0_FRONTEND_ORIGIN=http://localhost:3000

SERVER_PORT=8080
INGESTION_ENABLED=true
```

Example `frontend/.env`:

```dotenv
NUXT_PUBLIC_API_BASE=http://localhost:8080/api/v1
NUXT_PUBLIC_AUTH0_DOMAIN=<tenant>.auth0.com
NUXT_PUBLIC_AUTH0_CLIENT_ID=<spa-client-id>
NUXT_PUBLIC_AUTH0_AUDIENCE=https://api.<domain>/airline-ci
NUXT_PUBLIC_AUTH0_ROLES_CLAIM=https://example.com
NUXT_PUBLIC_AUTH0_REDIRECT_URI=http://localhost:3000/callback
```

## 2. Configure Auth0

1. Create an Auth0 **SPA Application** (`Token Endpoint Authentication Method: None`).
2. Add `http://localhost:3000/callback` to Allowed Callback URLs.
3. Add `http://localhost:3000` to Allowed Logout URLs and Allowed Web Origins.
4. Create an Auth0 **API**.
5. Set its Identifier to the exact `AUTH0_AUDIENCE` and `NUXT_PUBLIC_AUTH0_AUDIENCE` value, and enable **User-Delegated Access** for your SPA under **API Access**.
6. Configure login to request the API audience.

### Custom namespace role claim

Create a Post Login Action and add:

```text
https://example.com
```

Set the claim to an array of Auth0 role names:

```js
exports.onExecutePostLogin = async (event, api) => {
  const roles = event.authorization?.roles || [];
  api.idToken.setCustomClaim(
    'https://example.com',
    roles
  );

  api.accessToken.setCustomClaim(
    'https://example.com',
    roles
  );
};
```

Supported role values are `ROLE_ANALYST`, `ROLE_REVENUE_MANAGER`, or both.
The backend also accepts standard `roles` and maps `read:analytics` to
`ROLE_ANALYST` and `manage:revenue` to `ROLE_REVENUE_MANAGER`.

### Two test users and roles

| Test user | Auth0 role | Access |
|---|---|---|
| Analyst | `ROLE_ANALYST` | Routes, analytics, flight schedules, benchmark reads, SSE |
| Revenue Manager | `ROLE_REVENUE_MANAGER` | All analyst reads plus simulations, schedule inventory restock, benchmarks, baseline, and ingestion writes |

Revenue managers inherit analyst read access.

## 3. Database startup

```powershell
docker compose --env-file .env up -d postgres
docker compose --env-file .env ps
docker compose --env-file .env logs postgres
```

Flyway migrations and deterministic seed data run when the backend starts, populating routes (`JFK → LAX`, `LAX → JFK`, `LHR → DXB`, `DXB → LHR`) and 7-day rolling `flight_schedules`.
The seeded active route is JFK → LAX; DXB → LHR is inactive.
Do not remove the `127.0.0.1:` PostgreSQL bind for an untrusted network.

## 4. Backend startup

Direct local startup (load `.env` into PowerShell first):

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]+?)\s*=\s*(.*)\s*$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd backend
.\gradlew.bat bootRun
```

Set `SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5432/airline_ci`
for direct local startup. Docker Compose uses `jdbc:postgresql://postgres:5432/airline_ci`.
Backend: `http://localhost:8080`.

## 5. Frontend startup

```powershell
cd frontend
npm install
npm run dev
```

Frontend: `http://localhost:3000`.

## 6. JWT mock testing

```powershell
cd backend
.\gradlew.bat test --tests "com.airline.ci.config.Auth0RolesConverterTest"
```

The test builds a JWT object and verifies role conversion without network access.
For an endpoint test, use Spring Security's mock JWT support:

```java
mockMvc.perform(get("/api/v1/routes")
    .with(jwt().jwt(jwt -> jwt
        .subject("auth0|analyst")
        .audience(List.of("https://example.com"))
        .claim("https://example.com", List.of("ROLE_ANALYST")))))
    .andExpect(status().isOk());
```

Never disable issuer or audience validation in deployed configuration.
The in-memory test profile can be run with:

```powershell
cd backend
.\gradlew.bat test -Dspring.profiles.active=test
```

## 7. Docker startup

```powershell
docker compose --env-file .env up -d --build
docker compose --env-file .env ps
docker compose --env-file .env down
```

The frontend remains a separate local process unless separately containerized.

## 8. Build commands

```powershell
cd backend
.\gradlew.bat clean build
.\gradlew.bat test

cd ../frontend
npm install
npm run build
```

## API and SSE

- `GET /api/me`
- `GET /api/v1/routes`
- `GET /api/v1/routes/{routeId}/load-factor`
- `GET /api/v1/routes/{routeId}/yield`
- `GET /api/v1/routes/{routeId}/fare-yield/latest`
- `GET /api/v1/routes/{routeId}/fare-yield`
- `GET /api/v1/routes/{routeId}/schedules` — upcoming flight departures, block durations, and live open seat counts
- `POST /api/v1/routes/{routeId}/schedules/reset` — revenue manager (restocks open seats on upcoming flights)
- `POST /api/v1/simulations/fare-yield` — revenue manager
- `GET /api/v1/simulations/fare-yield/{runId}` — revenue manager
- `GET /api/v1/routes/{routeId}/competitors/capacity`
- `POST /api/v1/routes/{routeId}/competitors/capacity` — revenue manager
- `POST /api/v1/routes/{routeId}/benchmark-baseline` — revenue manager
- `GET /api/v1/commercial/stream` — live SSE stream emitting fare ticks, scarcity tiers (`NORMAL`, `LOW`, `CRITICAL`), and seat updates

Missing or invalid bearer tokens receive `401`; authenticated users without the required
role receive `403`. Backend role checks are authoritative; frontend middleware is navigation UX only.
