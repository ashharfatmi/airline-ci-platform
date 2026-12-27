package com.airline.ci.repository;
import com.airline.ci.domain.Route;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RouteRepository extends JpaRepository<Route,Long> { Page<Route> findByActiveTrue(Pageable pageable); }
