package com.airline.ci.repository;
import com.airline.ci.domain.BenchmarkBaseline;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface BenchmarkBaselineRepository extends JpaRepository<BenchmarkBaseline,Long> {
 Optional<BenchmarkBaseline> findByRouteId(Long routeId);
}
