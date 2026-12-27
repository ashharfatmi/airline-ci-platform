package com.airline.ci.repository;
import com.airline.ci.domain.CompetitorCapacity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.*;
public interface CompetitorCapacityRepository extends JpaRepository<CompetitorCapacity,Long> {
 Optional<CompetitorCapacity> findByCompetitorIdAndRouteIdAndPeriodStart(Long competitorId,Long routeId,LocalDate period);
 List<CompetitorCapacity> findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(Long routeId,LocalDate from,LocalDate to);
}
