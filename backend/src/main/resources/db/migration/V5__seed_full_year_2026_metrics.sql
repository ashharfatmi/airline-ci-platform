WITH target_routes AS (
    SELECT id, origin_iata, destination_iata
    FROM routes
    WHERE (origin_iata, destination_iata) IN (
        ('JFK', 'LAX'), ('LAX', 'JFK'),
        ('LHR', 'DXB'), ('DXB', 'LHR'),
        ('BOM', 'LHR'), ('LHR', 'BOM'),
        ('DEL', 'DXB'), ('DXB', 'DEL')
    )
),
seed_days AS (
    SELECT n,
           DATE '2026-04-01' + n AS period_start
    FROM generate_series(0, 274) AS n
),
seasonal AS (
    SELECT
        period_start,
        CASE EXTRACT(MONTH FROM period_start)::INT
            WHEN 4 THEN 0.94
            WHEN 5 THEN 0.97
            WHEN 6 THEN 1.01
            WHEN 7 THEN 1.06
            WHEN 8 THEN 1.08
            WHEN 9 THEN 1.02
            WHEN 10 THEN 1.04
            WHEN 11 THEN 1.09
            WHEN 12 THEN 1.12
        END AS load_factor_multiplier,
        CASE EXTRACT(MONTH FROM period_start)::INT
            WHEN 4 THEN 0.98
            WHEN 5 THEN 1.00
            WHEN 6 THEN 1.02
            WHEN 7 THEN 1.04
            WHEN 8 THEN 1.05
            WHEN 9 THEN 1.01
            WHEN 10 THEN 1.03
            WHEN 11 THEN 1.06
            WHEN 12 THEN 1.08
        END AS fare_multiplier
    FROM seed_days
),
route_values AS (
    SELECT r.*,
           CASE
               WHEN r.origin_iata = 'JFK' AND r.destination_iata = 'LAX' THEN 220
               WHEN r.origin_iata = 'LAX' AND r.destination_iata = 'JFK' THEN 215
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'DXB' THEN 205
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'LHR' THEN 200
               WHEN r.origin_iata = 'BOM' AND r.destination_iata = 'LHR' THEN 195
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'BOM' THEN 190
               WHEN r.origin_iata = 'DEL' AND r.destination_iata = 'DXB' THEN 185
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'DEL' THEN 180
           END AS seats,
           CASE
               WHEN r.origin_iata = 'JFK' AND r.destination_iata = 'LAX' THEN 0.76
               WHEN r.origin_iata = 'LAX' AND r.destination_iata = 'JFK' THEN 0.74
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'DXB' THEN 0.78
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'LHR' THEN 0.75
               WHEN r.origin_iata = 'BOM' AND r.destination_iata = 'LHR' THEN 0.79
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'BOM' THEN 0.77
               WHEN r.origin_iata = 'DEL' AND r.destination_iata = 'DXB' THEN 0.73
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'DEL' THEN 0.71
           END AS base_load_factor,
           CASE
               WHEN r.origin_iata = 'JFK' AND r.destination_iata = 'LAX' THEN 420
               WHEN r.origin_iata = 'LAX' AND r.destination_iata = 'JFK' THEN 405
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'DXB' THEN 515
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'LHR' THEN 500
               WHEN r.origin_iata = 'BOM' AND r.destination_iata = 'LHR' THEN 470
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'BOM' THEN 455
               WHEN r.origin_iata = 'DEL' AND r.destination_iata = 'DXB' THEN 325
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'DEL' THEN 310
           END AS base_fare
    FROM target_routes r
),
daily_values AS (
    SELECT
        r.id AS route_id,
        d.n,
        d.period_start,
        r.seats,
        r.base_load_factor,
        r.base_fare,
        s.load_factor_multiplier,
        s.fare_multiplier,
        ((r.id + d.n) % 9 - 4) * 0.0025 AS day_load_variation,
        ((r.id * 3 + d.n) % 7 - 3) * 0.004 AS day_fare_variation
    FROM route_values r
    CROSS JOIN seed_days d
    JOIN seasonal s ON s.period_start = d.period_start
),
booking_values AS (
    SELECT
        route_id,
        period_start,
        seats,
        GREATEST(0, LEAST(seats,
            ROUND(seats * (base_load_factor * load_factor_multiplier + day_load_variation))::INT
        )) AS passengers,
        ROUND(
            base_fare * fare_multiplier * (1 + day_fare_variation),
            2
        ) AS average_fare
    FROM daily_values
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
    b.route_id,
    b.period_start,
    b.seats,
    b.passengers,
    ROUND(b.passengers * b.average_fare, 2),
    'SEED_DATA'
FROM booking_values b
WHERE NOT EXISTS (
    SELECT 1
    FROM booking_metrics existing
    WHERE existing.route_id = b.route_id
      AND existing.period_start = b.period_start
);

WITH target_routes AS (
    SELECT id, origin_iata, destination_iata
    FROM routes
    WHERE (origin_iata, destination_iata) IN (
        ('JFK', 'LAX'), ('LAX', 'JFK'),
        ('LHR', 'DXB'), ('DXB', 'LHR'),
        ('BOM', 'LHR'), ('LHR', 'BOM'),
        ('DEL', 'DXB'), ('DXB', 'DEL')
    )
),
seed_days AS (
    SELECT n,
           DATE '2026-04-01' + n AS period_start
    FROM generate_series(0, 274) AS n
),
seasonal AS (
    SELECT
        period_start,
        CASE EXTRACT(MONTH FROM period_start)::INT
            WHEN 4 THEN 0.98
            WHEN 5 THEN 1.00
            WHEN 6 THEN 1.02
            WHEN 7 THEN 1.04
            WHEN 8 THEN 1.05
            WHEN 9 THEN 1.01
            WHEN 10 THEN 1.03
            WHEN 11 THEN 1.06
            WHEN 12 THEN 1.08
        END AS fare_multiplier
    FROM seed_days
),
route_values AS (
    SELECT r.*,
           CASE
               WHEN r.origin_iata = 'JFK' AND r.destination_iata = 'LAX' THEN 420
               WHEN r.origin_iata = 'LAX' AND r.destination_iata = 'JFK' THEN 405
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'DXB' THEN 515
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'LHR' THEN 500
               WHEN r.origin_iata = 'BOM' AND r.destination_iata = 'LHR' THEN 470
               WHEN r.origin_iata = 'LHR' AND r.destination_iata = 'BOM' THEN 455
               WHEN r.origin_iata = 'DEL' AND r.destination_iata = 'DXB' THEN 325
               WHEN r.origin_iata = 'DXB' AND r.destination_iata = 'DEL' THEN 310
           END AS base_fare
    FROM target_routes r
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
    (d.period_start + INTERVAL '12 hours') AT TIME ZONE 'UTC',
    'ECONOMY',
    'USD',
    ROUND(
        r.base_fare * s.fare_multiplier *
        (1 + (((r.id * 3 + d.n) % 7 - 3) * 0.004)),
        2
    ),
    ROUND(
        r.base_fare * s.fare_multiplier *
        (1 + (((r.id * 3 + d.n) % 7 - 3) * 0.004)) / 12,
        2
    ),
    20 + ((r.id * 7 + d.n * 5) % 60),
    'SEED_DATA'
FROM route_values r
CROSS JOIN seed_days d
JOIN seasonal s ON s.period_start = d.period_start
WHERE NOT EXISTS (
    SELECT 1
    FROM fare_observations existing
    WHERE existing.route_id = r.id
      AND existing.observed_at = (d.period_start + INTERVAL '12 hours') AT TIME ZONE 'UTC'
      AND existing.cabin = 'ECONOMY'
);

WITH target_routes AS (
    SELECT id, origin_iata, destination_iata
    FROM routes
    WHERE (origin_iata, destination_iata) IN (
        ('JFK', 'LAX'), ('LAX', 'JFK'),
        ('LHR', 'DXB'), ('DXB', 'LHR'),
        ('BOM', 'LHR'), ('LHR', 'BOM'),
        ('DEL', 'DXB'), ('DXB', 'DEL')
    )
),
seed_days AS (
    SELECT n,
           DATE '2026-04-01' + n AS period_start
    FROM generate_series(0, 274) AS n
),
seasonal AS (
    SELECT
        period_start,
        CASE EXTRACT(MONTH FROM period_start)::INT
            WHEN 4 THEN 0.94
            WHEN 5 THEN 0.97
            WHEN 6 THEN 1.01
            WHEN 7 THEN 1.06
            WHEN 8 THEN 1.08
            WHEN 9 THEN 1.02
            WHEN 10 THEN 1.04
            WHEN 11 THEN 1.09
            WHEN 12 THEN 1.12
        END AS capacity_multiplier
    FROM seed_days
)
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
    d.period_start,
    1 + ((ca.id + d.n) % 2),
    ROUND(
        (175 + ((r.id * 13 + ca.id * 17 + d.n) % 76)) *
        s.capacity_multiplier
    )::INT,
    'CONFIGURED_BENCHMARK'
FROM competitor_airlines ca
CROSS JOIN target_routes r
CROSS JOIN seed_days d
JOIN seasonal s ON s.period_start = d.period_start
WHERE ca.active = TRUE
  AND NOT EXISTS (
      SELECT 1
      FROM competitor_capacity existing
      WHERE existing.competitor_airline_id = ca.id
        AND existing.route_id = r.id
        AND existing.period_start = d.period_start
  );
