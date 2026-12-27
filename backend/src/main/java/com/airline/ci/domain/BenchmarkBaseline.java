package com.airline.ci.domain;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="benchmark_baselines")
public class BenchmarkBaseline {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @OneToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="effective_period") private LocalDate effectivePeriod;
    @Column(name="owned_seats_per_period") private int ownedSeats;
    @Column(name="owned_frequency_per_period") private int ownedFrequency;
    @Column(name="source_label") private String sourceLabel;
    public BenchmarkBaseline(){}
    public BenchmarkBaseline(Route r,LocalDate p,int seats,int frequency){
        route=r;effectivePeriod=p;ownedSeats=seats;ownedFrequency=frequency;sourceLabel="CONFIGURED_BENCHMARK";
    }
    public Route getRoute(){return route;} public LocalDate getEffectivePeriod(){return effectivePeriod;}
    public int getOwnedSeats(){return ownedSeats;} public int getOwnedFrequency(){return ownedFrequency;}
    public String getSourceLabel(){return sourceLabel;}
}
