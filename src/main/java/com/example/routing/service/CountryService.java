package com.example.routing.service;

import com.example.routing.model.Country;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class CountryService {

    private static final String COUNTRIES_URL =
            "https://raw.githubusercontent.com/mledoze/countries/master/countries.json";

    private final RestTemplate restTemplate;
    private Map<String, List<String>> borderGraph;

    public CountryService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @PostConstruct
    void loadGraph() {
        Country[] countries = restTemplate.getForObject(COUNTRIES_URL, Country[].class);
        borderGraph = Collections.unmodifiableMap(
                Arrays.stream(countries)
                        .filter(c -> c.getCca3() != null)
                        .collect(Collectors.toMap(
                                Country::getCca3,
                                c -> c.getBorders() != null ? c.getBorders() : List.of()
                        ))
        );
    }

    public Optional<List<String>> findRoute(String origin, String destination) {
        if (!borderGraph.containsKey(origin) || !borderGraph.containsKey(destination)) {
            return Optional.empty();
        }
        if (origin.equals(destination)) {
            return Optional.of(List.of(origin));
        }

        Queue<String> queue = new LinkedList<>();
        Map<String, String> parent = new HashMap<>();
        queue.add(origin);
        parent.put(origin, null);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (current.equals(destination)) {
                return Optional.of(reconstructPath(parent, destination));
            }
            for (String neighbour : borderGraph.getOrDefault(current, List.of())) {
                if (!parent.containsKey(neighbour)) {
                    parent.put(neighbour, current);
                    queue.add(neighbour);
                }
            }
        }
        return Optional.empty();
    }

    private List<String> reconstructPath(Map<String, String> parent, String destination) {
        List<String> path = new ArrayList<>();
        String current = destination;
        while (current != null) {
            path.add(current);
            current = parent.get(current);
        }
        Collections.reverse(path);
        return path;
    }
}
