package com.airline.ci.repository;
import com.airline.ci.domain.SimulationRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface SimulationRunRepository extends JpaRepository<SimulationRun,UUID> {}
