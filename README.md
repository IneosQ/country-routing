# Country Routing Service

A Spring Boot REST service that finds the shortest land route between two countries.

## Prerequisites

- JDK 17+
- Maven 3.6+
- Outbound HTTPS access to `raw.githubusercontent.com` (fetched once at startup)

## Build

```bash
mvn clean package
```

## Run

```bash
java -jar target/country-routing-1.0.0.jar
```

The service starts on port `8080` by default. To use a different port:

```bash
java -jar target/country-routing-1.0.0.jar --server.port=9090
```

## Usage

```
GET /routing/{origin}/{destination}
```

Both parameters are [cca3](https://en.wikipedia.org/wiki/ISO_3166-1_alpha-3) country codes (case-insensitive).

**Land route exists — 200 OK**

```bash
curl http://localhost:8080/routing/CZE/ITA
```

```json
{ "route": ["CZE", "AUT", "ITA"] }
```

**No land route — 400 Bad Request**

```bash
curl -i http://localhost:8080/routing/CZE/USA
```

Returns `HTTP 400` with an empty body. This covers island nations, countries on different landmasses, and unknown country codes.

## Notes

GitHub serves `countries.json` with `Content-Type: text/plain` rather than `application/json`. The `RestTemplate` bean is configured to accept both media types so the startup graph load succeeds.

## Tests

```bash
mvn test
```
