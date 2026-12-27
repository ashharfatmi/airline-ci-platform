package com.airline.ci.repository;
import com.airline.ci.domain.FareObservation;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
public interface FareObservationRepository extends JpaRepository<FareObservation,Long> {
 Page<FareObservation> findByRouteIdAndObservedAtBetween(Long routeId,OffsetDateTime from,OffsetDateTime to,Pageable pageable);
 Page<FareObservation> findByRouteIdAndObservedAtBetweenAndCabinIgnoreCase(Long routeId,OffsetDateTime from,OffsetDateTime to,String cabin,Pageable pageable);
 Optional<FareObservation> findFirstByRouteIdAndCabinIgnoreCaseOrderByObservedAtDesc(Long routeId,String cabin);
}
