package com.airline.ci.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity @Table(name="simulation_configs")
public class SimulationConfig {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="interval_seconds") private int intervalSeconds;
    private String cabin,currency;
    @Column(name="base_fare") private BigDecimal baseFare;
    @Column(name="fare_variance") private BigDecimal fareVariance;
    private boolean enabled;
    @Column(name="seed_value") private Long seedValue;
    protected SimulationConfig(){}
    public SimulationConfig(Route route,int interval,String cabin,BigDecimal base,BigDecimal variance,String currency,boolean enabled,Long seed){
        this.route=route;intervalSeconds=interval;this.cabin=cabin;baseFare=base;fareVariance=variance;
        this.currency=currency;this.enabled=enabled;this.seedValue=seed;
    }
    public Long getId(){return id;} public Route getRoute(){return route;}
    public int getIntervalSeconds(){return intervalSeconds;} public String getCabin(){return cabin;}
    public String getCurrency(){return currency;} public BigDecimal getBaseFare(){return baseFare;}
    public BigDecimal getFareVariance(){return fareVariance;} public boolean isEnabled(){return enabled;}
    public Long getSeedValue(){return seedValue;}
}
