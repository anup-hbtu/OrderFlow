# Inventory Service – Logging and Observability

## 1. Overview

Observability helps developers understand the internal behavior and health of an application through logs, metrics and monitoring.

The Inventory Service implements an initial observability setup using:

- Structured JSON logging.
- Correlation IDs for request tracking.
- Spring Boot Actuator.
- Micrometer metrics.
- Prometheus for metrics collection.
- Grafana for visualization.

These capabilities help identify application failures, monitor performance and investigate operational issues.

## 2. Structured Logging

The application uses structured JSON logging.

Configuration in `application.yml`:

```yaml
logging:
  structured:
    format:
      console: logstash
```

Instead of relying only on plain-text messages, application logs are emitted in a structured JSON format.

Example:

```json
{
  "@timestamp": "2026-12-13T10:00:00.000Z",
  "level": "INFO",
  "message": "Inventory created successfully",
  "correlationId": "req-12345"
}
```

The exact fields depend on the logging event and logging configuration.

### Benefits

- Easier log parsing.
- Better integration with centralized logging platforms.
- Consistent log structure.
- Improved troubleshooting.
- Ability to filter logs using correlation IDs.

## 3. Correlation ID Implementation

The service implements a `CorrelationIdFilter` using Spring's `OncePerRequestFilter`.

The filter uses the HTTP header:

```text
X-Correlation-ID
```

### Request processing behavior

1. Incoming HTTP request reaches the filter.
2. The filter checks whether the request contains an `X-Correlation-ID`.
3. It validates the supplied value.
4. If the value is missing or invalid, a UUID is generated.
5. The correlation ID is added to the SLF4J MDC.
6. The same ID is included in the HTTP response header.
7. The request continues through the filter chain.
8. MDC is cleared in a `finally` block.

### Validation rule

The implementation accepts:

```regex
[A-Za-z0-9._-]{1,64}
```

This allows only alphanumeric characters, periods, underscores and hyphens, with a maximum length of 64 characters.

### Example request

```http
GET /api/inventory/101 HTTP/1.1
Host: localhost:8082
X-Correlation-ID: order-request-123
```

### Example response header

```http
X-Correlation-ID: order-request-123
```

If the request does not contain a valid correlation ID, the service generates one.

### MDC cleanup

The filter uses:

```java
finally {
    MDC.remove("correlationId");
}
```

This is important because application servers reuse request-processing threads. Removing the MDC value prevents a subsequent request from accidentally inheriting the previous request's correlation ID.

**Current limitation:** Explicit MDC propagation to asynchronous execution and outgoing inter-service HTTP requests has not yet been implemented.

## 4. Spring Boot Actuator

Spring Boot Actuator provides application health and operational endpoints.

The service exposes the following endpoints:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
```

### Important endpoints

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Application health |
| `/actuator/info` | Application information |
| `/actuator/metrics` | Available application metrics |
| `/actuator/prometheus` | Prometheus-formatted metrics |

Example:

```text
http://localhost:8082/actuator/health
```

The health endpoint was verified to return an UP status, including database health information.

**Security consideration:** The current local configuration exposes health details. Before production deployment, restrict endpoint access and avoid exposing sensitive health information publicly.

## 5. Micrometer Prometheus Integration

The application uses the Micrometer Prometheus registry.

Maven dependency:

```xml
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-registry-prometheus</artifactId>
    <scope>runtime</scope>
</dependency>
```

Micrometer collects application metrics and exposes them in a format that Prometheus can scrape.

### Metrics categories

The Inventory Service exposes metrics related to:

- JVM memory.
- JVM threads.
- Garbage collection.
- Process CPU usage.
- HTTP server requests.
- HikariCP database connection pool.
- Application startup and readiness.
- Tomcat sessions.

## 6. HTTP Request Metrics

Micrometer records HTTP request metrics.

An important metric is:

```text
http_server_requests_seconds_count
```

It tracks the number of HTTP requests.

Other related metrics include:

```text
http_server_requests_seconds_sum
http_server_requests_seconds_max
http_server_requests_seconds_bucket
```

The bucket metric is enabled through:

```yaml
management:
  metrics:
    distribution:
      percentiles-histogram:
        http:
          server:
            requests: true
```

This enables histogram-based latency analysis.

### Why histograms matter

Histograms allow Prometheus to estimate request latency percentiles.

For example:

- p50: 50% of requests completed within this latency.
- p95: 95% of requests completed within this latency.
- p99: 99% of requests completed within this latency.

These measurements help identify slow API requests that may not be visible through average response time alone.

## 7. Prometheus Configuration

Prometheus runs as a Docker container.

The Inventory Service runs directly on the Windows host at port 8082.

Therefore, Prometheus accesses it using:

```yaml
scrape_configs:
  - job_name: "inventory-service"
    metrics_path: "/actuator/prometheus"
    static_configs:
      - targets:
          - "host.docker.internal:8082"
        labels:
          application: "inventory-service"
          environment: "local"
```

### Why host.docker.internal?

Prometheus runs inside Docker, while Inventory Service runs on the Windows host.

Inside the Prometheus container, `localhost` refers to the Prometheus container itself, not the Windows host.

`host.docker.internal` allows the container to reach services running on the host.

### Scrape interval

The current configuration uses:

```yaml
global:
  scrape_interval: 15s
  evaluation_interval: 15s
