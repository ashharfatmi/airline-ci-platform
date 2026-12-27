package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.repository.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AnalyticsCalculationTest {
    @Test
    void loadFactorUsesSummedSeatsAndPassengers(){
        RouteRepository routes=mock(RouteRepository.class);
        BookingMetricRepository metrics=mock(BookingMetricRepository.class);
        FareObservationRepository fares=mock(FareObservationRepository.class);
        Route route=mock(Route.class);
        when(route.getId()).thenReturn(1L);
        when(routes.findById(1L)).thenReturn(java.util.Optional.of(route));
        BookingMetric a=mock(BookingMetric.class), b=mock(BookingMetric.class);
        when(a.getSeatsAvailable()).thenReturn(100); when(a.getPassengersBooked()).thenReturn(80);
        when(a.getPeriodStart()).thenReturn(LocalDate.of(2026,1,1)); when(a.getRevenue()).thenReturn(BigDecimal.valueOf(1000));
        when(b.getSeatsAvailable()).thenReturn(100); when(b.getPassengersBooked()).thenReturn(50);
        when(b.getPeriodStart()).thenReturn(LocalDate.of(2026,1,2)); when(b.getRevenue()).thenReturn(BigDecimal.valueOf(500));
        when(metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(1L,LocalDate.of(2026,1,1),LocalDate.of(2026,1,2))).thenReturn(List.of(a,b));
        AnalyticsService service=new AnalyticsService(routes,metrics,fares);
        Map<String,Object> result=service.loadFactor(1L,LocalDate.of(2026,1,1),LocalDate.of(2026,1,2));
        com.airline.ci.dto.Dtos.AnalyticsSummary summary=(com.airline.ci.dto.Dtos.AnalyticsSummary)result.get("summary");
        assertThat(summary.loadFactor()).isEqualByComparingTo("65.00");
    }
}
