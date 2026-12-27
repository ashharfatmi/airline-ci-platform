package com.airline.ci.repository;

import com.airline.ci.domain.FlightSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;

public interface FlightScheduleRepository extends JpaRepository<FlightSchedule, Long> {
    List<FlightSchedule> findByRouteIdOrderByDepartureUtcAsc(Long routeId);
    List<FlightSchedule> findByRouteIdAndDepartureUtcAfterOrderByDepartureUtcAsc(
            Long routeId, OffsetDateTime now);
    List<FlightSchedule> findByRouteIdAndDepartureUtcAfterAndSeatsAvailableGreaterThanOrderByDepartureUtcAsc(
            Long routeId, OffsetDateTime now, int minSeats);
}
