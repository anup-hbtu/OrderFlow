# OrderFlow â€” Platform Architecture Overview

> Platform-level guide to the currently implemented Product and Inventory services, their responsibilities, persistence boundaries, and the next integration milestones.

**Project:** OrderFlow â€” enterprise e-commerce microservices learning platform
**Technology baseline:** Java 25 Â· Spring Boot 4.1.2 Â· Maven Â· PostgreSQL 16
**Documentation status:** Based on the Product Service README and Inventory Service engineering notes available on 13 December 2026. Re-run tests and inspect the current checkout before treating historical test counts or runtime observations as current.

---

## 1. Purpose and scope

OrderFlow is being developed incrementally. This document gives reviewers one platform-level view of the implemented business capabilities without implying that the complete e-commerce workflow is already integrated.

The current documented business services are:

- **Product Service** â€” owns the product catalogue and product lifecycle.
- **Inventory Service** â€” owns stock quantities and reservation lifecycle.

The Order Service, upstream/downstream service integration, and event-driven order workflow are future milestones in the available engineering records.

## 2. High-level architecture

```mermaid
flowchart TB
    Client["API client<br/>Postman / PowerShell / Swagger"]
    Product["Product Service<br/>Spring Boot Â· Port 8080*<br/>Catalogue ownership"]
    Inventory["Inventory Service<br/>Spring Boot Â· Port 8082<br/>Stock and reservation ownership"]

    ProductDB[("PostgreSQL<br/>Product catalogue persistence")]
    InventorySchema[("PostgreSQL<br/>inventory schema")]

    Client -->|"HTTP / JSON"| Product
    Client -->|"HTTP / JSON"| Inventory
    Product -->|"JPA / SQL"| ProductDB
    Inventory -->|"JPA / atomic SQL / Flyway"| InventorySchema

    Order["Order Service<br/>Future"]
    Integration["Service integration / events<br/>Future"]

    Order -. "not implemented in available evidence" .-> Product
    Order -. "not implemented in available evidence" .-> Inventory
    Product -. "no active integration documented" .-> Inventory
    Inventory -. "no active integration documented" .-> Integration
```

\* The Product README uses port 8080 in its Swagger examples but explicitly says to use the configured port if it differs. Confirm `product-service/src/main/resources/application.yaml` before relying on that port. Inventory Service is documented on port 8082.

**Important:** The diagram shows two independently owned service persistence paths. The available Inventory notes identify an `inventory` schema in the OrderFlow PostgreSQL database and explicitly state that `product_id` is a logical reference, not a cross-service database foreign key. Confirm the Product Service schema and current Compose topology from the checkout before documenting exact physical database/schema separation.

## 3. Service responsibilities and boundaries

| Concern | Product Service | Inventory Service |
|---|---|---|
| Business ownership | Product catalogue and product lifecycle | Stock and reservations |
| Main data | Product name, description, price, SKU, active status, audit timestamps | Product ID reference, on-hand quantity, reserved quantity, reservation records |
| API examples | `POST /api/products`, `GET /api/products`, `GET /api/products/{id}`, `PUT /api/products/{id}`, `DELETE /api/products/{id}` | `POST /api/inventory`, `GET /api/inventory/{productId}`, `PATCH /api/inventory/{productId}/stock`, reservation create/confirm/release endpoints |
| Query/business capabilities | JPA Specifications, filters, pagination, sorting, SKU uniqueness, soft deletion | Atomic stock changes, reservation state transitions, pessimistic locking for reservation lifecycle |
| Persistence approach | Spring Data JPA, PostgreSQL, Flyway | Spring Data JPA, PostgreSQL, Flyway |
| Known testing evidence | Last Product README record: 79 tests passing; selected H2-backed persistence tests | Part 3 record dated 12 Dec 2026: 53 tests passing, including PostgreSQL Testcontainers integration tests |
| Integration status | No active Inventory integration documented | No active Product lookup or Order Service integration documented |

### 3.1 Product Service

Product Service is the catalogue authority. Its documented features include:

- Product create, retrieve, update, and soft delete.
- Request validation and duplicate SKU checks.
- Dynamic search through Spring Data JPA Specifications.
- Database-backed pagination and sorting, with a maximum page size and sort-field allowlist.
- A stable product-ID tie-breaker for deterministic ordering.
- DTO-based API contracts and centralized error responses.
- PostgreSQL persistence with Flyway migrations.

Soft deletion marks a product inactive rather than physically deleting its row. The README notes that list queries do not automatically exclude inactive products; clients can filter with `active=true`.

### 3.2 Inventory Service

Inventory Service is the stock authority. Its documented capabilities include:

