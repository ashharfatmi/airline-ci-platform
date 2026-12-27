# Airline Competitive Intelligence Platform — Phase 1 MVP Plan

## Purpose

Deliver a Phase 1 web application for airline revenue teams that provides route and load-factor analytics, simulated live fare/yield updates, and competitor capacity benchmarking. Phase 1 is intentionally limited to the four MVP capabilities below. No production airline integrations, forecasting, recommendation engines, notifications, payments, or other luxury features are included.

## Delivery Order

The milestones are sequential. Do not start a later milestone until the preceding milestone has passed its acceptance criteria.

1. Foundation and Auth0 RBAC
2. Route and Load Factor Analytics
3. Live Fare/Yield Ingestion Simulation
4. Competitor Capacity Benchmarking
5. Integrated MVP Validation and Release Readiness

---

## Milestone 1 — Foundation and Auth0 RBAC

### Objective

Establish the runnable backend, frontend, database, configuration, authentication, and role-authorized API baseline.

### Scope

**Backend**
- Initialize a REST API service in `backend/`.
- Initialize a relational data source and migrations.
- Add environment-based configuration for database, server URL, Auth0 issuer, audience, and frontend URL.
- Implement Auth0 bearer-token validation and role extraction.
- Support exactly two application roles:
  - `ROLE_ANALYST`: read access to analytics and operational dashboards.
  - `ROLE_REVENUE_MANAGER`: all `ROLE_ANALYST` permissions plus write access to simulation configuration and benchmark baseline configuration.
- Implement an authorization middleware that returns `401` for missing or invalid tokens and `403` when the authenticated identity lacks the required role.
- Expose `GET /api/me` for the effective identity and role.
- Define CORS allowlisting for only the configured frontend origin.

**Frontend**
- Initialize the web application in `frontend/`.
- Integrate Auth0 login and logout.
- Persist only the Auth0-managed session needed for login.
- Render a protected application shell and route unauthenticated users to login.
- Disable or hide write controls for users without `ROLE_REVENUE_MANAGER`.
- Render a clear `403` result for a denied action.

**Auth0 configuration**
- Configure Auth0 access tokens to include a custom role claim or use Auth0 RBAC with permission mapping that is validated server-side.
- Document required environment variables and a test setup for one `ROLE_ANALYST` user and one `ROLE_REVENUE_MANAGER` user.
- Do not add application-level user provisioning, invitation, or role-management screens.

**Database scope**
- Create migrations for users or role mappings only if locally needed for Auth0 subject-to-role display; do not create a local password system.
- Keep all role authorization decisions derived from validated Auth0 claims.

### Acceptance Criteria

- The backend and frontend start successfully from documented commands.
- Auth0 login and logout complete through the frontend.
- `GET /api/me` returns identity and effective role only for a valid token.
- A missing or invalid token receives `401`.
- An analyst can read protected read endpoints.
- An analyst is rejected with `403` from revenue-manager-only write endpoints.
- A revenue manager can complete all revenue-manager-only actions in this plan.
- Roles are not accepted from a request body or query parameter.
- No password authentication or local account system is present.

### Dependencies

- Auth0 tenant and application/API configuration.
- Database availability.

---

## Milestone 2 — Route and Load Factor Analytics

### Objective

Provide a usable view of route performance and load factor over a selectable period.

### Scope

**Data model**
- `Route`: route ID, origin IATA code, destination IATA code, and active status.
- `RoutePeriodMetric`: route ID, UTC period date or period start, seats available, passengers booked, revenue, and source label.
- `LoadFactor`: derived as `passengers booked / seats available`, or stored for query convenience if it remains reproducible from source values.
- Use IATA-formatted airport codes and UTC timestamps.

**Backend/API**
- Seed or import a small representative Phase 1 dataset for supported routes.
- `GET /api/routes` — list active routes.
- `GET /api/routes/{routeId}/load-factor?from=YYYY-MM-DD&to=YYYY-MM-DD` — return period metrics and summary totals.
- `GET /api/routes/{routeId}/yield?from=YYYY-MM-DD&to=YYYY-MM-DD` — return revenue per passenger or documented equivalent yield metric.
- Read endpoints require `ROLE_ANALYST` or `ROLE_REVENUE_MANAGER`.
- Return stable empty results when a valid route has no data in the requested range.
- Reject invalid IATA codes or malformed date ranges with `400`.
- Use a server-defined period granularity: daily by default, with optional `period=day|week|month` only if both data aggregation and UI support are implemented.

