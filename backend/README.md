# Airline Competitive Intelligence Backend

Spring Boot 3.4 / Java 21 / Gradle Kotlin DSL / PostgreSQL 16 / Flyway.

## Start locally
1. Copy the root `.env.example` to `.env` and replace Auth0 placeholders.
2. Start PostgreSQL: `docker compose up -d postgres`
3. Start backend: `cd backend && ./gradlew bootRun`

PostgreSQL is available on port 5432. The API is available on port 8080.

## Container start
`docker compose --env-file .env up --build`

## Auth0
Configure a resource server API and a custom namespaced role claim:
`https://airline-ci.example.com/roles` containing `ROLE_ANALYST` and/or `ROLE_REVENUE_MANAGER`.
The server also accepts standard `roles` and `permissions`; `read:analytics` maps to analyst and
`manage:revenue` maps to revenue manager. Tokens are accepted only when issuer and audience match.

Set `AUTH0_ISSUER_URI`, `AUTH0_AUDIENCE`, `AUTH0_CLIENT_ID`, `AUTH0_CLIENT_SECRET`, and
`AUTH0_FRONTEND_ORIGIN`. The client variables are reserved for the Auth0 frontend/client setup.

## API
- `GET /api/me`
- `GET /api/v1/routes`
- `GET /api/v1/routes/{id}/load-factor?from=YYYY-MM-DD&to=YYYY-MM-DD`
- `GET /api/v1/routes/{id}/yield?from=YYYY-MM-DD&to=YYYY-MM-DD`
- `GET /api/v1/routes/{id}/fare-yield?from=ISO-8601&to=ISO-8601&cabin=ECONOMY`
- `GET /api/v1/routes/{id}/fare-yield/latest`
- `POST /api/v1/simulations/fare-yield` (revenue manager)
- `GET /api/v1/simulations/fare-yield/{runId}`
- `GET /api/v1/routes/{id}/competitors/capacity?from=YYYY-MM-DD&to=YYYY-MM-DD`
- Revenue-manager POSTs for capacity and baseline
- `GET /api/v1/commercial/stream`
- `GET|POST /api/v1/ingestion/status`

All fare data is labeled `SIMULATION`; competitor benchmark data is labeled `CONFIGURED_BENCHMARK`.

## Test
`./gradlew test`
