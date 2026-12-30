package com.airline.ci.service;

import com.airline.ci.config.GeminiProperties;
import com.airline.ci.domain.*;
import com.airline.ci.dto.Dtos.*;
import com.airline.ci.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AiAnalystGroundingTest {
    @Test
    void blankKeyReturnsDeterministicGroundedFallback() {
        RouteRepository routes = mock(RouteRepository.class);
        BookingMetricRepository metrics = mock(BookingMetricRepository.class);
        FareObservationRepository fares = mock(FareObservationRepository.class);
        FlightScheduleRepository schedules = mock(FlightScheduleRepository.class);
        CompetitorCapacityRepository capacity = mock(CompetitorCapacityRepository.class);
        Route route = mock(Route.class);
        when(routes.findById(7L)).thenReturn(Optional.of(route));
        LocalDate from = LocalDate.of(2026, 1, 11), to = LocalDate.of(2026, 1, 12);
        BookingMetric current = metric(100, 80, "1000");
        BookingMetric previous = metric(100, 50, "500");
        when(metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(7L, from, to)).thenReturn(List.of(current));
        when(metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(7L, LocalDate.of(2026,1,9), LocalDate.of(2026,1,10))).thenReturn(List.of(previous));
        FlightSchedule open1 = schedule(20), open2 = schedule(30);
        CompetitorCapacity currentCapacity = capacity(40), previousCapacity = capacity(30);
        FareObservation currentFare = fare("100"), previousFare = fare("80");
        if(currentFare==null||previousFare==null) throw new IllegalStateException("Fare mocks required");
        List<FareObservation> currentFares = new ArrayList<>();
        currentFares.add(currentFare);
        List<FareObservation> previousFares = new ArrayList<>();
        previousFares.add(previousFare);
        when(schedules.findByRouteIdAndDepartureUtcAfterAndSeatsAvailableGreaterThanOrderByDepartureUtcAsc(eq(7L), any(), eq(0)))
                .thenReturn(List.of(open1, open2));
        when(capacity.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(7L, from, to)).thenReturn(List.of(currentCapacity));
        when(capacity.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(7L, LocalDate.of(2026,1,9), LocalDate.of(2026,1,10))).thenReturn(List.of(previousCapacity));
        when(fares.findByRouteIdAndObservedAtBetween(eq(7L),
                eq(OffsetDateTime.of(LocalDate.of(2026,1,11).atStartOfDay(), ZoneOffset.UTC)),
                eq(OffsetDateTime.of(LocalDate.of(2026,1,13).atStartOfDay(), ZoneOffset.UTC)),
                eq(Pageable.unpaged()))).thenReturn(new org.springframework.data.domain.PageImpl<>(currentFares));
        when(fares.findByRouteIdAndObservedAtBetween(eq(7L),
                eq(OffsetDateTime.of(LocalDate.of(2026,1,9).atStartOfDay(), ZoneOffset.UTC)),
                eq(OffsetDateTime.of(LocalDate.of(2026,1,11).atStartOfDay(), ZoneOffset.UTC)),
                eq(Pageable.unpaged()))).thenReturn(new org.springframework.data.domain.PageImpl<>(previousFares));

        AiAnalystService service = new AiAnalystService(routes, metrics, fares, schedules, capacity,
                RestClient.builder(), new GeminiProperties("", "gemini", 1000));
        AiAnalyzeResponse response = service.analyze(new AiAnalyzeRequest(7L, from, to, "Position"));

        assertThat(response.modelUsed()).isEqualTo("RULE_BASED_FALLBACK");
        assertThat(response.fallbackUsed()).isTrue();
        assertThat(response.groundedMetrics().get("deltas").toString())
                .contains("revenueChangePct=100.00", "loadFactorChangePct=60.00", "avgFareChangePct=25.00");
        assertThat(response.groundedMetrics().get("upcomingOpenSeats")).isEqualTo(50);
        assertThat(response.groundedMetrics().get("competitorCapacity").toString()).contains("currentSeats=40", "previousSeats=30", "seatDelta=10");
        assertThat(response.answer()).contains("Revenue change 100.00%", "upcoming open seats 50", "competitor capacity current 40");
    }

    private BookingMetric metric(int seats, int passengers, String revenue) {
        BookingMetric m = mock(BookingMetric.class);
        when(m.getSeatsAvailable()).thenReturn(seats);
        when(m.getPassengersBooked()).thenReturn(passengers);
        when(m.getRevenue()).thenReturn(new BigDecimal(revenue));
        return m;
    }
    private FlightSchedule schedule(int seats) {
        FlightSchedule s = mock(FlightSchedule.class);
        when(s.getSeatsAvailable()).thenReturn(seats);
        return s;
    }
    private CompetitorCapacity capacity(int seats) {
        CompetitorCapacity c = mock(CompetitorCapacity.class);
        when(c.getSeatsAvailable()).thenReturn(seats);
        return c;
    }
    private FareObservation fare(String averageFare) {
        FareObservation f = mock(FareObservation.class);
        when(f.getAverageFare()).thenReturn(new BigDecimal(averageFare));
        return f;
    }
}
