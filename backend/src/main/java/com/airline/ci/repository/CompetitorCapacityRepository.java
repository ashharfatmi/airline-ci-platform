package com.airline.ci.repository;
import com.airline.ci.domain.CompetitorCapacity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;
public interface CompetitorCapacityRepository extends JpaRepository<CompetitorCapacity,Long> {
 @EntityGraph(attributePaths={"competitor"})
 Optional<CompetitorCapacity> findByCompetitorIdAndRouteIdAndPeriodStart(Long competitorId,Long routeId,LocalDate period);
 @EntityGraph(attributePaths={"competitor"})
 List<CompetitorCapacity> findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(Long routeId,LocalDate from,LocalDate to);
}
