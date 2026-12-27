-- 0. Seed Mumbai (BOM) and New Delhi (DEL) in airports table first
INSERT INTO airports (iata_code, name, city, country)
VALUES
    ('BOM', 'Chhatrapati Shivaji Maharaj International Airport', 'Mumbai', 'India'),
    ('DEL', 'Indira Gandhi International Airport', 'New Delhi', 'India')
ON CONFLICT (iata_code) DO NOTHING;

-- 1. Activate existing DXB -> LHR route
UPDATE routes
SET active = true
WHERE origin_iata = 'DXB' AND destination_iata = 'LHR';

-- 2. Seed major Indian & International corridors (BOM <-> LHR, DEL <-> DXB)
INSERT INTO routes (origin_iata, destination_iata, active)
VALUES
    ('BOM', 'LHR', true),
    ('LHR', 'BOM', true),
    ('DEL', 'DXB', true),
    ('DXB', 'DEL', true)
ON CONFLICT (origin_iata, destination_iata) DO UPDATE
SET active = EXCLUDED.active;

-- 3. Seed 7-day rolling flight schedules for BOM <-> LHR and DEL <-> DXB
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
        -- Mumbai (BOM) <-> London Heathrow (LHR) (~9h 30m block time)
        ('BOM', 'LHR', 'CI401', TIME '02:15:00', INTERVAL '9 hours 35 minutes', 48),
        ('BOM', 'LHR', 'CI405', TIME '13:40:00', INTERVAL '9 hours 30 minutes', 22),
        ('LHR', 'BOM', 'CI402', TIME '09:50:00', INTERVAL '9 hours 15 minutes', 54),

        -- New Delhi (DEL) <-> Dubai (DXB) (~3h 45m block time)
        ('DEL', 'DXB', 'CI501', TIME '04:30:00', INTERVAL '3 hours 50 minutes', 36),
        ('DEL', 'DXB', 'CI507', TIME '19:15:00', INTERVAL '3 hours 45 minutes', 18),
        ('DXB', 'DEL', 'CI502', TIME '09:45:00', INTERVAL '3 hours 25 minutes', 61)
) AS f(origin_iata, destination_iata, flight_number, dep_time, duration, seats_available)
    ON r.origin_iata = f.origin_iata AND r.destination_iata = f.destination_iata
WHERE NOT EXISTS (
    SELECT 1
    FROM flight_schedules fs
    WHERE fs.route_id = r.id
      AND fs.flight_number = f.flight_number
      AND fs.departure_utc = ((CURRENT_DATE + d.day_offset) + f.dep_time) AT TIME ZONE 'UTC'
);
