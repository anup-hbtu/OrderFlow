# OrderFlow – Enterprise E-Commerce Microservices Platform

**Building a production-oriented e-commerce backend using Java, Spring Boot, PostgreSQL, Apache Kafka and modern backend engineering practices.**

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.2-brightgreen)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL-blue)
![Architecture](https://img.shields.io/badge/Architecture-Microservices-purple)
![Status](https://img.shields.io/badge/Project-In%20Progress-yellow)

## 1. Project Overview

OrderFlow is an enterprise-style e-commerce microservices platform designed to demonstrate practical backend engineering concepts and distributed system design.

The project focuses on building independently deployable services with clear business responsibilities, reliable database operations, transaction management, concurrency control and observability.

Rather than implementing only basic CRUD operations, the project explores real-world engineering challenges such as inventory overselling, duplicate requests, database consistency, inter-service communication and distributed transaction coordination.

## 2. Architecture

The platform is being developed incrementally using independently deployable microservices.

```text
                 Client Applications
                         |
                         v
                  API Gateway
                 (Planned)
                         |
             +-----------+-----------+
             |                       |
             v                       v
       Product Service         Order Service
          (Java)                 (Planned)
             |                       |
             v                       v
         PostgreSQL              Inventory Service
                                    |
                                    v
                                PostgreSQL

                  Apache Kafka
                    (Planned)
```

The architecture diagram represents the intended platform direction. Not all components are implemented or integrated yet.

## 3. Technology Stack

| Category | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.1.2 |
| Build Tool | Maven |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Database Migration | Flyway |
| Messaging | Apache Kafka (planned integration) |
| Monitoring | Prometheus |
| Visualization | Grafana |
| Application Metrics | Spring Boot Actuator, Micrometer |
| Logging | Structured JSON Logging |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Integration Testing | Testcontainers |
| Containerization | Docker, Docker Compose |
| Version Control | Git, GitHub |

## 4. Microservices

### Product Service

**Responsibility:** Product catalogue management.

Implemented capabilities include:

- Product CRUD operations.
- Dynamic filtering.
- Pagination and sorting.
- Soft deletion.
- Request validation.
- DTO-based API design.
- Centralized exception handling.
- PostgreSQL persistence.
- Flyway database migrations.
- Automated testing.

### Inventory Service

**Responsibility:** Stock management and reservation lifecycle.

Implemented capabilities include:

- Inventory creation and retrieval.
- Stock addition.
- Stock reservation.
- Reservation confirmation.
- Reservation release.
- Atomic SQL updates.
- Idempotent reservation handling.
- Pessimistic locking.
- PostgreSQL integrity constraints.
- Flyway migrations.
- Structured JSON logging.
- Correlation ID tracking.
- Actuator and Prometheus metrics.
- Initial Grafana dashboard.

Detailed documentation: [`inventory-service/README.md`](inventory-service/README.md)

### Order Service

**Responsibility:** Order lifecycle management.

**Status:** Planned.

The service will coordinate order creation, inventory reservation and order state transitions.

## 5. Engineering Concepts

The project emphasizes practical implementation of the following concepts:

| Concept | Application |
|---|---|
| Layered Architecture | Separation of controller, service and repository responsibilities |
| Transaction Management | Spring-managed database transactions |
| Concurrency Control | Atomic SQL updates and pessimistic locking |
| Idempotency | Duplicate reservation prevention |
| Database Integrity | PostgreSQL constraints and indexes |
| Schema Evolution | Flyway versioned migrations |
| API Design | REST APIs and DTO-based communication |
| Exception Handling | Centralized REST exception handling |
| Observability | Actuator, Micrometer, Prometheus and Grafana |
| Integration Testing | PostgreSQL Testcontainers |

## 6. Infrastructure and Monitoring

Infrastructure services are managed through Docker Compose.

Current components:

| Component | Port | Purpose |
|---|---:|---|
| PostgreSQL | 5433 | Application database |
| Prometheus | 9090 | Metrics collection |
| Grafana | 3000 | Metrics visualization |

Inventory Service currently exposes metrics through:

`http://localhost:8082/actuator/prometheus`

The initial Grafana dashboard includes service availability, JVM heap, CPU, HTTP request rate, response latency and HTTP error metrics.

Centralized monitoring across all microservices will be completed after the services are implemented.

## 7. Repository Structure

```text
OrderFlow/
│
├── docs/
│   ├── api/
│   ├── architecture/
│   └── database/
│
├── infrastructure/
│   ├── monitoring/
│   │   └── prometheus/
│   │       └── prometheus.yml
│   ├── .env.example
│   └── docker-compose.yml
│
├── product-service/
│
├── inventory-service/
│   └── README.md
│
├── .gitignore
└── README.md
```

## 8. Project Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Product Service implementation | Core implementation complete |
| 2 | Inventory Service implementation | Core implementation complete |
| 3 | Inventory documentation | In progress |
| 4 | Order Service implementation | Planned |
| 5 | Inter-service REST communication | Planned |
| 6 | Kafka event-driven communication | Planned |
| 7 | Saga pattern and compensation | Planned |
| 8 | API Gateway and security | Planned |
| 9 | Centralized observability and alerting | Partially implemented |
| 10 | Dockerized microservices deployment | Planned |
| 11 | End-to-end and load testing | Planned |

## 9. Getting Started

### Prerequisites

- Java 25
- Docker Desktop
- Git
- Maven

### Start infrastructure

From the `infrastructure` directory:

```powershell
docker compose up -d
```

Configure the local environment using `.env.example` as a reference. Keep actual credentials in the ignored `.env` file.

### Start Inventory Service

From the `inventory-service` directory:

```powershell
.\mvnw spring-boot:run
```

Health endpoint:

```text
http://localhost:8082/actuator/health
```

See the individual service README files for detailed setup instructions.

## 10. Engineering Documentation

The `docs/` directory contains detailed engineering documentation covering:

- Service architecture.
- Business workflows.
- Transaction management.
- Concurrency and idempotency.
- Logging and observability.
- REST API specifications.
- Database design.
- Flyway migrations.

## 11. Project Objective

The objective of OrderFlow is to build a realistic backend engineering portfolio project that demonstrates the ability to:

- Design and implement Spring Boot microservices.
- Build reliable REST APIs.
- Handle database transactions and concurrency.
- Design idempotent business operations.
- Work with relational databases and schema migrations.
- Implement event-driven communication.
- Troubleshoot distributed application failures.
- Monitor application health and performance.
- Write meaningful automated tests.
- Document engineering decisions and trade-offs.

---

**Project:** OrderFlow – Enterprise E-Commerce Microservices Platform

**Development Status:** In Progress

**Primary Stack:** Java 25 | Spring Boot 4.1.2 | PostgreSQL | Docker | Prometheus | Grafana