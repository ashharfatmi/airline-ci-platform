-- Seed historical dashboard data for every route except JFK -> LAX.
-- All metrics use the same 2026-01-01 through 2026-01-31 reporting window.

WITH target_routes AS (
    SELECT id, origin_iata, destination_iata
    FROM routes
    WHERE (origin_iata, destination_iata) IN (
        ('LAX', 'JFK'),
        ('LHR', 'DXB'),
        ('DXB', 'LHR'),
        ('BOM', 'LHR'),
        ('LHR', 'BOM'),
        ('DEL', 'DXB'),
        ('DXB', 'DEL')
    )
),
seed_days AS (
    SELECT n,
           DATE '2026-01-01' + n AS period_start
    FROM generate_series(0, 30) AS n
)
INSERT INTO booking_metrics (
    route_id,
    period_start,
    seats_available,
    passengers_booked,
    revenue,
    source_label
)
SELECT
    r.id,
    d.period_start,
    180 + ((r.id + d.n) % 7) * 5,
    145 + ((r.id * 3 + d.n) % 12) * 4,
    ROUND(
        (42000 + ((r.id * 1700 + d.n * 2100) % 36000))::NUMERIC,
        2
    ),
    'SEED_DATA'
FROM target_routes r
CROSS JOIN seed_days d
ON CONFLICT (route_id, period_start) DO UPDATE
SET seats_available = EXCLUDED.seats_available,
    passengers_booked = EXCLUDED.passengers_booked,
    revenue = EXCLUDED.revenue,
    source_label = EXCLUDED.source_label;

WITH target_routes AS (
    SELECT id
    FROM routes
    WHERE (origin_iata, destination_iata) IN (
        ('LAX', 'JFK'),
        ('LHR', 'DXB'),
        ('DXB', 'LHR'),
        ('BOM', 'LHR'),
        ('LHR', 'BOM'),
        ('DEL', 'DXB'),
        ('DXB', 'DEL')
    )
),
seed_days AS (
    SELECT n,
           TIMESTAMP WITH TIME ZONE '2026-01-01 12:00:00+00' + (n * INTERVAL '1 day') AS observed_at
    FROM generate_series(0, 30) AS n
)
INSERT INTO fare_observations (
    route_id,
    observed_at,
    cabin,
    currency,
    average_fare,
    yield_amount,
    seats_remaining,
    source_label
)
SELECT
    r.id,
    d.observed_at,
    'ECONOMY',
    'USD',
    ROUND(
        (220 + ((r.id * 17 + d.n * 13) % 180))::NUMERIC,
        2
    ),
    ROUND(
        (220 + ((r.id * 17 + d.n * 13) % 180))::NUMERIC / 12,
        2
    ),
    25 + ((r.id * 5 + d.n * 7) % 55),
    'SEED_DATA'
FROM target_routes r
CROSS JOIN seed_days d;

INSERT INTO competitor_capacity (
    competitor_airline_id,
    route_id,
    period_start,
    frequency,
    seats_available,
    source_label
)
SELECT
    ca.id,
    r.id,
    DATE '2026-01-01' + d.n,
    1 + ((ca.id + d.n) % 2),
    160 + ((ca.id * 37 + r.id * 11 + d.n * 7) % 121),
    'CONFIGURED_BENCHMARK'
FROM competitor_airlines ca
CROSS JOIN routes r
CROSS JOIN generate_series(0, 30) AS d(n)
WHERE (r.origin_iata, r.destination_iata) IN (
    ('LAX', 'JFK'),
    ('LHR', 'DXB'),
    ('DXB', 'LHR'),
    ('BOM', 'LHR'),
    ('LHR', 'BOM'),
    ('DEL', 'DXB'),
    ('DXB', 'DEL')
)
ON CONFLICT (competitor_airline_id, route_id, period_start) DO UPDATE
SET frequency = EXCLUDED.frequency,
    seats_available = EXCLUDED.seats_available,
    source_label = EXCLUDED.source_label;

INSERT INTO benchmark_baselines (
    route_id,
    effective_period,
    owned_seats_per_period,
    owned_frequency_per_period,
    source_label
)
SELECT
    r.id,
    DATE '2026-01-01',
    180 + ((r.id * 5) % 35),
    2 + (r.id % 2),
    'CONFIGURED_BENCHMARK'
FROM routes r
WHERE (r.origin_iata, r.destination_iata) IN (
    ('LAX', 'JFK'),
    ('LHR', 'DXB'),
    ('DXB', 'LHR'),
    ('BOM', 'LHR'),
    ('LHR', 'BOM'),
    ('DEL', 'DXB'),
    ('DXB', 'DEL')
)
ON CONFLICT (route_id) DO UPDATE
SET effective_period = EXCLUDED.effective_period,
    owned_seats_per_period = EXCLUDED.owned_seats_per_period,
    owned_frequency_per_period = EXCLUDED.owned_frequency_per_period,
    source_label = EXCLUDED.source_label;
