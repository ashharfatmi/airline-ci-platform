package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class IngestionService {
    private final RouteRepository routes;
    private final FareObservationRepository fares;
    private final FlightScheduleRepository schedules;
    private final StreamService stream;
    private final AtomicBoolean enabled = new AtomicBoolean(true);

    @Autowired
    public IngestionService(RouteRepository routes,
            FareObservationRepository fares,
            FlightScheduleRepository schedules,
            StreamService stream) {
        this.routes = routes;
        this.fares = fares;
        this.schedules = schedules;
        this.stream = stream;
    }

    // Kept for backward compatibility with existing unit tests
    public IngestionService(RouteRepository routes,
            BookingMetricRepository unusedMetrics,
            FareObservationRepository fares,
            StreamService stream) {
        this(routes, fares, null, stream);
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    public void setEnabled(boolean value) {
        enabled.set(value);
    }

    @Scheduled(fixedRate = 15000)
    @Transactional
    public void ingest() {
        if (!enabled.get())
            return;
        OffsetDateTime now = OffsetDateTime.now();
        List<Map<String, Object>> scheduleUpdates = new ArrayList<>();
        for (Route route : routes.findAll()) {
            if (!route.isActive())
                continue;
            RandomLike random = new RandomLike(route.getId() ^ now.toEpochSecond());
            BigDecimal fare = BigDecimal.valueOf(220 + random.next(160)).setScale(2, RoundingMode.HALF_UP);
            int routeSeatsRemaining = random.next(80);

            if (schedules != null) {
                List<FlightSchedule> upcoming = schedules
                        .findByRouteIdAndDepartureUtcAfterAndSeatsAvailableGreaterThanOrderByDepartureUtcAsc(
                                route.getId(), now, 1);
                if (!upcoming.isEmpty()) {
                    FlightSchedule schedule = upcoming.get(0);
                    int decrement = 1 + random.next(3);
                    schedule.decrementSeats(decrement);
                    schedules.save(schedule);
                    routeSeatsRemaining = schedule.getSeatsAvailable();

                    String scarcityTier;
                    BigDecimal surgePercent = BigDecimal.ZERO;
                    if (routeSeatsRemaining < 15) {
                        scarcityTier = "CRITICAL";
                        surgePercent = BigDecimal.valueOf(18 + random.next(11));
                    } else if (routeSeatsRemaining < 25) {
                        scarcityTier = "LOW";
                        surgePercent = BigDecimal.valueOf(8 + random.next(8));
                    } else {
                        scarcityTier = "NORMAL";
                    }
                    BigDecimal multiplier = BigDecimal.ONE.add(
                            surgePercent.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
                    fare = fare.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);

                    Map<String, Object> scheduleUpdate = new LinkedHashMap<>();
                    scheduleUpdate.put("routeId", route.getId());
                    scheduleUpdate.put("flightScheduleId", schedule.getId());
                    scheduleUpdate.put("flightNumber", schedule.getFlightNumber());
                    scheduleUpdate.put("seatsAvailable", schedule.getSeatsAvailable());
                    scheduleUpdate.put("scarcityTier", scarcityTier);
                    scheduleUpdate.put("status", "SIMULATION");
                    scheduleUpdates.add(scheduleUpdate);
                }
            }
            BigDecimal yieldAmount = fare.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            fares.save(new FareObservation(route, now, "ECONOMY", "USD", fare, yieldAmount, routeSeatsRemaining));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "fare-ingestion");
        payload.put("status", "SIMULATION");
        payload.put("timestamp", now.toString());
        payload.put("schedules", scheduleUpdates);
        stream.publish(payload);
    }

    private static class RandomLike {
        private long state;

        RandomLike(long state) {
            this.state = state == 0 ? 1 : state;
        }

        int next(int bound) {
            state = (state * 1103515245L + 12345L) & 0x7fffffffL;
            return (int) (state % bound);
        }
    }
}
