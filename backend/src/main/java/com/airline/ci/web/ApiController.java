package com.airline.ci.web;

import com.airline.ci.service.*;
import com.airline.ci.dto.Dtos.AiAnalyzeRequest;
import com.airline.ci.dto.Dtos.AiAnalyzeResponse;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final AnalyticsService analytics;
    private final SimulationService simulations;
    private final BenchmarkService benchmarks;
    private final IngestionService ingestion;
    private final StreamService stream;
    private final AiAnalystService aiAnalyst;

    public ApiController(AnalyticsService analytics, SimulationService simulations, BenchmarkService benchmarks,
            IngestionService ingestion, StreamService stream, AiAnalystService aiAnalyst) {
        this.analytics = analytics;
        this.simulations = simulations;
        this.benchmarks = benchmarks;
        this.ingestion = ingestion;
        this.stream = stream;
        this.aiAnalyst = aiAnalyst;
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return Map.of("subject", jwt.getSubject(), "issuer", jwt.getIssuer().toString(),
                "audience", jwt.getAudience(), "roles", authentication.getAuthorities().stream()
                        .map(a -> a.getAuthority())
                        .filter(r -> r.equals("ROLE_ANALYST") || r.equals("ROLE_REVENUE_MANAGER")).toList());
    }

    @GetMapping({ "/routes", "/v1/routes", "/v1/commercial/routes" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object routes(@RequestParam(defaultValue = "true") boolean active,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return analytics.routes(active, PageRequest.of(page, Math.min(size, 100), Sort.by("id")));
    }

    @GetMapping({ "/routes/{routeId}/load-factor", "/v1/routes/{routeId}/load-factor",
            "/v1/commercial/routes/{routeId}/load-factor" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object load(@PathVariable long routeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.loadFactor(routeId, from, to);
    }

    @GetMapping({ "/routes/{routeId}/yield", "/v1/routes/{routeId}/yield", "/v1/commercial/routes/{routeId}/yield" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object yield(@PathVariable long routeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return analytics.yield(routeId, from, to);
    }

    @GetMapping("/v1/routes/{routeId}/schedules")
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object schedules(@PathVariable long routeId) {
        return analytics.schedules(routeId);
    }

    @PostMapping("/v1/routes/{routeId}/schedules/reset")
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public java.util.List<com.airline.ci.dto.FlightScheduleDto> resetSchedules(@PathVariable long routeId) {
        return analytics.resetSchedules(routeId);
    }

    @GetMapping({ "/routes/{routeId}/fare-yield", "/v1/routes/{routeId}/fare-yield",
            "/v1/commercial/routes/{routeId}/fare-yield" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object fares(@PathVariable long routeId, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to, @RequestParam(required = false) String cabin,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        OffsetDateTime start;
        OffsetDateTime end;
        try {
            start = from == null ? OffsetDateTime.now().minusDays(30) : OffsetDateTime.parse(from);
            end = to == null ? OffsetDateTime.now() : OffsetDateTime.parse(to);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid ISO-8601 date range");
        }
        return analytics.fares(routeId, start, end, cabin,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "observedAt")));
    }

    @GetMapping({ "/routes/{routeId}/fare-yield/latest", "/v1/routes/{routeId}/fare-yield/latest",
            "/v1/commercial/routes/{routeId}/fare-yield/latest" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object latest(@PathVariable long routeId, @RequestParam(defaultValue = "ECONOMY") String cabin) {
        return analytics.latestFare(routeId, cabin);
    }

    @PostMapping({ "/simulations/fare-yield", "/v1/simulations/fare-yield", "/v1/commercial/simulations/fare-yield" })
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public Object start(@RequestBody Map<String, Object> request) {
        return simulations.start(request);
    }

    @GetMapping({ "/simulations/fare-yield/{runId}", "/v1/simulations/fare-yield/{runId}",
            "/v1/commercial/simulations/fare-yield/{runId}" })
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public Object run(@PathVariable @NonNull UUID runId) {
        return simulations.get(runId);
    }

    @GetMapping({ "/routes/{routeId}/competitors/capacity", "/v1/routes/{routeId}/competitors/capacity",
            "/v1/commercial/routes/{routeId}/competitors/capacity" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Object competitors(@PathVariable long routeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return benchmarks.list(routeId, from, to);
    }

    @PostMapping({ "/routes/{routeId}/competitors/capacity", "/v1/routes/{routeId}/competitors/capacity",
            "/v1/commercial/routes/{routeId}/competitors/capacity" })
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public Map<String, Object> replaceCapacity(@PathVariable long routeId, @RequestBody Map<String, Object> body) {
        benchmarks.replaceCapacity(routeId, body);
        return Map.of("status", "replaced", "source", "CONFIGURED_BENCHMARK");
    }

    @PostMapping({ "/routes/{routeId}/benchmark-baseline", "/v1/routes/{routeId}/benchmark-baseline",
            "/v1/commercial/routes/{routeId}/benchmark-baseline" })
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public Map<String, Object> replaceBaseline(@PathVariable long routeId, @RequestBody Map<String, Object> body) {
        benchmarks.replaceBaseline(routeId, body);
        return Map.of("status", "replaced", "source", "CONFIGURED_BENCHMARK");
    }

    @PostMapping({ "/v1/ingestion/status", "/v1/commercial/ingestion/status" })
    @PreAuthorize("hasRole('REVENUE_MANAGER')")
    public Map<String, Object> ingestionStatus(@RequestBody Map<String, Object> body) {
        ingestion.setEnabled(Boolean.TRUE.equals(body.get("enabled")));
        return Map.of("enabled", ingestion.isEnabled(), "intervalSeconds", 15);
    }

    @PostMapping("/v1/ai/analyze")
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public AiAnalyzeResponse aiAnalyze(@RequestBody AiAnalyzeRequest request) {
        return aiAnalyst.analyze(request);
    }

    @GetMapping({ "/v1/ingestion/status", "/v1/commercial/ingestion/status" })
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public Map<String, Object> ingestionStatus() {
        return Map.of("enabled", ingestion.isEnabled(), "intervalSeconds", 15);
    }

    @GetMapping(path = { "/v1/commercial/stream",
            "/v1/commercial/events" }, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyRole('ANALYST','REVENUE_MANAGER')")
    public SseEmitter stream() {
        return stream.subscribe();
    }

    @ExceptionHandler({
            org.springframework.web.context.request.async.AsyncRequestNotUsableException.class,
            java.io.IOException.class
    })
    public void handleClientDisconnect() {
        // Browser closed or refreshed the SSE connection; ignore cleanly
    }

}
