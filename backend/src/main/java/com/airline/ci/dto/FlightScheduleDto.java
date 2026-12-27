package com.airline.ci.dto;

import java.time.OffsetDateTime;

public record FlightScheduleDto(
        Long id,
        Long routeId,
        String flightNumber,
        OffsetDateTime departureUtc,
        OffsetDateTime arrivalUtc,
        long durationMinutes,
        int seatsAvailable,
        String inventoryStatus
) {}
