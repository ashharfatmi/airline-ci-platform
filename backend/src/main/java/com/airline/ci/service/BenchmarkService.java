package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.dto.Dtos.*;
import com.airline.ci.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.LocalDate;
import java.util.*;

@Service
public class BenchmarkService {
    private final RouteRepository routes;
    private final CompetitorRepository competitors;
    private final CompetitorCapacityRepository capacity;
    private final BenchmarkBaselineRepository baselines;
    public BenchmarkService(RouteRepository routes,CompetitorRepository competitors,CompetitorCapacityRepository capacity,BenchmarkBaselineRepository baselines){
        this.routes=routes;this.competitors=competitors;this.capacity=capacity;this.baselines=baselines;
    }
    public Map<String,Object> list(long routeId,LocalDate from,LocalDate to){
        routes.findById(routeId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Route not found"));
        if(to.isBefore(from)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid date range");
        List<CompetitorCapacity> records=capacity.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId,from,to);
        List<CompetitorCapacityDto> rows=new ArrayList<>();
        Map<LocalDate,Integer> totals=new LinkedHashMap<>();
        for(CompetitorCapacity c:records) totals.merge(c.getPeriodStart(),c.getSeatsAvailable(),
                (left,right)->{
                    if(left==null||right==null) throw new IllegalStateException("Null capacity total");
                    return left+right;
                });
        baselines.findByRouteId(routeId).ifPresent(b->totals.merge(b.getEffectivePeriod(),b.getOwnedSeats(),
                (left,right)->{
                    if(left==null||right==null) throw new IllegalStateException("Null capacity total");
                    return left+right;
                }));
        for(CompetitorCapacity c:records){
            int total=totals.getOrDefault(c.getPeriodStart(),0);
            BigDecimal share=total>0?BigDecimal.valueOf(c.getSeatsAvailable()).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP):BigDecimal.ZERO;
            rows.add(new CompetitorCapacityDto(c.getPeriodStart(),c.getCompetitor().getAirlineCode(),c.getCompetitor().getName(),c.getFrequency(),c.getSeatsAvailable(),c.getSourceLabel(),share));
        }
        baselines.findByRouteId(routeId).ifPresent(b->{
            if(!b.getEffectivePeriod().isBefore(from)&&!b.getEffectivePeriod().isAfter(to)){
                int total=totals.getOrDefault(b.getEffectivePeriod(),0);
                BigDecimal share=total>0?BigDecimal.valueOf(b.getOwnedSeats()).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP):BigDecimal.ZERO;
                rows.add(new CompetitorCapacityDto(b.getEffectivePeriod(),"OWNED","Owned Airline",b.getOwnedFrequency(),b.getOwnedSeats(),b.getSourceLabel(),share));
            }
        });
        return Map.of("rows",rows,"label","CONFIGURED_BENCHMARK - configured benchmark data");
    }
    @Transactional
    public void replaceCapacity(long routeId,Map<String,Object> body){
        Route route=routes.findById(routeId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid route"));
        LocalDate period;
        int frequency;
        int seats;
        String code;
        try {
            code=String.valueOf(body.get("airlineCode")).toUpperCase();
            period=LocalDate.parse(String.valueOf(body.get("period")));
            frequency=((Number)body.get("frequency")).intValue();
            seats=((Number)body.get("seatsAvailable")).intValue();
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid capacity");
        }
        Competitor competitor=competitors.findByAirlineCodeIgnoreCase(code).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid airline"));
        if(frequency<0||seats<0||!competitor.isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid capacity");
        capacity.findByCompetitorIdAndRouteIdAndPeriodStart(competitor.getId(),routeId,period).ifPresent(capacity::delete);
        capacity.save(new CompetitorCapacity(competitor,route,period,frequency,seats));
    }
    @Transactional
    public void replaceBaseline(long routeId,Map<String,Object> body){
        Route route=routes.findById(routeId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid route"));
        LocalDate effective;
        int seats;
        int frequency;
        try {
            effective=LocalDate.parse(String.valueOf(body.get("effectivePeriod")));
            seats=((Number)body.get("ownedSeatsPerPeriod")).intValue();
            frequency=((Number)body.get("ownedFrequencyPerPeriod")).intValue();
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid baseline");
        }
        if(seats<0||frequency<0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid baseline");
        baselines.findByRouteId(routeId).ifPresent(baselines::delete);
        baselines.save(new BenchmarkBaseline(route,effective,seats,frequency));
    }
}
