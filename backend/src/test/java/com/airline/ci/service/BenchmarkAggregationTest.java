package com.airline.ci.service;

import com.airline.ci.domain.*;
import com.airline.ci.repository.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class BenchmarkAggregationTest {
    @Test
    void addsOwnedAndCompetitorCapacityWithShare(){
        RouteRepository routes=mock(RouteRepository.class);
        CompetitorRepository competitors=mock(CompetitorRepository.class);
        CompetitorCapacityRepository capacity=mock(CompetitorCapacityRepository.class);
        BenchmarkBaselineRepository baselines=mock(BenchmarkBaselineRepository.class);
        Route route=mock(Route.class); when(route.getId()).thenReturn(1L);
        when(routes.findById(1L)).thenReturn(Optional.of(route));
        Competitor airline=mock(Competitor.class); when(airline.getAirlineCode()).thenReturn("AA"); when(airline.getName()).thenReturn("American");
        CompetitorCapacity record=mock(CompetitorCapacity.class);
        LocalDate period=LocalDate.of(2026,1,1);
        when(record.getPeriodStart()).thenReturn(period); when(record.getSeatsAvailable()).thenReturn(100);
        when(record.getFrequency()).thenReturn(1); when(record.getCompetitor()).thenReturn(airline); when(record.getSourceLabel()).thenReturn("CONFIGURED_BENCHMARK");
        when(capacity.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(1L,period,period)).thenReturn(List.of(record));
        when(baselines.findByRouteId(1L)).thenReturn(Optional.empty());
        BenchmarkService service=new BenchmarkService(routes,competitors,capacity,baselines);
        Map<String,Object> result=service.list(1L,period,period);
        Object rowsValue=result.get("rows");
        assertThat(rowsValue).isInstanceOf(List.class);
        List<?> rows=(List<?>)rowsValue;
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0)).isInstanceOf(com.airline.ci.dto.Dtos.CompetitorCapacityDto.class);
        com.airline.ci.dto.Dtos.CompetitorCapacityDto row=(com.airline.ci.dto.Dtos.CompetitorCapacityDto)rows.get(0);
        assertThat(row.seatShare()).isEqualByComparingTo("100");
    }
}
