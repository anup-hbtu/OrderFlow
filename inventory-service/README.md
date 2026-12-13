# OrderFlow – Inventory Service

**A production-oriented inventory management microservice built with Java 25, Spring Boot 4.1.2 and PostgreSQL.**

## 1. Overview

The Inventory Service is responsible for managing product stock and reservations within the OrderFlow e-commerce microservices platform.

It provides REST APIs to create inventory, add stock, reserve stock for orders, confirm reservations and release reserved stock.

The service focuses on data consistency, concurrency control, idempotency and reliable transaction management.

## 2. Technology Stack

| Category | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.1.2 |
| Build Tool | Maven |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Database Migration | Flyway |
| Validation | Jakarta Bean Validation |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Integration Testing | Testcontainers |
| Monitoring | Spring Boot Actuator |
| Metrics | Micrometer, Prometheus |
| Visualization | Grafana |
| Logging | Structured JSON Logging |

## 3. Key Features

- Inventory creation and retrieval.
- Stock addition.
- Stock reservation for orders.
- Reservation confirmation and release.
- Atomic SQL updates to prevent overselling.
- Idempotent reservation handling.
- Pessimistic locking for reservation state transitions.
- Database-level integrity constraints.
- Centralized exception handling.
- Request correlation ID tracking.
- Structured JSON logging.
- Actuator health and metrics endpoints.
- Prometheus metrics integration.
- Automated unit, repository, controller and PostgreSQL integration tests.

## 4. Architecture

The service follows a layered architecture:

```text
Client
  |
  v
REST Controllers
  |
  v
Request Validation
  |
  v
Service Layer
  |
  +----------------------+
  |                      |
  v                      v
Inventory Repository   Reservation Repository
  |                      |
  +----------+-----------+
             |
             v
         PostgreSQL
```

### Main Components

| Component | Responsibility |
|---|---|
| Controller | Handles HTTP requests |
| Service | Implements business logic |
| Repository | Handles database operations |
| Entity | Represents persistent data |
| DTO | Defines request and response structures |
| Exception Handler | Provides centralized error responses |
| Correlation ID Filter | Tracks incoming HTTP requests |

## 5. API Endpoints

Base URL: `http://localhost:8082`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/inventory` | Create inventory |
| GET | `/api/inventory/{productId}` | Retrieve inventory |
| PATCH | `/api/inventory/{productId}/stock` | Add stock |
| POST | `/api/inventory/reservations` | Reserve stock |
| POST | `/api/inventory/reservations/{reservationId}/confirm` | Confirm reservation |
| POST | `/api/inventory/reservations/{reservationId}/release` | Release reservation |

Detailed request and response examples are available in `../docs/api/inventory-api-documentation.md`.

## 6. Inventory Business Rules

Available quantity is calculated as:

```text
Available Quantity = On-hand Quantity - Reserved Quantity
```

Reservation statuses:

- `RESERVED`
- `CONFIRMED`
- `RELEASED`

Only reservations in the `RESERVED` state can be confirmed or released.

## 7. Concurrency and Transaction Management

The service implements several mechanisms to protect inventory consistency:

- Spring `@Transactional` for transaction boundaries.
- Atomic conditional SQL updates for stock operations.
- PostgreSQL unique constraints for duplicate reservation prevention.
- `INSERT ... ON CONFLICT DO NOTHING` for idempotent reservation insertion.
- Pessimistic write locking for reservation state transitions.
- Database check constraints for quantity integrity.

These mechanisms help prevent overselling and invalid reservation state transitions.

## 8. Database Design

Database: `orderflow`

Schema: `inventory`

Primary tables:

- `inventory`
- `inventory_reservations`

Flyway manages schema evolution. Hibernate uses `ddl-auto: validate`.

The database design and migration history are documented under `../docs/database/`.

## 9. Local Setup

### Prerequisites

- Java 25
- Docker Desktop
- Maven
- Git

### Step 1: Start PostgreSQL

From the `infrastructure` directory:

```powershell
docker compose up -d postgres
```

The Inventory Service connects to:

```text
jdbc:postgresql://localhost:5433/orderflow
```

### Step 2: Configure application.yml

Verify the local database configuration:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5433/orderflow
    username: orderflow
    password: orderflow_dev

server:
  port: 8082
```

Use local environment-specific configuration for credentials. Do not commit passwords or secrets to GitHub.

### Step 3: Run the service

From the `inventory-service` directory:

```powershell
.\mvnw spring-boot:run
```

The service starts on:

```text
http://localhost:8082
```

### Step 4: Verify application health

```text
http://localhost:8082/actuator/health
```

## 10. Running Tests

Execute the complete test suite:

```powershell
.\mvnw clean test
```

The test strategy includes:

- Service unit tests.
- Repository tests.
- Controller tests.
- Application context tests.
- PostgreSQL integration tests using Testcontainers.

The last recorded full test execution completed with 53 tests passing. Run the suite again after the latest changes to establish the current verified result.

## 11. Monitoring and Observability

### Actuator endpoints

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Application health |
| `/actuator/info` | Application information |
| `/actuator/metrics` | Application metrics |
| `/actuator/prometheus` | Prometheus metrics |

### Prometheus

Prometheus collects metrics from the Inventory Service at:

```text
http://host.docker.internal:8082/actuator/prometheus
```

### Grafana

Grafana provides an initial Inventory Service monitoring dashboard covering:

- Service availability.
- JVM heap usage.
- Process CPU usage.
- HTTP request rate.
- Average API response time.
- p95 API response time.
- HTTP 4xx errors.
- HTTP 5xx errors.

Centralized monitoring across all OrderFlow services will be completed after the remaining services are implemented.

## 12. Documentation

Detailed engineering documentation is available in the repository's `docs` directory.

| Document | Location |
|---|---|
| Architecture | `docs/architecture/inventory-service-architecture.md` |
| Business Workflows | `docs/architecture/inventory-business-workflows.md` |
| Transactions and Concurrency | `docs/architecture/transaction-and-concurrency.md` |
| Logging and Observability | `docs/architecture/logging-and-observability.md` |
| REST API | `docs/api/inventory-api-documentation.md` |
| Database Design | `docs/database/inventory-database-design.md` |
| Flyway Migrations | `docs/database/flyway-migrations.md` |

## 13. Current Implementation Status

**Implemented:**
- Inventory management APIs.
- Stock reservation lifecycle.
- Transaction and concurrency controls.
- PostgreSQL persistence and Flyway migrations.
- Automated tests.
- Structured logging and correlation IDs.
- Initial Prometheus and Grafana integration.

**Planned at platform level:**
- Order Service integration.
- Kafka-based event-driven communication.
- Saga orchestration and compensation.
- Distributed tracing.
- Centralized monitoring and alerting.
- End-to-end and load testing.

## 14. Engineering Focus

This service demonstrates practical backend engineering concepts, including:

- REST API design.
- Layered application architecture.
- Database transaction management.
- SQL concurrency control.
- Idempotent operations.
- PostgreSQL constraints and indexing.
- Automated testing with Testcontainers.
- Application observability.

---

**Project:** OrderFlow – Enterprise E-commerce Microservices Platform

**Service:** Inventory Service

**Status:** Core functionality implemented; platform integration and further production hardening planned.