- One inventory record per `product_id`.
- On-hand and reserved quantities.
- Stock addition and reservation quantity changes using conditional or arithmetic database updates.
- Reservation states: `RESERVED`, `CONFIRMED`, and `RELEASED`.
- Pessimistic locking when loading a reservation for confirmation or release.
- REST controllers, request/response DTOs, validation, and centralized exception mapping.
- PostgreSQL persistence using the `inventory` schema and Flyway.
- PostgreSQL Testcontainers integration tests in the latest Part 3 record.

The core stock invariant is:

```text
available_quantity = on_hand_quantity - reserved_quantity
```

The documented database constraints protect non-negative quantities and prevent reserved quantity from exceeding on-hand quantity.

## 4. Critical data ownership rule

**Product catalogue data and sellable stock are different business concepts.**

Product Service owns catalogue attributes such as name, description, SKU, and price. Inventory Service owns on-hand quantity, reserved quantity, and reservation state.

The Product README includes a `quantity` field in its Product entity. With the later Inventory Service ownership model, this field must not be described as the authoritative, concurrency-safe stock ledger. Treat it as a legacy/catalogue-side field unless the implementation is deliberately migrated or clarified.

Inventory stores `product_id` as a logical reference to the Product Service identifier. The engineering notes explicitly state that there is no cross-service database foreign key. This avoids coupling one service's schema lifecycle to another service's database internals.

Consequences:

1. An Inventory row does not, by itself, prove that the referenced Product exists.
2. Cross-service product validation is an integration concern still to be designed and implemented.
3. Do not join Product and Inventory tables directly as if they were one shared service-owned data model.
4. Do not claim that Product and Inventory currently synchronize automatically.

## 5. Inventory reservation lifecycle

```mermaid
stateDiagram-v2
    [*] --> RESERVED: reserve stock
    RESERVED --> CONFIRMED: confirm reservation
    RESERVED --> RELEASED: release reservation
    CONFIRMED --> [*]
    RELEASED --> [*]
```

- `RESERVED`: stock is held for an order; available quantity decreases while on-hand quantity remains unchanged.
- `CONFIRMED`: the reservation is consumed; both on-hand and reserved quantities decrease.
- `RELEASED`: the hold is cancelled; reserved quantity decreases while on-hand quantity remains unchanged.
- `CONFIRMED` and `RELEASED` are terminal states in the documented model. Reprocessing a terminal reservation is rejected.

Example:

| Event | On-hand | Reserved | Available |
|---|---:|---:|---:|
| Initial stock | 100 | 0 | 100 |
| Reserve 10 | 100 | 10 | 90 |
| Confirm 10 | 90 | 0 | 90 |
| Reserve 5 | 90 | 5 | 85 |
| Release 5 | 90 | 0 | 90 |

## 6. API surface documented so far

### Product Service

| Method | Endpoint | Purpose | Success |
|---|---|---|---|
| POST | `/api/products` | Create a product | 201 |
| GET | `/api/products` | Search/list products | 200 |
| GET | `/api/products/{id}` | Retrieve one product | 200 |
| PUT | `/api/products/{id}` | Update a product | 200 |
| DELETE | `/api/products/{id}` | Soft-delete/deactivate a product | 204 |

### Inventory Service

| Method | Endpoint | Purpose | Success |
|---|---|---|---|
| POST | `/api/inventory` | Create inventory for a product | 201 |
| GET | `/api/inventory/{productId}` | Retrieve inventory | 200 |
| PATCH | `/api/inventory/{productId}/stock` | Add stock | 200 |
| POST | `/api/inventory/reservations` | Create a reservation | 201 |
| POST | `/api/inventory/reservations/{reservationId}/confirm` | Confirm a reservation | 200 |
| POST | `/api/inventory/reservations/{reservationId}/release` | Release a reservation | 200 |
| GET | `/actuator/health` | Application health | 200 when healthy |

The API tables summarize the documented contracts. Check the service controllers and current README files before treating them as an exhaustive, versioned API specification.

## 7. Persistence and local development topology

The engineering notes document an OrderFlow PostgreSQL container with host port `5433` mapped to container port `5432`. Inventory Service connects to database `orderflow` and uses schema `inventory`.

A separate ResolveAI PostgreSQL container uses host port `5432`. Keep the two local projects separate.

**Safety rules:**

- Start only the OrderFlow PostgreSQL service when needed.
- Do not stop, reset, or modify the ResolveAI database as part of OrderFlow work.
- Do not run `docker compose down -v` or delete persistent volumes as routine troubleshooting.
- Keep local credentials in the ignored `infrastructure/.env`; commit placeholders only in `.env.example`.
- Treat applied Flyway migrations as immutable. Add a new migration for a schema change rather than editing an already-applied migration.

## 8. Observability currently documented

