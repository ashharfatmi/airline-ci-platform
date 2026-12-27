package com.airline.ci.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity @Table(name="booking_metrics")
public class BookingMetric {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="route_id") private Route route;
    @Column(name="period_start") private LocalDate periodStart;
    @Column(name="seats_available") private int seatsAvailable;
    @Column(name="passengers_booked") private int passengersBooked;
    private BigDecimal revenue;
    @Column(name="source_label") private String sourceLabel;
    protected BookingMetric() {}
    public Route getRoute(){return route;} public LocalDate getPeriodStart(){return periodStart;}
    public int getSeatsAvailable(){return seatsAvailable;} public int getPassengersBooked(){return passengersBooked;}
    public BigDecimal getRevenue(){return revenue;} public String getSourceLabel(){return sourceLabel;}
}
