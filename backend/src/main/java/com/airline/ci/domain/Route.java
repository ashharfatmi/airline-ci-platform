package com.airline.ci.domain;
import jakarta.persistence.*;

@Entity @Table(name="routes")
public class Route {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="origin_iata") private String originIata;
    @Column(name="destination_iata") private String destinationIata;
    private boolean active;
    protected Route() {}
    public Long getId(){return id;} public String getOriginIata(){return originIata;}
    public String getDestinationIata(){return destinationIata;} public boolean isActive(){return active;}
}