**Frontend**
- Route selector.
- Date range fields.
- A load-factor table and time-series chart.
- Route summary cards for seats, passengers, load factor, and revenue.
- Loading, empty, validation, and server-error states.
- Analyst and revenue-manager users both have read access.

**Analytics rules**
- Load factor is normalized to percentage.
- If seats available is zero, the load factor is null and must not render as 100%.
- Yield uses available revenue and passengers fields only; clearly label the calculation.
- Do not include forecasting or automated pricing recommendations.

### Acceptance Criteria

- A user can select an active route and date range and retrieve its metrics.
- The load-factor chart and table agree on values.
- Summary load factor is calculated from summed seats and summed passengers, not as an average of row percentages.
- Zero-seat rows do not cause division-by-zero or misleading values.
- At least one route demonstrates empty data and at least one route demonstrates populated data.
- Invalid ranges and route IDs fail predictably.
- Read role authorization passes for both roles.

### Dependencies

- Milestone 1 complete.
- Database migrations and seed/import mechanism.

---

## Milestone 3 — Live Fare/Yield Ingestion Simulation

### Objective

Simulate periodic fare/yield observations for a route and display the latest and historical values without claiming real-time external data.

### Scope

**Data model**
- `FareObservation`: route ID, observation timestamp, cabin, currency, average fare, yield, seats remaining, and source.
- `SimulationRun`: route ID, start/end timestamps, status, interval, and generated observation count.
- `SimulationConfig`: route ID, interval in seconds, cabin, base fare, fare variance, currency, and enabled/disabled status.
- Store source as `SIMULATION`; never label it as live airline or public market data.

**Backend/API**
- `POST /api/simulations/fare-yield` — start a bounded simulation for a supplied route.
- `GET /api/simulations/fare-yield/{runId}` — return run status and summary.
- `GET /api/routes/{routeId}/fare-yield/latest` — return latest simulated observation.
- `GET /api/routes/{routeId}/fare-yield?from=...&to=...&cabin=...` — return simulated history.
- Simulation creation and configuration actions require `ROLE_REVENUE_MANAGER`.
- History and latest read endpoints require `ROLE_ANALYST` or `ROLE_REVENUE_MANAGER`.
- Limit each run to an implementation-defined bounded observation count and reject reconfiguration if no route/cabin is valid.
- Generate observations deterministically from seeded random configuration when a seed is supplied; otherwise allow pseudorandom generation.
- No external GDS, OTA, booking, airline, or public fare API calls.

**Frontend**
- A revenue-manager-only simulation start panel.
- Route and cabin selection.
- Interval and bounded run-duration or observation-count controls.
- Latest fare/yield card for the selected route and cabin.
- Historical fare/yield table and chart.
- A visible `SIMULATION`/`Not real market data` label.
- Start, pending, completed, failed, and disabled run states.
- Read access for analysts after observations exist.

**Ingestion behavior**
- A simulation run must execute asynchronously or through a scheduler-compatible worker entry point.
- Persist each observation once; rerunning the run must not duplicate observations.
- Mark terminal status and stop when the configured observation limit is reached.
- Yield may be calculated from fare divided by a documented distance or segment factor, or stored only if the calculation is consistently reproducible.

### Acceptance Criteria

- A revenue manager can start a bounded simulation and obtain a run ID.
- Generated rows are tagged `SIMULATION`.
- Analysts can read the latest and historical data but cannot start or configure simulations.
- The UI clearly distinguishes simulated data from real-world data.
- Repeated polling does not duplicate observations or run records.
- Run completion occurs without an unbounded process.
- Invalid route, cabin, interval, or observation count receives `400`.

### Dependencies

- Milestone 1 RBAC.
- Milestone 2 route records.

---

## Milestone 4 — Competitor Capacity Benchmarking

### Objective

Compare a selected route’s seats and frequency against configured competitor route capacity.

### Scope

**Data model**
- `CompetitorAirline`: airline code, name, and active status.
- `CompetitorCapacity`: competitor airline ID, route ID, UTC period date, daily or period frequency, seats available, and source label.
- `BenchmarkBaseline`: route ID, owned-airline seats per period, owned-airline frequency per period, and effective period.
- Store source as `CONFIGURED_BENCHMARK` or `SIMULATED_BENCHMARK`; do not imply real-world verified airline data.

**Backend/API**
- `GET /api/routes/{routeId}/competitors/capacity?from=YYYY-MM-DD&to=YYYY-MM-DD` — list competitor and owned capacity by period.
- `POST /api/routes/{routeId}/competitors/capacity` — create or replace a single benchmark record.
- `POST /api/routes/{routeId}/benchmark-baseline` — create or update the owned route baseline.
- Revenue-manager-only writes and analyst-or-revenue-manager reads.
- Aggregation must include competitor seats, competitor flights/frequency, and share of seats if the total is nonzero.
- Validate route, airline, period, frequency, and seats.
- Prevent duplicate capacity records for the same airline, route, and period.
- No scraping or third-party competitor-data ingestion.

