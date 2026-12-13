# Inventory Service – Architecture Documentation

## 1. Overview

The Inventory Service is a core component of the OrderFlow microservices platform.

It is responsible for maintaining product stock, tracking reserved quantities, and managing stock reservations throughout the order lifecycle.

The service ensures inventory consistency and prevents overselling through database-level constraints, atomic SQL operations, transaction management, and pessimistic locking.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java 25 |
| Framework | Spring Boot 4.1.2 |
| Build Tool | Maven |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Database Migration | Flyway |
| Validation | Jakarta Bean Validation |
| Monitoring | Spring Boot Actuator |
| Metrics | Micrometer Prometheus |
| Visualization | Grafana |
| Logging | Structured JSON Logging |
| Testing | JUnit 5, Mockito, Spring Boot Test, Testcontainers |

## 3. Architectural Style

The service follows a layered architecture.

Each layer has a specific responsibility:

- Controller Layer: Handles HTTP requests and responses.
- Service Layer: Implements business logic and transaction boundaries.
- Repository Layer: Handles database operations.
- Entity Layer: Represents persistent database objects.
- DTO Layer: Controls request and response data.
- Exception