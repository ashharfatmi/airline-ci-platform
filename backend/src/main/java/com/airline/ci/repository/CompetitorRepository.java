package com.airline.ci.repository;
import com.airline.ci.domain.Competitor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface CompetitorRepository extends JpaRepository<Competitor,Long> {
 Optional<Competitor> findByAirlineCodeIgnoreCase(String code);
}
