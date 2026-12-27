package com.airline.ci.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "flight_schedules")
public class FlightSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "route_id")
    private Route route;

    @Column(name = "flight_number")
    private String flightNumber;

    @Column(name = "departure_utc")
    private OffsetDateTime departureUtc;

    @Column(name = "arrival_utc")
    private OffsetDateTime arrivalUtc;

    @Column(name = "seats_available")
    private int seatsAvailable;

    protected FlightSchedule() {}

    public Long getId() { return id; }
    public Route getRoute() { return route; }
    public String getFlightNumber() { return flightNumber; }
    public OffsetDateTime getDepartureUtc() { return departureUtc; }
    public OffsetDateTime getArrivalUtc() { return arrivalUtc; }
    public int getSeatsAvailable() { return seatsAvailable; }

    public void decrementSeats(int seats) {
        if (seats < 0) {
            throw new IllegalArgumentException("Seat decrement cannot be negative");
        }
        this.seatsAvailable = Math.max(0, this.seatsAvailable - seats);
    }

    public void resetSeats(int seats) {
        if (seats < 45 || seats > 65) {
            throw new IllegalArgumentException("Restocked seats must be between 45 and 65");
        }
        this.seatsAvailable = seats;
    }
}
