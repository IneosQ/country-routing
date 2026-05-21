# Country Routing Service — Design Document

## 1. Overview

A Spring Boot REST service that computes a land route between two countries. The service loads country border data once at startup, models the world's land borders as an undirected graph, and exposes a single endpoint that returns the sequence of countries forming a route from origin to destination.

## 2. Requirements

**Functional**

- Expose `GET /routing/{origin}/{destination}` where both parameters are `cca3` country codes.
- Return a single route as `{ "route": ["CZE", "AUT", "ITA"] }` when a land path exists.
- Return HTTP 400 when origin and destination are not connected by land (including island nations, unknown codes, or no path).

**Non-functional**

- Built with Spring Boot and Maven.
- Routing must be efficient: per-request lookup runs against an in-memory graph; no network or disk I/O on the hot path.
- Country data is sourced from `https://raw.githubusercontent.com/mledoze/countries/master/countries.json`.

## 3. Architecture

Three layers, single process, no database:

```
┌────────────────────────────────────────────────────┐
│ RoutingController         (REST layer)             │
│   GET /routing/{origin}/{destination}              │
└────────────────┬───────────────────────────────────┘
                 │
┌────────────────▼───────────────────────────────────┐
│ CountryService            (domain logic)           │
│   - findRoute(origin, destination)                 │
│   - holds Map<String, List<String>> borderGraph    │
└────────────────┬───────────────────────────────────┘
                 │ (startup only)
┌────────────────▼───────────────────────────────────┐
│ CountryDataLoader         (bootstrap)              │
│   - fetches countries.json via RestTemplate        │
│   - builds adjacency map keyed by cca3             │
└────────────────────────────────────────────────────┘
```

The graph is built once during application startup and held in memory for the lifetime of the process. Requests are stateless and read-only against this structure.

## 4. Data Model

The source JSON contains many fields per country; only two are needed:

- `cca3` — three-letter ISO code, used as the node identifier.
- `borders` — array of `cca3` codes of neighbouring countries.

Internal representation:

```java
Map<String, List<String>> borderGraph;   // cca3 -> list of neighbour cca3
```

All other fields are ignored via `@JsonIgnoreProperties(ignoreUnknown = true)` on the deserialization DTO. The source data is treated as authoritative: borders are assumed to be symmetric (if A lists B, B lists A), which holds in the mledoze dataset.

## 5. Algorithm

The problem is shortest path in an unweighted, undirected graph. **Breadth-First Search (BFS)** is used.

Justification:

- Edges are unweighted (each border crossing is a single step), so BFS yields the optimal shortest path. Dijkstra would add log-factor overhead with no benefit; A* would require a heuristic (e.g. great-circle distance) and the spec defines no notion of "best" beyond reachability.
- Complexity is `O(V + E)` per request, where `V ≈ 250` countries and `E` is small (a few hundred borders total). In practice each query terminates in microseconds.
- Memory is `O(V)` per request for the visited set and parent map.

**Procedure**

1. Validate that both `origin` and `destination` exist in `borderGraph`. If not, return empty (caller maps to 400).
2. If `origin.equals(destination)`, return a single-element route. (Edge case; spec doesn't define this explicitly but a degenerate route is more useful than an error.)
3. Run BFS from `origin`, recording each visited node's parent in a `Map<String, String>`.
4. As soon as `destination` is dequeued (or first discovered, as an early-exit optimization), reconstruct the path by walking parent pointers back to `origin` and reversing.
5. If the queue empties without reaching `destination`, return empty → 400.

## 6. API Specification

**Request**

```
GET /routing/{origin}/{destination}
```

`origin` and `destination` are `cca3` codes (case-insensitive on input; normalized to upper-case before lookup).

**Success — 200 OK**

```json
{ "route": ["CZE", "AUT", "ITA"] }
```

The route includes both endpoints. A route of length `n` represents `n - 1` border crossings.

**Failure — 400 Bad Request**

Returned when:

- Either code does not exist in the dataset.
- Origin and destination are on different landmasses (e.g. `CZE` → `USA`).
- An island country with no land neighbours is supplied as either endpoint (its adjacency list is empty, so BFS terminates immediately).

The body is empty; the status code alone signals failure, per the spec.

## 7. Error Handling

- **Unknown country code**: caught in the service before BFS runs; returns empty → 400.
- **Startup data fetch fails**: the application fails to start. This is intentional — serving an empty graph would silently 400 every request, which is worse than crashing loudly. Spring's default behaviour propagates the exception out of `@PostConstruct` and aborts startup.
- **Malformed input** (e.g. lowercase, extra whitespace): the controller upper-cases input. Anything else falls through as an unknown code → 400.

## 8. Initialization

A `@PostConstruct` method on `CountryService` (or equivalently, a `CommandLineRunner`) performs:

1. `restTemplate.getForObject(URL, Country[].class)` — single HTTPS GET, deserialised to an array of `Country` DTOs.
2. Stream the array into the `borderGraph` map: `country.cca3 → country.borders`.

The map is wrapped in `Collections.unmodifiableMap` after construction to prevent accidental mutation.

Total startup cost is one HTTP round-trip plus a linear pass over ~250 entries — well under a second on a typical connection.

## 9. Build & Run

**Prerequisites**: JDK 17+, Maven 3.6+, outbound HTTPS to `raw.githubusercontent.com` at startup.

**Build**

```
mvn clean package
```

**Run**

```
java -jar target/country-routing-1.0.0.jar
```

The service binds to port `8080` by default. Override via `--server.port=...` or `SERVER_PORT=...`.

**Smoke test**

```
curl -i http://localhost:8080/routing/CZE/ITA
# 200 OK, { "route": ["CZE", "AUT", "ITA"] }

curl -i http://localhost:8080/routing/CZE/USA
# 400 Bad Request
```

## 10. Project Layout

```
country-routing/
├── pom.xml
└── src/main/
    ├── java/com/example/routing/
    │   ├── RoutingApplication.java       // @SpringBootApplication, RestTemplate bean
    │   ├── controller/
    │   │   └── RoutingController.java    // GET /routing/{origin}/{destination}
    │   ├── service/
    │   │   └── CountryService.java       // graph + BFS
    │   └── model/
    │       ├── Country.java              // deserialization DTO (cca3, borders)
    │       └── RouteResponse.java        // { route: [...] }
    └── resources/
        └── application.properties
```
