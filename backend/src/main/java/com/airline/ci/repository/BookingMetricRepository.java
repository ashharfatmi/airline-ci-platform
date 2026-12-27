package com.airline.ci.repository;
import com.airline.ci.domain.BookingMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface BookingMetricRepository extends JpaRepository<BookingMetric,Long> {
 List<BookingMetric> findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(Long routeId,LocalDate from,LocalDate to);
}
