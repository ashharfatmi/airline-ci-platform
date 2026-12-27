package com.airline.ci.domain;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="competitor_capacity")
public class CompetitorCapacity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="competitor_airline_id") private Competitor competitor;
    @ManyToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="period_start") private LocalDate periodStart;
    private int frequency;
    @Column(name="seats_available") private int seatsAvailable;
    @Column(name="source_label") private String sourceLabel;
    public CompetitorCapacity(){}
    public CompetitorCapacity(Competitor c,Route r,LocalDate p,int f,int s){
        competitor=c;route=r;periodStart=p;frequency=f;seatsAvailable=s;sourceLabel="CONFIGURED_BENCHMARK";
    }
    public Competitor getCompetitor(){return competitor;} public Route getRoute(){return route;}
    public LocalDate getPeriodStart(){return periodStart;} public int getFrequency(){return frequency;}
    public int getSeatsAvailable(){return seatsAvailable;} public String getSourceLabel(){return sourceLabel;}
}
