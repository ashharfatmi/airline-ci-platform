package com.airline.ci.dto;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public class Dtos {
    public record AiAnalyzeRequest(Long routeId, LocalDate from, LocalDate to, String prompt){}
    public record AiAnalyzeResponse(String answer, Map<String,Object> groundedMetrics, String modelUsed, boolean fallbackUsed){}
    public record FlightScheduleDto(Long id,Long routeId,String flightNumber,OffsetDateTime departureUtc,
                                    OffsetDateTime arrivalUtc,long durationMinutes,int seatsAvailable,String inventoryStatus){}
    public record RouteDto(Long id,String origin,String destination,boolean active){}
    public record AnalyticsSummary(int seats,int passengers,BigDecimal loadFactor,BigDecimal revenue,BigDecimal yieldAmount){}
    public record LoadFactorRow(LocalDate periodStart,int seats,int passengers,BigDecimal loadFactor,BigDecimal revenue){}
    public record YieldRow(LocalDate periodStart,BigDecimal revenue,BigDecimal passengers,BigDecimal yieldAmount){}
    public record FareDto(Long id,OffsetDateTime observedAt,String cabin,String currency,BigDecimal averageFare,
                          BigDecimal yieldAmount,int seatsRemaining,String source){}
    public record RunDto(UUID id,Long routeId,String status,OffsetDateTime startedAt,OffsetDateTime endedAt,
                         int intervalSeconds,int generatedCount,int observationLimit){}
    public record CompetitorCapacityDto(LocalDate period,String airlineCode,String airlineName,int frequency,
                                        int seats,String source,BigDecimal seatShare){}
    public record CapacityResponse(List<CompetitorCapacityDto> rows,Map<LocalDate,BigDecimal> sourceShares){}
}
