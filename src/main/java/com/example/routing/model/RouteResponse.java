package com.example.routing.model;

import java.util.List;

public class RouteResponse {

    private final List<String> route;

    public RouteResponse(List<String> route) {
        this.route = route;
    }

    public List<String> getRoute() { return route; }
}
