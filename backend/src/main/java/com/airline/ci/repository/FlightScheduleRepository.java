package com.airline.ci.repository;

import com.airline.ci.domain.FlightSchedule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;

public interface FlightScheduleRepository extends JpaRepository<FlightSchedule, Long> {
    @EntityGraph(attributePaths={"route"})
    List<FlightSchedule> findByRouteIdOrderByDepartureUtcAsc(Long routeId);
    @EntityGraph(attributePaths={"route"})
    List<FlightSchedule> findByRouteIdAndDepartureUtcAfterOrderByDepartureUtcAsc(
            Long routeId, OffsetDateTime now);
    @EntityGraph(attributePaths={"route"})
    List<FlightSchedule> findByRouteIdAndDepartureUtcAfterAndSeatsAvailableGreaterThanOrderByDepartureUtcAsc(
            Long routeId, OffsetDateTime now, int minSeats);
}