```

Prometheus collects metrics every 15 seconds.

The Inventory Service target was verified as UP in the Prometheus Targets page.

## 8. Grafana Integration

Grafana is used to visualize the metrics collected by Prometheus.

The Prometheus data source is configured with:

```text
http://prometheus:9090
```

This is the Docker Compose service name and port, allowing Grafana to communicate with Prometheus over the Docker network.

The initial dashboard is named:

```text
OrderFlow – Microservices Observability
```

### Implemented dashboard panels

| Panel | Purpose |
|---|---|
| Inventory Service Availability | Displays whether the service is reachable |
| Inventory JVM Heap Usage | Tracks heap memory consumption |
| Inventory Service CPU Usage | Tracks process CPU usage |
| Inventory HTTP Requests Per Second | Tracks request throughput |
| Inventory Average API Response Time | Tracks average request latency |
| Inventory API Response Time – p95 | Tracks 95th percentile latency |
| Inventory HTTP 4xx Errors | Tracks client-side HTTP errors |
| Inventory HTTP 5xx Errors | Tracks server-side HTTP errors |

### Important PromQL queries

**Service availability**

```promql
up{job="inventory-service"}
```

**JVM heap usage in MB**

```promql
sum(jvm_memory_used_bytes{
  job="inventory-service",
  area="heap"
}) / 1024 / 1024
```

**Process CPU percentage**

```promql
process_cpu_usage{job="inventory-service"} * 100
```

**HTTP requests per second**

```promql
sum(rate(http_server_requests_seconds_count{
  job="inventory-service"
}[5m]))
```

**Average API response time**

```promql
sum(rate(http_server_requests_seconds_sum{
  job="inventory-service"
}[5m]))
/
sum(rate(http_server_requests_seconds_count{
  job="inventory-service"
}[5m]))
```

**p95 API response time in milliseconds**

```promql
histogram_quantile(
  0.95,
  sum by (le) (
    rate(http_server_requests_seconds_bucket{
      job="inventory-service"
    }[5m])
  )
) * 1000
```

**HTTP 4xx errors in the last five minutes**

```promql
sum(
  increase(http_server_requests_seconds_count{
    job="inventory-service",
    status=~"4.."
  }[5m])
) or vector(0)
```

**HTTP 5xx errors in the last five minutes**

```promql
sum(
  increase(http_server_requests_seconds_count{
    job="inventory-service",
    status=~"5.."
  }[5m])
) or vector(0)
```

## 9. Database Connection Pool Metrics

The application uses HikariCP for database connection pooling.

Important metrics include:

| Metric | Meaning |
|---|---|
| `hikaricp_connections_active` | Connections currently in use |
| `hikaricp_connections_idle` | Connections currently idle |
| `hikaricp_connections_max` | Maximum configured connections |
| `hikaricp_connections_pending` | Threads waiting for a connection |

Current observed values during an idle period:

| Metric | Value |
|---|---:|
| Active connections | 0 |
| Idle connections | 10 |
| Maximum connections | 10 |

These values indicate that the pool had all ten connections idle at the time of observation.

Additional HikariCP dashboard panels are deferred until the centralized monitoring phase.

## 10. Troubleshooting and Operational Checks

### Application health

Check:

```text
http://localhost:8082/actuator/health
```

Confirm the application and database health indicators.

### Prometheus target

Check:

```text
http://localhost:9090/targets
```

The Inventory Service target should show UP.

### Prometheus metrics

Check:

```text
http://localhost:8082/actuator/prometheus
```

Confirm that application metrics are exposed.

### Grafana data source

Verify that the Prometheus data source uses:

```text
http://prometheus:9090
```

### Common problems

| Problem | Troubleshooting |
|---|---|
| Prometheus target DOWN | Check application status, port and scrape configuration |
| Metrics unavailable | Verify Actuator exposure and Prometheus registry dependency |
| Grafana cannot connect to Prometheus | Check Docker service name and network |
| HTTP histogram buckets missing | Verify histogram configuration and restart application |
| Correlation ID missing from logs | Verify filter registration and MDC usage |
| Unexpected HTTP 500 | Inspect application logs and exception handling |

## 11. Current Scope and Future Enhancements

### Implemented

- Structured JSON logging.
- Correlation ID generation and response headers.
- MDC integration.
- Actuator health and metrics endpoints.
- Micrometer Prometheus registry.
- Prometheus scraping for Inventory Service.
- Initial Grafana dashboard.
- JVM, CPU, HTTP and database pool metrics.

### Planned

- Centralized Prometheus scraping across all microservices.
- Grafana alerting rules.
- Distributed tracing with OpenTelemetry and Grafana Tempo.
- Outgoing correlation ID propagation between services.
- Centralized log aggregation.
- Additional database connection pool panels.
- Load testing and performance baselines.

## 12. Conclusion

The Inventory Service has an initial observability foundation using structured logging, correlation IDs, Actuator, Micrometer, Prometheus and Grafana.

This makes it possible to inspect service health, monitor resource consumption, analyze API latency and investigate request failures.

The current implementation is the foundation for centralized observability across the complete OrderFlow microservices platform.

**Document status:** Initial Inventory Service observability implemented. Centralized monitoring and advanced tracing remain planned platform-level enhancements.