# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

A Spring Boot REST service that finds land routes between countries using BFS. Country border data is fetched from an external JSON source once at startup; all routing is done against an in-memory graph with no database.

**Prerequisites**: JDK 17+, Maven 3.6+, outbound HTTPS to `raw.githubusercontent.com` at startup.

## Commands

```bash
# Build
mvn clean package

# Run
java -jar target/country-routing-1.0.0.jar

# Run on a different port
java -jar target/country-routing-1.0.0.jar --server.port=9090

# Smoke tests (service must be running on 8080)
curl -i http://localhost:8080/routing/CZE/ITA   # 200 + {"route":["CZE","AUT","ITA"]}
curl -i http://localhost:8080/routing/CZE/USA   # 400
```

## Architecture

Three layers, single process, no database. See `docs/country-routing-design.md` for the full spec.

```
RoutingController  →  CountryService  ←  CountryDataLoader
 (REST layer)          (graph + BFS)      (@PostConstruct fetch)
```

**Data flow:**
1. On startup, `CountryDataLoader` (or a `@PostConstruct` in `CountryService`) calls `restTemplate.getForObject(URL, Country[].class)` and builds a `Map<String, List<String>> borderGraph` (cca3 → neighbour cca3 list), then wraps it in `Collections.unmodifiableMap`.
2. Per request, `RoutingController` upper-cases both path variables and delegates to `CountryService.findRoute(origin, destination)`.
3. `findRoute` runs BFS, recording a parent map. Returns an empty `Optional` → 400, or the reconstructed path → 200.

**Key design decisions:**
- BFS is optimal here (unweighted graph, ~250 nodes, a few hundred edges — each query runs in microseconds).
- Startup failure is intentional if data fetch fails — serving an empty graph would silently 400 every request.
- `@JsonIgnoreProperties(ignoreUnknown = true)` on `Country` DTO; only `cca3` and `borders` fields are used.
- Input normalization (uppercase) happens in the controller; everything else falls through as an unknown code → 400.

## Project Layout

```
src/main/java/com/example/routing/
├── RoutingApplication.java        // @SpringBootApplication + RestTemplate @Bean
├── controller/
│   └── RoutingController.java     // GET /routing/{origin}/{destination}
├── service/
│   └── CountryService.java        // borderGraph map + BFS findRoute()
└── model/
    ├── Country.java               // DTO: cca3 (String), borders (List<String>)
    └── RouteResponse.java         // { "route": [...] }
```

## Agent Workflow

This project uses three agents: `java-backend-developer`, `tech-lead`, and `test-runner`.

**Before starting any task**, a plan with concrete implementation steps must be created and agreed upon. No implementation work begins until the plan is in place.

- **java-backend-developer** implements features and fixes according to the agreed plan.
- **tech-lead** reviews all work completed by `java-backend-developer` before it is considered done. No task is complete until the tech-lead has reviewed and approved it.
- **test-runner** executes the test suite and reports results.

Testing must be completed before any task is marked done, and all tests must pass with 100% reliability — flaky or skipped tests are not acceptable.

Best practices must be followed at all times: clean code, SOLID principles, proper Spring Boot conventions (layered architecture, dependency injection, meaningful exception handling), and idiomatic Java. Code that works but is poorly structured is not acceptable.

## API Contract

- **Success 200**: `{"route": ["CZE", "AUT", "ITA"]}` — includes both endpoints.
- **Failure 400**: empty body — returned for unknown codes, island nations, or disconnected landmasses.
- Same-country route (`origin == destination`) returns a single-element list, not an error.