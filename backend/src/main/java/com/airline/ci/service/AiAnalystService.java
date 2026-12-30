package com.airline.ci.service;

import com.airline.ci.config.GeminiProperties;
import com.airline.ci.domain.*;
import com.airline.ci.dto.Dtos.*;
import com.airline.ci.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AiAnalystService {
    private static final Logger log = LoggerFactory.getLogger(AiAnalystService.class);
    private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={apiKey}";

    private final RouteRepository routes;
    private final BookingMetricRepository metrics;
    private final FareObservationRepository fares;
    private final FlightScheduleRepository schedules;
    private final CompetitorCapacityRepository capacity;
    private final RestClient restClient;
    private final GeminiProperties gemini;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiAnalystService(RouteRepository routes, BookingMetricRepository metrics, FareObservationRepository fares,
            FlightScheduleRepository schedules, CompetitorCapacityRepository capacity,
            RestClient.Builder restClientBuilder, GeminiProperties gemini) {
        this.routes = routes;
        this.metrics = metrics;
        this.fares = fares;
        this.schedules = schedules;
        this.capacity = capacity;
        this.gemini = gemini;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Objects.requireNonNull(Duration.ofMillis(gemini.timeoutMs())));
        factory.setReadTimeout(Objects.requireNonNull(Duration.ofMillis(gemini.timeoutMs())));
        this.restClient = restClientBuilder.requestFactory(factory).build();
    }

    @Cacheable(cacheNames="aiInsights",
            key="#request.routeId() + ':' + #request.from() + ':' + #request.to() + ':' + (#request.prompt() == null ? '' : #request.prompt().trim())",
            condition="#request != null", unless="#result.fallbackUsed()")
    public AiAnalyzeResponse analyze(AiAnalyzeRequest request) {
        if (request == null || request.routeId() == null || request.from() == null || request.to() == null
                || request.to().isBefore(request.from())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "routeId, from and to are required and from must precede to");
        }
        routes.findById(Objects.requireNonNull(request.routeId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found"));

        Map<String, Object> grounding = grounding(request.routeId(), request.from(), request.to());
        String prompt = request.prompt() == null || request.prompt().isBlank()
                ? "Summarize the route's revenue, booking, inventory and competitor position."
                : request.prompt().trim();

        if (gemini.apiKey() == null || gemini.apiKey().isBlank()) {
            log.warn("GEMINI_API_KEY is missing or blank; using deterministic fallback");
            return new AiAnalyzeResponse(fallback(prompt, grounding), grounding, "RULE_BASED_FALLBACK", true);
        }
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String text = callGemini(prompt, grounding);
                return new AiAnalyzeResponse(text, grounding, gemini.model(), false);
            } catch (org.springframework.web.client.HttpServerErrorException.ServiceUnavailable
                    | org.springframework.web.client.HttpClientErrorException.TooManyRequests transientEx) {
                log.warn("Gemini transient error on attempt {}/2 ({}): {}", attempt, gemini.model(),
                        transientEx.getMessage());
                if (attempt < 2) {
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            } catch (RuntimeException e) {
                log.error("Gemini API call failed for model {}: {}", gemini.model(), e.getMessage(), e);
                break;
            }
        }
        return new AiAnalyzeResponse(fallback(prompt, grounding), grounding, "RULE_BASED_FALLBACK", true);
    }

    Map<String, Object> grounding(long routeId, LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(days - 1);
        List<BookingMetric> current = metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId, from, to);
        List<BookingMetric> previous = metrics.findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId,
                previousFrom, previousTo);
        Map<String, Object> currentTotals = totals(current);
        Map<String, Object> previousTotals = totals(previous);
        currentTotals.put("avgFare", averageFare(routeId, from, to));
        previousTotals.put("avgFare", averageFare(routeId, previousFrom, previousTo));
        Map<String, Object> deltas = deltas(currentTotals, previousTotals);

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<FlightSchedule> open = schedules
                .findByRouteIdAndDepartureUtcAfterAndSeatsAvailableGreaterThanOrderByDepartureUtcAsc(
                        routeId, now, 0);
        int upcomingOpenSeats = open.stream()
                .mapToInt(row -> Objects.requireNonNull(row).getSeatsAvailable()).sum();
        int upcomingOpenFlights = open.size();

        List<CompetitorCapacity> currentCapacity = capacity
                .findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId, from, to);
        List<CompetitorCapacity> previousCapacity = capacity
                .findByRouteIdAndPeriodStartBetweenOrderByPeriodStart(routeId, previousFrom, previousTo);

        int currentCompetitorSeats = currentCapacity.stream()
                .mapToInt(row -> Objects.requireNonNull(row).getSeatsAvailable()).sum();
        int previousCompetitorSeats = previousCapacity.stream()
                .mapToInt(row -> Objects.requireNonNull(row).getSeatsAvailable()).sum();

        Map<String, Integer> byCarrier = new LinkedHashMap<>();
        for (CompetitorCapacity row : currentCapacity) {
            String carrierName = (row.getCompetitor() != null && row.getCompetitor().getName() != null)
                    ? row.getCompetitor().getName()
                    : "Competitor";
            byCarrier.merge(carrierName, row.getSeatsAvailable(), (left, right) -> {
                if (left == null || right == null) {
                    throw new IllegalStateException("Null carrier capacity total");
                }
                return left + right;
            });
        }

        int ownCurrentSeats = (int) currentTotals.get("seats");
        int totalCorridorSeats = ownCurrentSeats + currentCompetitorSeats;
        BigDecimal ownCapacitySharePct = totalCorridorSeats == 0
                ? BigDecimal.ZERO
                : decimal(ownCurrentSeats * 100.0 / totalCorridorSeats);

        Map<String, Object> competitorMap = new LinkedHashMap<>();
        competitorMap.put("currentSeats", currentCompetitorSeats);
        competitorMap.put("previousSeats", previousCompetitorSeats);
        competitorMap.put("seatDelta", currentCompetitorSeats - previousCompetitorSeats);
        competitorMap.put("totalCorridorSeats", totalCorridorSeats);
        competitorMap.put("ownCapacitySharePct", ownCapacitySharePct);
        competitorMap.put("byCarrier", byCarrier);

        Map<String, Object> g = new LinkedHashMap<>();
        g.put("routeId", routeId);
        g.put("currentPeriod", Map.of("from", from.toString(), "to", to.toString()));
        g.put("previousPeriod", Map.of("from", previousFrom.toString(), "to", previousTo.toString()));
        g.put("current", currentTotals);
        g.put("previous", previousTotals);
        g.put("deltas", deltas);
        g.put("upcomingOpenSeats", upcomingOpenSeats);
        g.put("upcomingOpenFlights", upcomingOpenFlights);
        g.put("competitorCapacity", competitorMap);
        return g;
    }

    private Map<String, Object> totals(List<BookingMetric> rows) {
        int seats = rows.stream().mapToInt(row -> Objects.requireNonNull(row).getSeatsAvailable()).sum();
        int passengers = rows.stream().mapToInt(row -> Objects.requireNonNull(row).getPassengersBooked()).sum();
        BigDecimal revenue = rows.stream().map(row -> Objects.requireNonNull(row).getRevenue())
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO,
                        (left, right) -> Objects.requireNonNull(left).add(Objects.requireNonNull(right)));
        BigDecimal loadFactor = seats == 0 ? null : decimal(passengers * 100.0 / seats);
        BigDecimal yield = passengers == 0 ? null
                : revenue.divide(BigDecimal.valueOf(passengers), 2, RoundingMode.HALF_UP);
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("seats", seats);
        totals.put("passengers", passengers);
        totals.put("revenue", revenue.setScale(2, RoundingMode.HALF_UP));
        totals.put("loadFactor", loadFactor == null ? "null" : loadFactor);
        totals.put("yield", yield == null ? "null" : yield);
        return totals;
    }

    private Object averageFare(long routeId, LocalDate from, LocalDate to) {
        OffsetDateTime start = OffsetDateTime.of(from.atStartOfDay(), ZoneOffset.UTC);
        OffsetDateTime end = OffsetDateTime.of(to.plusDays(1).atStartOfDay(), ZoneOffset.UTC);
        List<FareObservation> rows = fares.findByRouteIdAndObservedAtBetween(
                routeId, start, end, Pageable.unpaged()).getContent();
        if (rows.isEmpty())
            return "null";
        List<BigDecimal> fareValues = rows.stream().map(row -> Objects.requireNonNull(row).getAverageFare())
                .filter(Objects::nonNull).toList();
        if (fareValues.isEmpty())
            return "null";
        return fareValues.stream().reduce(BigDecimal.ZERO,
                (left, right) -> Objects.requireNonNull(left).add(Objects.requireNonNull(right)))
                .divide(BigDecimal.valueOf(fareValues.size()), 2, RoundingMode.HALF_UP);
    }

    private Map<String, Object> deltas(Map<String, Object> current, Map<String, Object> previous) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("seats", ((int) current.get("seats")) - ((int) previous.get("seats")));
        d.put("passengers", ((int) current.get("passengers")) - ((int) previous.get("passengers")));
        d.put("revenue", ((BigDecimal) current.get("revenue")).subtract((BigDecimal) previous.get("revenue"))
                .setScale(2, RoundingMode.HALF_UP));
        d.put("loadFactor", deltaDecimal(current.get("loadFactor"), previous.get("loadFactor")));
        d.put("yield", deltaDecimal(current.get("yield"), previous.get("yield")));
        d.put("revenueChangePct", changePct(current.get("revenue"), previous.get("revenue")));
        d.put("loadFactorChangePct", changePct(current.get("loadFactor"), previous.get("loadFactor")));
        d.put("avgFareChangePct", changePct(current.get("avgFare"), previous.get("avgFare")));
        return d;
    }

    private Object deltaDecimal(Object current, Object previous) {
        if (current instanceof BigDecimal c && previous instanceof BigDecimal p)
            return c.subtract(p).setScale(2, RoundingMode.HALF_UP);
        return "null";
    }

    private Object changePct(Object current, Object previous) {
        if (current instanceof BigDecimal c && previous instanceof BigDecimal p && p.compareTo(BigDecimal.ZERO) != 0) {
            return c.subtract(p).multiply(BigDecimal.valueOf(100))
                    .divide(p, 2, RoundingMode.HALF_UP);
        }
        return "null";
    }

    private BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private String callGemini(String prompt, Map<String, Object> grounding) {
        String groundedJson;
        try {
            groundedJson = objectMapper.writeValueAsString(grounding);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize grounded metrics to JSON", e);
        }

        Map<String, Object> request = Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text",
                        "You are an airline revenue analyst. Answer ONLY using the provided groundedMetrics JSON. "
                                + "Do not invent facts, estimates, external market data, or unsupported conclusions. "
                                + "When comparing against competitors, analyze own seat capacity, ownCapacitySharePct, "
                                + "totalCorridorSeats, seatDelta, and the per-airline breakdown in competitorCapacity.byCarrier "
                                + "(noting if competitor load factor or revenue is not tracked). "
                                + "Structure the response as:\n"
                                + "<Concise headline finding with exact % or seat share>\n\n"
                                + "Primary contributors:\n1. ...\n2. ...\n3. ...\n\n"
                                + "Recommended actions:\n1. ...\n2. ..."))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text",
                        "Prompt: " + prompt + "\nGrounded metrics JSON:\n" + groundedJson)))));

        String rawResponse = restClient.post()
                .uri(GEMINI_URL, Objects.requireNonNull(Map.of("model", gemini.model(), "apiKey", gemini.apiKey())))
                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                .accept(MediaType.APPLICATION_JSON)
                .body(Objects.requireNonNull(request))
                .retrieve()
                .body(String.class);

        if (rawResponse == null || rawResponse.isBlank()) {
            throw new IllegalStateException("Gemini returned an empty response body");
        }

        JsonNode response;
        try {
            response = objectMapper.readTree(rawResponse);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to parse Gemini response: " + rawResponse, e);
        }

        JsonNode text = response.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (text.isMissingNode() || !text.isTextual() || text.asText().isBlank()) {
            throw new IllegalStateException("Gemini returned no text in payload: " + rawResponse);
        }
        return text.asText();
    }

    private String fallback(String question, Map<String, Object> grounding) {
        Map<String, Object> current = mapValue(grounding, "current");
        Map<String, Object> previous = mapValue(grounding, "previous");
        Map<String, Object> deltas = mapValue(grounding, "deltas");
        Map<String, Object> competitor = mapValue(grounding, "competitorCapacity");
        return "Rule-based diagnostic. Question: " + question + ". Revenue change " + deltas.get("revenueChangePct")
                + "%; load factor change " + deltas.get("loadFactorChangePct")
                + "%; average fare change " + deltas.get("avgFareChangePct")
                + "%; current revenue " + current.get("revenue") + " vs previous " + previous.get("revenue")
                + "; passengers " + current.get("passengers") + " vs previous " + previous.get("passengers")
                + "; upcoming open seats " + grounding.get("upcomingOpenSeats") + "; competitor capacity current "
                + competitor.get("currentSeats") + " vs previous " + competitor.get("previousSeats")
                + " (delta " + competitor.get("seatDelta") + ").";
    }

    private static Map<String, Object> mapValue(Map<String, Object> source, String key) {
        Object value = source.get(key);
        if (!(value instanceof Map<?, ?> raw)) {
            throw new IllegalStateException("Grounding map missing " + key);
        }
        Map<String, Object> typed = new LinkedHashMap<>();
        raw.forEach((rawKey, rawValue) -> {
            if (rawKey instanceof String stringKey)
                typed.put(stringKey, rawValue);
        });
        return typed;
    }
}
