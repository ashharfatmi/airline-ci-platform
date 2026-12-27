package com.airline.ci.domain;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity @Table(name="competitor_airlines")
public class Competitor {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="airline_code") private String airlineCode;
    private String name; private boolean active;
    public Competitor(){}
    public Long getId(){return id;} public String getAirlineCode(){return airlineCode;}
    public String getName(){return name;} public boolean isActive(){return active;}
}
