-- Seed realistic 7-day flight schedules across all seeded routes
INSERT INTO flight_schedules (route_id, flight_number, departure_utc, arrival_utc, seats_available)
SELECT
    r.id,
    f.flight_number,
    ((CURRENT_DATE + d.day_offset) + f.dep_time) AT TIME ZONE 'UTC' AS departure_utc,
    ((CURRENT_DATE + d.day_offset) + f.dep_time + f.duration) AT TIME ZONE 'UTC' AS arrival_utc,
    f.seats_available
FROM routes r
CROSS JOIN generate_series(0, 6) AS d(day_offset)
JOIN (
    VALUES
        -- Route 1: JFK -> LAX (~5h 45m block time)
        ('JFK', 'LAX', 'CI101', TIME '12:30:00', INTERVAL '5 hours 45 minutes', 42),
        ('JFK', 'LAX', 'CI105', TIME '17:15:00', INTERVAL '5 hours 50 minutes', 28),
        ('JFK', 'LAX', 'CI109', TIME '22:45:00', INTERVAL '5 hours 40 minutes', 64),

        -- Route 2: LAX -> JFK (~5h 20m eastbound block time)
        ('LAX', 'JFK', 'CI102', TIME '14:00:00', INTERVAL '5 hours 20 minutes', 39),
        ('LAX', 'JFK', 'CI106', TIME '19:30:00', INTERVAL '5 hours 25 minutes', 21),
        ('LAX', 'JFK', 'CI110', TIME '04:15:00', INTERVAL '5 hours 15 minutes', 58),

        -- Route 3: LHR -> DXB (~6h 55m block time)
        ('LHR', 'DXB', 'CI301', TIME '09:40:00', INTERVAL '6 hours 55 minutes', 33),
        ('LHR', 'DXB', 'CI305', TIME '20:15:00', INTERVAL '7 hours 00 minutes', 19),

        -- Route 4: DXB -> LHR (~7h 35m block time)
        ('DXB', 'LHR', 'CI302', TIME '03:45:00', INTERVAL '7 hours 35 minutes', 51),
        ('DXB', 'LHR', 'CI306', TIME '10:30:00', INTERVAL '7 hours 40 minutes', 35)
) AS f(origin_iata, destination_iata, flight_number, dep_time, duration, seats_available)
    ON r.origin_iata = f.origin_iata AND r.destination_iata = f.destination_iata
WHERE NOT EXISTS (
    SELECT 1
    FROM flight_schedules fs
    WHERE fs.route_id = r.id
      AND fs.flight_number = f.flight_number
      AND fs.departure_utc = ((CURRENT_DATE + d.day_offset) + f.dep_time) AT TIME ZONE 'UTC'
);
