package com.airline.ci.service;

import com.airline.ci.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class SimulationBoundsTest {
    @Test
    void rejectsOutOfBoundsObservationCount(){
        SimulationService service=new SimulationService(mock(RouteRepository.class),mock(SimulationRunRepository.class),mock(FareObservationRepository.class));
        assertThatThrownBy(()->service.start(Map.of("routeId",1,"intervalSeconds",15,"observationCount",101)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e->((ResponseStatusException)e).getStatusCode())
                .isEqualTo(HttpStatusCode.valueOf(400));
    }

    @Test
    void rejectsMalformedNumericParameters(){
        SimulationService service=new SimulationService(mock(RouteRepository.class),mock(SimulationRunRepository.class),mock(FareObservationRepository.class));
        assertThatThrownBy(()->service.start(Map.of("routeId","not-a-number","intervalSeconds",15,"observationCount",12)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e->((ResponseStatusException)e).getStatusCode())
                .isEqualTo(HttpStatusCode.valueOf(400));
    }
}
