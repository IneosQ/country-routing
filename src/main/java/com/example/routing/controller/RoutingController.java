package com.example.routing.controller;

import com.example.routing.model.RouteResponse;
import com.example.routing.service.CountryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/routing")
public class RoutingController {

    private final CountryService countryService;

    public RoutingController(CountryService countryService) {
        this.countryService = countryService;
    }

    @GetMapping("/{origin}/{destination}")
    public ResponseEntity<RouteResponse> getRoute(
            @PathVariable String origin,
            @PathVariable String destination) {
        return countryService.findRoute(origin.toUpperCase(), destination.toUpperCase())
                .map(route -> ResponseEntity.ok(new RouteResponse(route)))
                .orElse(ResponseEntity.badRequest().build());
    }
}
