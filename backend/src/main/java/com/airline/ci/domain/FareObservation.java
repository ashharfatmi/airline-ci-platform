package com.airline.ci.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity @Table(name="fare_observations")
public class FareObservation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="observed_at") private OffsetDateTime observedAt;
    private String cabin,currency;
    @Column(name="average_fare") private BigDecimal averageFare;
    @Column(name="yield_amount") private BigDecimal yieldAmount;
    @Column(name="seats_remaining") private int seatsRemaining;
    @Column(name="source_label") private String sourceLabel;
    protected FareObservation(){}
    public FareObservation(Route route,OffsetDateTime observedAt,String cabin,String currency,
                           BigDecimal averageFare,BigDecimal yieldAmount,int seatsRemaining){
        this.route=route; this.observedAt=observedAt; this.cabin=cabin; this.currency=currency;
        this.averageFare=averageFare; this.yieldAmount=yieldAmount; this.seatsRemaining=seatsRemaining;
        this.sourceLabel="SIMULATION";
    }
    public Long getId(){return id;} public Route getRoute(){return route;} public OffsetDateTime getObservedAt(){return observedAt;}
    public String getCabin(){return cabin;} public String getCurrency(){return currency;}
    public BigDecimal getAverageFare(){return averageFare;} public BigDecimal getYieldAmount(){return yieldAmount;}
    public int getSeatsRemaining(){return seatsRemaining;} public String getSourceLabel(){return sourceLabel;}
}
