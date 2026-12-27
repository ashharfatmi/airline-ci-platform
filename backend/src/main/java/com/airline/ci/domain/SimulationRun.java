package com.airline.ci.domain;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity @Table(name="simulation_runs")
public class SimulationRun {
    @Id private UUID id;
    @ManyToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="started_at") private OffsetDateTime startedAt;
    @Column(name="ended_at") private OffsetDateTime endedAt;
    private String status;
    @Column(name="interval_seconds") private int intervalSeconds;
    @Column(name="generated_count") private int generatedCount;
    @Column(name="observation_limit") private int observationLimit;
    @Column(name="seed_value") private Long seedValue;
    public SimulationRun(){}
    public static SimulationRun start(Route route,int interval,int limit,Long seed){
        SimulationRun r=new SimulationRun(); r.id=UUID.randomUUID(); r.route=route;
        r.startedAt=OffsetDateTime.now(); r.status="RUNNING"; r.intervalSeconds=interval;
        r.observationLimit=limit; r.generatedCount=0;r.seedValue=seed;return r;
    }
    public void increment(){generatedCount++;}
    public void complete(){status="COMPLETED";endedAt=OffsetDateTime.now();}
    public void fail(){status="FAILED";endedAt=OffsetDateTime.now();}
    public UUID getId(){return id;} public Route getRoute(){return route;} public OffsetDateTime getStartedAt(){return startedAt;}
    public OffsetDateTime getEndedAt(){return endedAt;} public String getStatus(){return status;}
    public int getIntervalSeconds(){return intervalSeconds;} public int getGeneratedCount(){return generatedCount;}
    public int getObservationLimit(){return observationLimit;} public Long getSeedValue(){return seedValue;}
}
