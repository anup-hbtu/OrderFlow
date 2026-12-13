# OrderFlow – Product Service Logging and Observability

## 1. Verified scope
The Product Service Maven configuration includes Spring Boot Actuator. Prior project configuration records health and info endpoint exposure. The exact current `application.yaml` must be checked before relying on the endpoint list or port.

This documentation does not claim that Product Service already has:
- A correlation-ID filter.
- Structured JSON logging.
- Prometheus scraping or a `/actuator/prometheus` target.
- Grafana dashboards.
- Distributed tracing.
- Centralized log aggregation.

Those capabilities must be verified in Product Service source before being described as implemented.

## 2. Recorded Actuator configuration snapshot

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: always
```

This is a historical configuration snapshot from project notes, not a guarantee that the current checkout is identical. Verify `product-service/src/main/resources/application.yaml`.

**Security:** detailed health information should be restricted to trusted operators in production.

## 3. Logging recommendations
- Use parameterized log statements.
- Include request context and product ID where appropriate.
- Never log credentials, authorization headers or sensitive payloads.
- Log expected validation and conflict conditions at appropriate levels.
- Preserve diagnostic details for unexpected failures while returning sanitized API errors.

These are recommendations, not claims that each practice is already implemented.

## 4. Observability status

| Capability | Documented status |
|---|---|
| Actuator dependency | Present in Maven configuration. |
| Health/info exposure | Recorded in prior configuration; verify current YAML. |
| Prometheus endpoint | Not confirmed. |
| Prometheus scrape target | Not confirmed. |
| Grafana dashboard | Not confirmed for Product Service. |
| Correlation ID | Not confirmed. |
| Distributed tracing | Planned at platform level. |
| Centralized logging | Planned at platform level. |

## 5. Useful metrics when monitoring is added
- HTTP request count, latency and error rate.
- JVM heap and garbage collection.
- HikariCP active, idle and pending connections.
- Database connection failures.
- Product create/update/search rates.
- Duplicate-SKU conflict count.
- Validation and not-found response rates.

Avoid high-cardinality metric labels such as raw product IDs and SKUs.

## 6. Operational checklist
- [ ] Confirm current server port and Actuator base path.
- [ ] Confirm exposed Actuator endpoints.
- [ ] Restrict detailed health information.
- [ ] Verify database and connection-pool metrics.
- [ ] Add correlation IDs before cross-service requests are introduced.
- [ ] Add Prometheus and Grafana when monitoring is consolidated across services.
- [ ] Add distributed tracing when Product, Inventory and Order services communicate.
