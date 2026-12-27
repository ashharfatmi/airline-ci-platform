package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.dto.Dtos.*;
import com.airline.ci.repository.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.*;
import java.util.*;

@Service
public class AnalyticsService {
    private final RouteRepository routes;
    private final BookingMetricRepository metrics;
    private final FareObservationRepository fares;

    public AnalyticsService(RouteRepository routes, BookingMetricRepository metrics, FareObservationRepository fares){
        this.routes=routes;this.metrics=metrics;this.fares=fares;
    }
    public Page<RouteDto> routes(boolean activeOnly,Pageable pageable){
        Page<Route> page=activeOnly?routes.findByActiveTrue(pageable):routes.findAll(pageable);
        return page.map(r->new RouteDto(r.getId(),r.getOriginIata(),r.getDestinationIata(),r.isActive()));
    }
    public Route requireRoute(long id){
        return routes.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Route not found"));
    }
    public Map<String,Object> loadFactor(long routeId,LocalDate from,LocalDate to){
        validateRange(from,to); requireRoute(routeId);
        List<BookingMetric> rows=metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId,from,to);
        int seats=rows.stream().mapToInt(BookingMetric::getSeatsAvailable).sum();
        int passengers=rows.stream().mapToInt(BookingMetric::getPassengersBooked).sum();
        BigDecimal revenue=rows.stream().map(BookingMetric::getRevenue).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal lf=seats>0?BigDecimal.valueOf(passengers).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(seats),2,RoundingMode.HALF_UP):null;
        BigDecimal yieldAmt=passengers>0?revenue.divide(BigDecimal.valueOf(passengers),2,RoundingMode.HALF_UP):null;
        List<LoadFactorRow> data=rows.stream().map(m->new LoadFactorRow(m.getPeriodStart(),m.getSeatsAvailable(),m.getPassengersBooked(),
                m.getSeatsAvailable()>0?BigDecimal.valueOf(m.getPassengersBooked()).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(m.getSeatsAvailable()),2,RoundingMode.HALF_UP):null,m.getRevenue())).toList();
        return Map.of("summary",new AnalyticsSummary(seats,passengers,lf,revenue,yieldAmt),"rows",data);
    }
    public Map<String,Object> yield(long routeId,LocalDate from,LocalDate to){
        validateRange(from,to); requireRoute(routeId);
        List<BookingMetric> rows=metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId,from,to);
        List<YieldRow> data=rows.stream().map(m->{
            BigDecimal passengers=BigDecimal.valueOf(m.getPassengersBooked());
            BigDecimal y=m.getPassengersBooked()>0?m.getRevenue().divide(passengers,2,RoundingMode.HALF_UP):null;
            return new YieldRow(m.getPeriodStart(),m.getRevenue(),passengers,y);
        }).toList();
        return Map.of("rows",data,"calculation","Revenue per passenger (SIMULATION/SEED where source label indicates)");
    }
    public Page<FareDto> fares(long routeId,OffsetDateTime from,OffsetDateTime to,String cabin,Pageable pageable){
        requireRoute(routeId);
        if(to.isBefore(from)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid date range");
        Page<FareObservation> page=(cabin==null||cabin.isBlank())
                ?fares.findByRouteIdAndObservedAtBetween(routeId,from,to,pageable)
                :fares.findByRouteIdAndObservedAtBetweenAndCabinIgnoreCase(routeId,from,to,cabin,pageable);
        return page.map(f->new FareDto(f.getId(),f.getObservedAt(),f.getCabin(),f.getCurrency(),f.getAverageFare(),f.getYieldAmount(),f.getSeatsRemaining(),f.getSourceLabel()));
    }
    public Map<String,Object> latestFare(long routeId,String cabin){
        requireRoute(routeId);
        return fares.findFirstByRouteIdAndCabinIgnoreCaseOrderByObservedAtDesc(routeId,cabin==null?"ECONOMY":cabin)
                .map(f->Map.<String,Object>of("observation",new FareDto(f.getId(),f.getObservedAt(),f.getCabin(),f.getCurrency(),f.getAverageFare(),f.getYieldAmount(),f.getSeatsRemaining(),f.getSourceLabel()),"label","SIMULATION - Not real market data"))
                .orElseGet(()->Map.of("observation",Collections.emptyMap(),"label","SIMULATION - Not real market data"));
    }
    private void validateRange(LocalDate from,LocalDate to){
        if(from==null||to==null||to.isBefore(from)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid date range");
    }
}
