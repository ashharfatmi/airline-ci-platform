package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.dto.Dtos.RunDto;
import com.airline.ci.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class SimulationService {
    private final RouteRepository routes;
    private final SimulationRunRepository runs;
    private final FareObservationRepository fares;
    public SimulationService(RouteRepository routes,SimulationRunRepository runs,FareObservationRepository fares){
        this.routes=routes;this.runs=runs;this.fares=fares;
    }
    @Transactional
    public RunDto start(Map<String,Object> request){
        long routeId;
        int interval;
        int count;
        BigDecimal base;
        Long seed;
        try {
            routeId=((Number)Objects.requireNonNull(request.get("routeId"),"routeId required")).longValue();
            interval=((Number)request.getOrDefault("intervalSeconds",15)).intValue();
            count=((Number)request.getOrDefault("observationCount",12)).intValue();
            base=new BigDecimal(String.valueOf(request.getOrDefault("baseFare",250)));
            seed=request.containsKey("seed")?((Number)request.get("seed")).longValue():null;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid simulation parameters");
        }
        String cabin=String.valueOf(request.getOrDefault("cabin","ECONOMY")).toUpperCase();
        String currency=String.valueOf(request.getOrDefault("currency","USD")).toUpperCase();
        if(interval<1||interval>3600||count<1||count>100||base.signum()<0||
           !Set.of("ECONOMY","PREMIUM_ECONOMY","BUSINESS","FIRST").contains(cabin)||currency.length()!=3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid simulation parameters");
        Route route=routes.findById(routeId).orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid route"));
        if(!route.isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Route is not active");
        SimulationRun run=SimulationRun.start(route,interval,count,seed);
        runs.save(java.util.Objects.requireNonNull(run));
        Random random=seed==null?new Random():new Random(seed);
        for(int i=0;i<count;i++){
            BigDecimal variation=BigDecimal.valueOf((random.nextGaussian()*20)).setScale(2,RoundingMode.HALF_UP);
            BigDecimal fare=base.add(variation).max(BigDecimal.ZERO);
            BigDecimal yield=fare.divide(BigDecimal.valueOf(12),2,RoundingMode.HALF_UP);
            fares.save(new FareObservation(route,OffsetDateTime.now().minusSeconds((long)interval*(count-i-1)),cabin,currency,fare,yield,Math.max(0,180-i*5)));
            run.increment();
        }
        run.complete();runs.save(run);
        return toDto(run);
    }
    public RunDto get(@NonNull UUID id){return runs.findById(id).map(this::toDto).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Run not found")); }
    private RunDto toDto(SimulationRun r){return new RunDto(r.getId(),r.getRoute().getId(),r.getStatus(),r.getStartedAt(),r.getEndedAt(),r.getIntervalSeconds(),r.getGeneratedCount(),r.getObservationLimit());}
}
