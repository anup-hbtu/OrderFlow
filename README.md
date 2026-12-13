# OrderFlow – Enterprise E-Commerce Microservices Platform

**Building a production-oriented e-commerce backend using Java, Spring Boot, PostgreSQL, Docker, and modern backend engineering practices.**

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-brightgreen)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Architecture](https://img.shields.io/badge/Architecture-Microservices-purple)
![Status](https://img.shields.io/badge/Project-In%20Progress-yellow)

**Repository:** [github.com/anup-hbtu/OrderFlow](https://github.com/anup-hbtu/OrderFlow)

---

## 1. Project Overview

OrderFlow is an enterprise-style e-commerce microservices platform designed to demonstrate practical backend engineering concepts and distributed system design.

The project is being developed incrementally using independently deployable services with clearly defined business responsibilities.

The primary engineering focus includes:

- Designing maintainable Spring Boot microservices.
- Building reliable REST APIs and DTO-based contracts.
- Managing database transactions and data integrity.
- Handling concurrency and inventory reservation scenarios.
- Preventing duplicate business operations.
- Implementing database schema evolution using Flyway.
- Building automated unit and integration tests.
- Introducing application monitoring and structured logging.
- Exploring event-driven communication and distributed workflows.

OrderFlow is an evolving portfolio project. Implemented capabilities and future platform integrations are explicitly distinguished throughout this documentation.

## 2. Platform Architecture

The platform currently contains two implemented business services: Product Service and Inventory Service.

```mermaid
flowchart TB
    Client["Client Applications<br/>Postman / Swagger / REST Client"]

    Product["Product Service<br/>Java 25 · Spring Boot 4.1.2<br/>Product Catalogue"]
    Inventory["Inventory Service<br/>Java 25 · Spring Boot 4.1.2<br/>Stock & Reservations"]

    ProductDB[("PostgreSQL<br/>Product Persistence")]
    InventoryDB[("PostgreSQL<br/>Inventory Schema")]

    Client -->|"HTTP / JSON"| Product
    Client -->|"HTTP / JSON"| Inventory

    Product -->|"JPA / SQL"| ProductDB
    Inventory -->|"JPA / SQL"| InventoryDB

    Order["Order Service<br/>Planned"]
    Gateway["API Gateway<br/>Planned"]
    Kafka["Apache Kafka<br/>Planned"]

    Gateway -.-> Product
    Gateway -.-> Inventory
    Order -.-> Product
    Order -.-> Inventory
    Order -.-> Kafka
```

**Architecture status:**

- Solid connections represent currently documented service request and persistence paths.
- Dashed connections represent planned platform capabilities.
- Product and Inventory maintain separate business responsibilities.
- No active Product–Inventory or Order Service integration is claimed at this stage.

For the detailed architecture and service boundaries, see:

[OrderFlow Platform Architecture](docs/architecture/orderflow-platform-architecture.md)

## 3. Technology Stack

| Category | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.1.2 |
| Build Tool | Maven |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Database Migration | Flyway |
| Messaging | Apache Kafka – planned integration |
| Monitoring | Prometheus |
| Visualization | Grafana |
| Application Metrics | Spring Boot Actuator / Micrometer |
| Logging | Structured JSON Logging |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Integration Testing | Testcontainers |
| Containerization | Docker, Docker Compose |
| Version Control | Git, GitHub |

## 4. Microservices

### 4.1 Product Service

**Responsibility:** Product catalogue and product lifecycle management.

Implemented capabilities:

- Product creation, retrieval, updating, and soft deletion.
- Dynamic filtering using Spring Data JPA Specifications.
- Database-backed pagination and sorting.
- Sort-field allowlisting and deterministic ordering.
- Request validation and duplicate SKU checks.
- DTO-based API contracts.
- Centralized exception handling.
- PostgreSQL persistence.
- Flyway database migrations.
- Automated unit, MVC, repository, and integration-level tests.

**Last recorded test result:** 79 passing tests in the Product Service README. Re-run the suite to verify the current checkout.

Documentation:

- [Product Service README](product-service/README.md)
- [Product API Documentation](docs/api/product-api-documentation.md)
- [Product Service Architecture](docs/architecture/product-service-architecture.md)
- [Product Business Workflows](docs/architecture/product-business-workflows.md)
- [Product Transaction and Data Integrity](docs/architecture/product-transaction-and-data-integrity.md)
- [Product Database Design](docs/database/product-database-design.md)
- [Product Flyway Migrations](docs/database/product-flyway-migrations.md)
- [Product Logging and Observability](docs/architecture/product-logging-and-observability.md)

### 4.2 Inventory Service

**Responsibility:** Stock management and reservation lifecycle.

Implemented capabilities:

- Inventory creation and retrieval.
- Stock addition.
- Stock reservation.
- Reservation confirmation.
- Reservation release.
- Atomic stock updates.
- Reservation lifecycle validation.
- Pessimistic locking.
- PostgreSQL integrity constraints.
- Flyway database migrations.
- PostgreSQL Testcontainers integration testing.
- Structured JSON logging.
- Incoming correlation ID tracking.
- Spring Boot Actuator and Prometheus metrics.
- Initial Grafana dashboard.

**Last recorded test result:** 53 passing tests in the Inventory Service Part 3 engineering snapshot dated 12 December 2026. Re-run the suite to verify the current checkout.

Documentation:

- [Inventory Service README](inventory-service/README.md)
- [Inventory API Documentation](docs/api/inventory-api-documentation.md)
- [Inventory Service Architecture](docs/architecture/inventory-service-architecture.md)
- [Inventory Business Workflows](docs/architecture/inventory-business-workflows.md)
- [Transaction and Concurrency](docs/architecture/transaction-and-concurrency.md)
- [Inventory Database Design](docs/database/inventory-database-design.md)
- [Inventory Flyway Migrations](docs/database/flyway-migrations.md)

### 4.3 Order Service

**Responsibility:** Order lifecycle management.

**Status:** Planned.

Expected responsibilities:

- Order creation and retrieval.
- Order state transitions.
- Inventory reservation coordination.
- Order cancellation.
- Integration with Product and Inventory services.
- Reliable communication and failure handling.

These capabilities are future development milestones.

## 5. Service Ownership and Data Boundaries

A key architectural principle in OrderFlow is independent business ownership.

| Responsibility | Product Service | Inventory Service |
|---|---|---|
| Product name and description | Owner | Reference only |
| SKU and product price | Owner | Not responsible |
| Product active status | Owner | Not responsible |
| On-hand stock | Not authoritative | Owner |
| Reserved stock | Not responsible | Owner |
| Reservation lifecycle | Not responsible | Owner |

Inventory references a product through its `product_id`. The documented design uses a logical service reference rather than a cross-service database foreign key.

**Important:** The Product entity currently contains a legacy `quantity` field. It should not be treated as the authoritative, concurrency-safe inventory balance.

This separation keeps catalogue management independent from stock reservation and concurrency logic.

## 6. Engineering Concepts

| Concept | Application |
|---|---|
| Layered Architecture | Separation of controller, service, and repository responsibilities |
| Transaction Management | Spring-managed database transactions |
| Concurrency Control | Atomic SQL updates and pessimistic locking |
| Reservation Lifecycle | RESERVED, CONFIRMED, and RELEASED states |
| Idempotency | Duplicate-operation protection and reservation lifecycle safeguards |
| Database Integrity | PostgreSQL constraints and indexes |
| Schema Evolution | Flyway versioned migrations |
| API Design | REST APIs and DTO-based communication |
| Exception Handling | Centralized REST exception handling |
| Observability | Actuator, Micrometer, Prometheus, and Grafana |
| Integration Testing | PostgreSQL Testcontainers |

## 7. Infrastructure and Monitoring

Infrastructure components are managed through Docker Compose.

### Current documented infrastructure

| Component | Port | Purpose |
|---|---:|---|
| PostgreSQL | 5433 | OrderFlow application database |
| Prometheus | 9090 | Metrics collection |
| Grafana | 3000 | Metrics visualization |
| Inventory Service | 8082 | Inventory REST API and Actuator |

Inventory Service metrics endpoint:

```text
http://localhost:8082/actuator/prometheus
```

Inventory Service health endpoint:

```text
http://localhost:8082/actuator/health
```

The initial Grafana dashboard covers:

- Service availability.
- JVM heap usage.
- CPU utilization.
- HTTP request rate.
- Response latency.
- HTTP error metrics.

Monitoring integration across all services, centralized log storage, distributed tracing, and alerting remain future milestones.

## 8. Repository Structure

```text
OrderFlow/
│
├── docs/
│   ├── api/
│   │   ├── product-api-documentation.md
│   │   └── inventory-api-documentation.md
│   │
│   ├── architecture/
│   │   ├── orderflow-platform-architecture.md
│   │   ├── product-service-architecture.md
│   │   ├── product-business-workflows.md
│   │   ├── product-transaction-and-data-integrity.md
│   │   ├── product-logging-and-observability.md
│   │   ├── inventory-service-architecture.md
│   │   ├── inventory-business-workflows.md
│   │   └── transaction-and-concurrency.md
│   │
│   └── database/
│       ├── product-database-design.md
│       ├── product-flyway-migrations.md
│       ├── inventory-database-design.md
│       └── flyway-migrations.md
│
├── infrastructure/
│   ├── monitoring/
│   │   ├── prometheus/
│   │   │   └── prometheus.yml
│   │   └── grafana/
│   ├── .env.example
│   └── docker-compose.yml
│
├── product-service/
│   ├── src/
│   ├── pom.xml
│   └── README.md
│
├── inventory-service/
│   ├── src/
│   ├── pom.xml
│   └── README.md
│
├── .gitignore
└── README.md
```

*This is a logical overview; individual source and configuration files may evolve as the project grows.*

## 9. Getting Started

### Prerequisites

- JDK 25
- Docker Desktop with Docker Compose
- Git
- Maven (or the included Maven Wrapper)

### Step 1 – Clone the repository

```powershell
git clone https://github.com/anup-hbtu/OrderFlow.git
cd OrderFlow
```

### Step 2 – Configure environment variables

Create your local environment file:

```powershell
Copy-Item infrastructure/.env.example infrastructure/.env
```

Update `infrastructure/.env` with local development credentials.

```env
POSTGRES_USER=orderflow
POSTGRES_PASSWORD=replace_with_a_local_password
POSTGRES_DB=orderflow
```

The actual `.env` file is ignored by Git. Never commit real credentials.

### Step 3 – Start infrastructure

Run from the repository root:

```powershell
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml up -d
```

Verify running containers:

```powershell
docker ps
```

OrderFlow PostgreSQL uses host port `5433`, mapped to container port `5432`.

To stop the Compose services without deleting persistent database data:

```powershell
docker compose --env-file infrastructure/.env -f infrastructure/docker-compose.yml down
```

**Do not use `down -v` unless you intentionally want to delete the database volume and its data.**

### Step 4 – Start Product Service

```powershell
cd product-service
.\mvnw.cmd spring-boot:run
```

Use the configured application port from `application.yaml`.

### Step 5 – Start Inventory Service

Open another terminal:

```powershell
cd inventory-service
.\mvnw.cmd spring-boot:run
```

Inventory Service is documented on port `8082`.

### Step 6 – Verify service health

Inventory Service:

```text
http://localhost:8082/actuator/health
```

Prometheus metrics:

```text
http://localhost:8082/actuator/prometheus
```

Refer to each service README for its detailed configuration, API testing, and troubleshooting instructions.

## 10. Running Tests

### Product Service

```powershell
cd product-service
.\mvnw.cmd clean test
```

Generate the JaCoCo report:

```powershell
.\mvnw.cmd clean verify
```

### Inventory Service

```powershell
cd inventory-service
.\mvnw.cmd clean test
```

Run the tests after code changes rather than relying on historical test counts.

## 11. Project Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Product Service implementation | Core implementation complete |
| 2 | Inventory Service implementation | Core implementation complete |
| 3 | Service-level engineering documentation | In progress |
| 4 | Platform architecture and repository documentation | In progress |
| 5 | Order Service implementation | Planned |
| 6 | Product–Inventory–Order integration | Planned |
| 7 | Kafka event-driven communication | Planned |
| 8 | Saga pattern and compensation | Planned |
| 9 | API Gateway and security | Planned |
| 10 | Centralized observability and alerting | Partially implemented |
| 11 | Containerized microservices deployment | Planned |
| 12 | End-to-end and load testing | Planned |

## 12. Engineering Documentation

The `docs/` directory contains detailed implementation and engineering documentation.

**Platform Architecture**
- [OrderFlow Platform Architecture](docs/architecture/orderflow-platform-architecture.md)

**Product Service**
- [API Documentation](docs/api/product-api-documentation.md)
- [Architecture](docs/architecture/product-service-architecture.md)
- [Business Workflows](docs/architecture/product-business-workflows.md)
- [Transaction and Data Integrity](docs/architecture/product-transaction-and-data-integrity.md)
- [Logging and Observability](docs/architecture/product-logging-and-observability.md)
- [Database Design](docs/database/product-database-design.md)
- [Flyway Migrations](docs/database/product-flyway-migrations.md)

**Inventory Service**
- [API Documentation](docs/api/inventory-api-documentation.md)
- [Architecture](docs/architecture/inventory-service-architecture.md)
- [Business Workflows](docs/architecture/inventory-business-workflows.md)
- [Transaction and Concurrency](docs/architecture/transaction-and-concurrency.md)
- [Database Design](docs/database/inventory-database-design.md)
- [Flyway Migrations](docs/database/flyway-migrations.md)

## 13. Project Objective

The objective of OrderFlow is to build a realistic backend engineering portfolio project that demonstrates the ability to:

- Design and implement Spring Boot microservices.
- Build reliable and maintainable REST APIs.
- Handle database transactions and concurrency.
- Design safe stock reservation operations.
- Work with relational databases and schema migrations.
- Implement event-driven communication.
- Troubleshoot application and distributed-system failures.
- Monitor application health and performance.
- Write meaningful automated tests.
- Document engineering decisions and trade-offs.

---

**Project:** OrderFlow – Enterprise E-Commerce Microservices Platform

**Development Status:** In Progress

**Primary Stack:** Java 25 | Spring Boot 4.1.2 | PostgreSQL | Docker | Prometheus | Grafana

*Built as an evolving backend engineering project to explore practical service design, persistence, API contracts, testing, concurrency, observability, and production-oriented engineering trade-offs.*
