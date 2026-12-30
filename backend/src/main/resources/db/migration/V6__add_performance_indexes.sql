CREATE INDEX IF NOT EXISTS idx_booking_metrics_route_period_start
    ON booking_metrics(route_id, period_start);

CREATE INDEX IF NOT EXISTS idx_fare_observations_route_observed_at
    ON fare_observations(route_id, observed_at DESC);

CREATE INDEX IF NOT EXISTS idx_flight_schedules_route_departure_utc
    ON flight_schedules(route_id, departure_utc);

CREATE INDEX IF NOT EXISTS idx_competitor_capacity_route_period_start
    ON competitor_capacity(route_id, period_start);
