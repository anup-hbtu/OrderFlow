# OrderFlow – Product Service Architecture

## 1. Overview
Product Service owns product catalogue operations in OrderFlow. It provides REST endpoints for create, retrieve, search, update and soft deletion.

## 2. Technology baseline

| Component | Implementation |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.1.2 |
| Build | Maven Wrapper |
| Web | Spring Web MVC |
| Persistence | Spring Data JPA / Hibernate |
| Validation | Jakarta Bean Validation |
| Database | PostgreSQL 16 |
| Migrations | Flyway |
| API docs | Springdoc OpenAPI |
| Tests | JUnit 5, Spring Boot Test, Mockito, H2 |
| Coverage | JaCoCo |
| Operations dependency | Spring Boot Actuator |

OrderFlow PostgreSQL is exposed on host port `5433`. Product Service has historically used port `8081`; verify the current `application.yaml` before relying on that port.

## 3. Context and service boundary

```mermaid
flowchart TB
  Client["Postman / Swagger / Client"]
  Product["Product Service<br/>REST API"]
  DB[("PostgreSQL<br/>products")]
  Inventory["Inventory Service"]
  Orders["Order Service"]
  Events["Event integration"]

  Client -->|"HTTP / JSON"| Product
  Product -->|"JPA / SQL"| DB
  Product -.->|"future integration"| Inventory
  Orders -.->|"future product lookup"| Product
  Product -.->|"future events"| Events
```

Solid arrows are the implemented request/persistence path. Dashed arrows represent future integration, not active functionality.

**Ownership:** Product Service owns catalogue attributes. The `quantity` field remains in the current Product entity as part of the existing implementation, but stock reservation and concurrency-safe stock operations are not implemented here.

## 4. Layered architecture

```mermaid
flowchart TB
  C["ProductController"] --> S["ProductService"]
  C --> DTO["ProductRequest / ProductResponse / PageResponse"]
  S --> SPEC["ProductSpecification"]
  S --> R["ProductRepository"]
  R --> E["Product entity"]
  E --> DB[("PostgreSQL")]
  C -.-> X["GlobalExceptionHandler"]
  F["Flyway"] --> DB
```

| Component | Responsibility |
|---|---|
| `ProductController` | HTTP routes, parameter binding and response statuses. |
| `ProductRequest` | Incoming record DTO with validation constraints. |
| `ProductResponse` | Outbound product DTO including audit timestamps. |
| `PageResponse` | Page content and pagination metadata. |
| `ProductService` | Business rules, SKU checks, lookups, update, soft delete, filtering, paging, sorting and mapping. |
| `ProductSpecification` | Composable Criteria predicates for optional filters. |
| `ProductRepository` | `JpaRepository<Product, Long>` plus `JpaSpecificationExecutor<Product>`. |
| `Product` | JPA entity mapped to `products`. |
| `GlobalExceptionHandler` | Maps application and request errors to structured API responses. |
| `OpenApiConfig` | OpenAPI configuration. |
| Flyway | Versioned SQL schema management. |

## 5. Request flow

### Create
```mermaid
flowchart TD
  A["POST /api/products"] --> B["Bind ProductRequest"]
  B --> C["@Valid"]
  C --> D{"Valid?"}
  D -- No --> E["400 via exception handler"]
  D -- Yes --> F["ProductService"]
  F --> G["existsBySku"]
  G --> H{"Duplicate?"}
  H -- Yes --> I["409 Conflict"]
  H -- No --> J["Map and save Product"]
  J --> K[("PostgreSQL")]
  K --> L["ProductResponse"]
  L --> M["201 Created"]
```

### Search
```mermaid
flowchart TD
  A["GET /api/products"] --> B["Validate page/size/sort/price range"]
  B --> C["Compose optional Specifications"]
  C --> D["Build Pageable and stable sort"]
  D --> E["Repository findAll(spec, pageable)"]
  E --> F[("PostgreSQL")]
  F --> G["Map to PageResponse"]
  G --> H["200 OK"]
```

## 6. Design choices
- DTOs separate API contracts from persistence entities.
- Constructor injection keeps dependencies explicit and testable.
- JPA Specifications compose optional filters.
- Pagination is bounded to 100 records per page.
- Sort fields are allowlisted.
- `id ASC` is appended as a secondary sort key when needed.
- Soft deletion retains product rows.
- `BigDecimal` represents monetary values.
- Transactions are placed at the service boundary; read methods use read-only transactions.

## 7. Package structure

```text
product-service/src/main/java/com/orderflow/product/
├── ProductServiceApplication.java
├── config/OpenApiConfig.java
├── controller/ProductController.java
├── dto/
│   ├── ApiErrorResponse.java
│   ├── PageResponse.java
│   ├── ProductRequest.java
│   └── ProductResponse.java
├── entity/Product.java
├── exception/
│   ├── GlobalExceptionHandler.java
│   ├── ProductAlreadyExistsException.java
│   └── ProductNotFoundException.java
├── repository/ProductRepository.java
├── service/ProductService.java
└── specification/ProductSpecification.java
```

## 8. Implemented versus planned

Implemented/documented: CRUD, DTOs, validation, SKU checks, Specifications, pagination, sorting, soft delete, exception handling, Flyway history, tests and OpenAPI integration.

Not claimed as implemented by Product Service: inventory reservation, order orchestration, Kafka integration, authentication, API Gateway, service discovery, distributed tracing, centralized logging or PostgreSQL Testcontainers tests.
