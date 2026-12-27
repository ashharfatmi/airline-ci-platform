package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.repository.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.*;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class IngestionService {
    private final RouteRepository routes;
    private final BookingMetricRepository metrics;
    private final FareObservationRepository fares;
    private final StreamService stream;
    private final AtomicBoolean enabled = new AtomicBoolean(true);

    public IngestionService(RouteRepository routes, BookingMetricRepository metrics,
                            FareObservationRepository fares, StreamService stream) {
        this.routes=routes; this.metrics=metrics; this.fares=fares; this.stream=stream;
    }
    public boolean isEnabled(){return enabled.get();}
    public void setEnabled(boolean value){enabled.set(value);}

    @Scheduled(fixedRate=15000)
    @Transactional
    public void ingest() {
        if (!enabled.get()) return;
        OffsetDateTime now=OffsetDateTime.now();
        for (Route route : routes.findAll()) {
            if (!route.isActive()) continue;
            RandomLike random = new RandomLike(route.getId() ^ now.toEpochSecond());
            BigDecimal fare=BigDecimal.valueOf(220+random.next(160)).setScale(2,RoundingMode.HALF_UP);
            BigDecimal yieldAmount=fare.divide(BigDecimal.valueOf(12),2,RoundingMode.HALF_UP);
            fares.save(new FareObservation(route,now,"ECONOMY","USD",fare,yieldAmount, random.next(80)));
        }
        stream.publish(Map.of("type","fare-ingestion","status","SIMULATION","timestamp",now.toString()));
    }
    private static class RandomLike {
        private long state;
        RandomLike(long state){this.state=state==0?1:state;}
        int next(int bound){state=(state*1103515245L+12345L)&0x7fffffffL;return (int)(state%bound);}
    }
}
