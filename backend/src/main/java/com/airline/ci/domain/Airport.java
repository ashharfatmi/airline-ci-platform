package com.airline.ci.domain;
import jakarta.persistence.*;

@Entity @Table(name="airports")
public class Airport {
    @Id @Column(length=3) private String iataCode;
    private String name, city, country;
    protected Airport() {}
    public String getIataCode(){return iataCode;} public String getName(){return name;}
    public String getCity(){return city;} public String getCountry(){return country;}
}