Inventory Service has a documented observability milestone:

- Structured JSON console logging in Logstash-compatible format.
- An inbound `X-Correlation-ID` filter.
- Accepts a valid caller-provided ID; generates a UUID when the header is missing or invalid.
- Places the effective ID in SLF4J MDC.
- Returns the effective ID in the response header.
- Removes MDC state in a `finally` block to prevent servlet-thread context leakage.

A correlation ID is a log-search key; it is not distributed tracing. The available Part 3 notes list outgoing Order Service propagation, asynchronous MDC propagation, OpenTelemetry tracing, centralized log storage, dashboards, and alerts as pending.

Do not claim that a complete distributed observability platform is already implemented based only on the Inventory Service logging work.

## 9. Verification evidence and limitations

| Service | Latest evidence in the available documents | Limitation |
|---|---|---|
| Product Service | README reports 79 tests, with 0 failures, 0 errors, and 0 skipped at its last recorded run | Selected persistence tests use H2; the README says this is not a Testcontainers PostgreSQL suite |
| Inventory Service | Part 3 snapshot dated 12 Dec 2026 reports 53 tests, with 0 failures, 0 errors, and 0 skipped | Re-run the suite in the current checkout; a historical green run is not proof of the current working tree |

Inventory Part 3 records PostgreSQL Testcontainers integration tests in the 53-test suite. The same notes record structured logging and inbound correlation-ID checks. They explicitly leave outgoing propagation, async MDC propagation, tracing, centralized log storage, dashboards, and alerts pending.

## 10. Current implementation versus roadmap

### Implemented in the documented services

- Product catalogue REST API and lifecycle.
- Product search, filtering, pagination, and sorting.
- Inventory REST API and stock lifecycle.
- Reservation creation, confirmation, and release.
- Service-owned persistence and Flyway-managed schema evolution.
- Automated tests for both services.
- Inventory structured JSON logging and inbound correlation IDs.

### Future integration milestones

1. **Product reference validation:** define how Inventory verifies that a `product_id` exists without a cross-service database foreign key.
2. **Order Service:** introduce order creation and lifecycle management.
3. **Order-to-Inventory workflow:** define reservation creation, confirmation, and release orchestration.
4. **Reliable inter-service communication:** choose synchronous API calls, asynchronous events, or a deliberate combination.
5. **Idempotency:** define safe retry behavior for order and reservation commands.
6. **Distributed tracing and propagation:** propagate correlation/trace context across service boundaries.
7. **Operational hardening:** define metrics, dashboards, alerts, deployment, secrets, and PostgreSQL-backed verification for each service.

These are proposed sequencing priorities, not claims that the work is already present.

## 11. Suggested repository documentation layout

```text
OrderFlow/
â”œâ”€â”€ README.md
â”œâ”€â”€ docs/
â”‚   â”œâ”€â”€ architecture/
â”‚   â”‚   â”œâ”€â”€ orderflow-platform-architecture.md
â”‚   â”‚   â”œâ”€â”€ product-service-architecture.md
â”‚   â”‚   â”œâ”€â”€ product-business-workflows.md
â”‚   â”‚   â”œâ”€â”€ product-transaction-and-data-integrity.md
â”‚   â”‚   â”œâ”€â”€ inventory-service-architecture.md
â”‚   â”‚   â”œâ”€â”€ inventory-business-workflows.md
â”‚   â”‚   â””â”€â”€ transaction-and-concurrency.md
â”‚   â”œâ”€â”€ api/
â”‚   â”‚   â”œâ”€â”€ product-api-documentation.md
â”‚   â”‚   â””â”€â”€ inventory-api-documentation.md
â”‚   â””â”€â”€ database/
â”‚       â”œâ”€â”€ product-database-design.md
â”‚       â”œâ”€â”€ product-flyway-migrations.md
â”‚       â”œâ”€â”€ inventory-database-design.md
â”‚       â””â”€â”€ flyway-migrations.md
â”œâ”€â”€ product-service/
â”œâ”€â”€ inventory-service/
â””â”€â”€ infrastructure/
```

Keep the root README as the short project entry point. It should link to this platform overview and each service README rather than duplicating all service-level implementation detail.

## 12. Source documents and maintenance

This overview was assembled from the Product Service README and the available Inventory Service Part 1, Part 2, and Part 3 engineering records. The Product README predates the later Inventory implementation; its original statement that Inventory was planned is historical and must not override the later Inventory records.

Before updating this overview after a code change:

1. Check the current service source, configuration, and migrations.
2. Re-run the relevant Maven test suites.
3. Update test counts only from fresh output.
4. Verify ports, database names, schemas, endpoints, and Compose service names.
5. Mark integrations as implemented only after both sides and the actual interaction have been verified.