**Frontend**
- Route and date-range filter.
- Capacity comparison table.
- Side-by-side or stacked capacity visualization by airline.
- Frequency and seat totals.
- Revenue-manager-only benchmark data entry or replacement form.
- Visible benchmark source label.

**Calculation rules**
- Share of seats = airline seats / total seats across included rows for the period.
- Frequency is a period-specific count, not an inferred on-time rate.
- Missing competitor periods remain absent or zero only as dictated by the aggregation contract, and must be displayed consistently.
- Do not rank competitor “quality” or predict future share.

### Acceptance Criteria

- Both roles can view competitor capacity comparisons.
- A revenue manager can set or replace owned and competitor benchmark records.
- Analysts receive `403` for benchmark write endpoints.
- Duplicate keys are rejected or replaced according to the documented single-record contract.
- Capacity shares sum to approximately 100% for a period when total capacity is nonzero.
- UI states clearly that data is configured/simulated benchmark data.
- Empty, invalid, and server-error states are handled.

### Dependencies

- Milestone 1 RBAC.
- Milestone 2 route records.

---

## Milestone 5 — Integrated MVP Validation and Release Readiness

### Objective

Complete end-to-end validation, documentation, and a minimal deployable Phase 1 release.

### Scope

- Connect all routes and screens into the protected application shell.
- Verify navigation: routes → load factor → simulated fare/yield → competitor capacity.
- Confirm role behavior for `ROLE_ANALYST` and `ROLE_REVENUE_MANAGER`.
- Add seed/reset instructions for deterministic demo data.
- Document API environment variables, database setup, migrations, start commands, test commands, and Auth0 claim configuration.
- Add automated tests for authorization, route analytics calculations, fare simulation bounds, and competitor capacity aggregation.
- Add basic request logging and configuration validation at startup.
- Prepare `.env.example` files without secrets.
- Do not add infrastructure beyond a deployable local/container setup selected for the repository.

### Acceptance Criteria

- Fresh setup produces a runnable demo using the documented commands.
- End-to-end happy paths pass for both roles.
- Unauthorized and forbidden paths are verified.
- Loading, empty, validation, and error states are present in the four MVP screens.
- No real fare or competitor integration is present; visible labels identify all simulated/configured data.
- Automated test suite passes.
- No unimplemented Phase 1 button or control is exposed.
- Phase 1 scope contains only the capabilities in this document.

### Dependencies

- Milestones 1 through 4 complete.

---

## Cross-Milestone API Contract

| Area | Read roles | Write roles |
|---|---|---|
| Identity | Authenticated user | N/A |
| Route/load-factor analytics | `ROLE_ANALYST`, `ROLE_REVENUE_MANAGER` | No write API in Phase 1 |
| Fare/yield history | `ROLE_ANALYST`, `ROLE_REVENUE_MANAGER` | `ROLE_REVENUE_MANAGER` only for simulation start/configuration |
| Competitor capacity | `ROLE_ANALYST`, `ROLE_REVENUE_MANAGER` | `ROLE_REVENUE_MANAGER` only |

All write endpoints must enforce the server-side role check, not depend on frontend hiding.

## Cross-Milestone Data Scope

Use UTC for timestamps and ISO `YYYY-MM-DD` for date-only values. Store currency with each fare observation. Use IATA airport and airline codes consistently. Keep source labels explicit so the UI never presents simulated or configured values as externally verified live data.

Minimum entities:
- Route
- RoutePeriodMetric
- FareObservation
- SimulationRun
- SimulationConfig
- CompetitorAirline
- CompetitorCapacity
- BenchmarkBaseline

No user, role, or domain entity beyond what Auth0 and the MVP need should be introduced in Phase 1.

## Out of Scope for Phase 1

The following are excluded:
- Real GDS, OTA, airline, or booking-system integrations.
- Production real-time streaming or market feeds.
- Demand forecasting or predictive models.
- Automated fare or capacity recommendations.
- Machine learning.
- Pricing controls or booking actions.
- Alerts, subscriptions, export jobs, and scheduled email reports.
- Mobile apps.
- User self-service administration or role assignment.
- Multi-tenancy.
- Revenue optimization, scenario planning, and what-if engines.
- Any feature not explicitly listed in the milestones above.
