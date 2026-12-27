CREATE TABLE airports (
    iata_code VARCHAR(3) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    city VARCHAR(255),
    country VARCHAR(100)
);

CREATE TABLE routes (
    id BIGSERIAL PRIMARY KEY,
    origin_iata VARCHAR(3) NOT NULL REFERENCES airports(iata_code),
    destination_iata VARCHAR(3) NOT NULL REFERENCES airports(iata_code),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_route_origin_destination UNIQUE (origin_iata, destination_iata)
);

CREATE TABLE flight_schedules (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    flight_number VARCHAR(20) NOT NULL,
    departure_utc TIMESTAMP WITH TIME ZONE NOT NULL,
    arrival_utc TIMESTAMP WITH TIME ZONE NOT NULL,
    seats_available INTEGER NOT NULL CHECK (seats_available >= 0)
);

CREATE TABLE booking_metrics (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    period_start DATE NOT NULL,
    seats_available INTEGER NOT NULL CHECK (seats_available >= 0),
    passengers_booked INTEGER NOT NULL CHECK (passengers_booked >= 0),
    revenue NUMERIC(14,2) NOT NULL CHECK (revenue >= 0),
    source_label VARCHAR(80) NOT NULL,
    CONSTRAINT uq_booking_metric_route_period UNIQUE (route_id, period_start)
);

CREATE TABLE fare_observations (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    observed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    cabin VARCHAR(30) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    average_fare NUMERIC(12,2) NOT NULL CHECK (average_fare >= 0),
    yield_amount NUMERIC(12,2) NOT NULL CHECK (yield_amount >= 0),
    seats_remaining INTEGER NOT NULL CHECK (seats_remaining >= 0),
    source_label VARCHAR(80) NOT NULL
);
CREATE INDEX idx_fare_route_observed ON fare_observations(route_id, observed_at DESC);

CREATE TABLE simulation_runs (
    id UUID PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL,
    interval_seconds INTEGER NOT NULL,
    generated_count INTEGER NOT NULL DEFAULT 0,
    observation_limit INTEGER NOT NULL,
    seed_value BIGINT
);

CREATE TABLE simulation_configs (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    interval_seconds INTEGER NOT NULL,
    cabin VARCHAR(30) NOT NULL,
    base_fare NUMERIC(12,2) NOT NULL,
    fare_variance NUMERIC(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    seed_value BIGINT,
    CONSTRAINT uq_sim_config_route_cabin UNIQUE (route_id, cabin)
);

CREATE TABLE competitor_airlines (
    id BIGSERIAL PRIMARY KEY,
    airline_code VARCHAR(3) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE competitor_capacity (
    id BIGSERIAL PRIMARY KEY,
    competitor_airline_id BIGINT NOT NULL REFERENCES competitor_airlines(id),
    route_id BIGINT NOT NULL REFERENCES routes(id),
    period_start DATE NOT NULL,
    frequency INTEGER NOT NULL CHECK (frequency >= 0),
    seats_available INTEGER NOT NULL CHECK (seats_available >= 0),
    source_label VARCHAR(80) NOT NULL,
    CONSTRAINT uq_competitor_route_period UNIQUE (competitor_airline_id, route_id, period_start)
);
CREATE INDEX idx_capacity_route_period ON competitor_capacity(route_id, period_start);

CREATE TABLE benchmark_baselines (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL UNIQUE REFERENCES routes(id),
    effective_period DATE NOT NULL,
    owned_seats_per_period INTEGER NOT NULL CHECK (owned_seats_per_period >= 0),
    owned_frequency_per_period INTEGER NOT NULL CHECK (owned_frequency_per_period >= 0),
    source_label VARCHAR(80) NOT NULL
);

INSERT INTO airports (iata_code, name, city, country) VALUES
('JFK','John F. Kennedy International','New York','US'),
('LAX','Los Angeles International','Los Angeles','US'),
('LHR','London Heathrow','London','GB'),
('DXB','Dubai International','Dubai','AE');

INSERT INTO routes(origin_iata,destination_iata,active) VALUES
('JFK','LAX',TRUE), ('LAX','JFK',TRUE), ('LHR','DXB',TRUE), ('DXB','LHR',FALSE);

INSERT INTO booking_metrics(route_id,period_start,seats_available,passengers_booked,revenue,source_label)
SELECT r.id, d.period_start,
       180 + ((extract(doy FROM d.period_start::timestamp)::int % 7) * 5),
       140 + ((extract(doy FROM d.period_start::timestamp)::int % 11) * 4),
       42000 + ((extract(doy FROM d.period_start::timestamp)::int % 9) * 2100),
       'SEED_DATA'
FROM routes r
CROSS JOIN (SELECT DATE '2026-01-01' + n AS period_start FROM generate_series(0,59) n) d
WHERE r.origin_iata='JFK' AND r.destination_iata='LAX';

INSERT INTO competitor_airlines(airline_code,name,active) VALUES
('UA','United Airlines',TRUE), ('DL','Delta Air Lines',TRUE), ('AA','American Airlines',TRUE);

INSERT INTO competitor_capacity(competitor_airline_id,route_id,period_start,frequency,seats_available,source_label)
SELECT ca.id,r.id,DATE '2026-01-01' + n,1,150+n%80,'CONFIGURED_BENCHMARK'
FROM competitor_airlines ca
CROSS JOIN routes r
CROSS JOIN generate_series(0,29) n
WHERE r.origin_iata='JFK' AND r.destination_iata='LAX';

INSERT INTO benchmark_baselines(route_id,effective_period,owned_seats_per_period,owned_frequency_per_period,source_label)
SELECT id,DATE '2026-01-01',180,2,'CONFIGURED_BENCHMARK' FROM routes
WHERE origin_iata='JFK' AND destination_iata='LAX';
