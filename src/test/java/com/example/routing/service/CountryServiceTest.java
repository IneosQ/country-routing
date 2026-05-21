package com.example.routing.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CountryServiceTest {

    private CountryService service;

    @BeforeEach
    void setUp() {
        service = new CountryService(null);
        ReflectionTestUtils.setField(service, "borderGraph", Map.of(
                "CZE", List.of("AUT", "DEU", "POL", "SVK"),
                "AUT", List.of("CZE", "DEU", "ITA", "SVN", "HUN", "CHE"),
                "ITA", List.of("AUT", "SVN", "CHE", "SMR", "VAT", "FRA"),
                "DEU", List.of("CZE", "AUT", "CHE", "FRA", "BEL", "NLD", "POL", "DNK", "LUX"),
                "GBR", List.of(),
                "AUS", List.of()
        ));
    }

    @Test
    void findsDirectNeighbour() {
        Optional<List<String>> result = service.findRoute("CZE", "AUT");
        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly("CZE", "AUT");
    }

    @Test
    void findsShortestIndirectRoute() {
        Optional<List<String>> result = service.findRoute("CZE", "ITA");
        assertThat(result).isPresent();
        assertThat(result.get().get(0)).isEqualTo("CZE");
        assertThat(result.get().get(result.get().size() - 1)).isEqualTo("ITA");
        // BFS guarantees shortest: CZE -> AUT -> ITA (3 nodes)
        assertThat(result.get()).hasSize(3);
    }

    @Test
    void returnsSingleElementForSameCountry() {
        Optional<List<String>> result = service.findRoute("CZE", "CZE");
        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly("CZE");
    }

    @Test
    void returnsEmptyForIslandNation() {
        assertThat(service.findRoute("CZE", "GBR")).isEmpty();
        assertThat(service.findRoute("AUS", "GBR")).isEmpty();
    }

    @Test
    void returnsEmptyForUnknownCode() {
        assertThat(service.findRoute("CZE", "XYZ")).isEmpty();
        assertThat(service.findRoute("FOO", "ITA")).isEmpty();
    }
}
