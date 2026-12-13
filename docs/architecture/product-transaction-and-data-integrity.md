# OrderFlow – Product Service Transactions and Data Integrity

## 1. Transaction boundary
`ProductService` is annotated with `@Transactional`; read methods are explicitly marked `@Transactional(readOnly = true)`.

```text
HTTP request
   |
ProductController
   |
ProductService  <-- transaction boundary
   |
ProductRepository
   |
Hibernate / PostgreSQL
```

The service layer is the use-case boundary. This keeps transaction management out of controllers and allows related persistence work to participate in one transaction.

`readOnly=true` is a transaction hint, not an authorization control or a substitute for database permissions.

## 2. SKU uniqueness

The repository exposes:

```java
boolean existsBySku(String sku);
boolean existsBySkuAndIdNot(String sku, Long id);
```

Create checks `existsBySku`. Update checks `existsBySkuAndIdNot`, excluding the current product ID.

### Concurrent insert race

```text
Request A                  Request B
Check SKU available        Check SKU available
       \                    /
        Both attempt INSERT
                 |
       Database unique constraint
                 |
       Only one insert succeeds
```

The application pre-check improves the normal error path. The database unique constraint is the final integrity guard. A production implementation should translate a constraint race into a controlled `409 Conflict` without exposing database internals. Verify that behaviour against the current exception handler and test it with PostgreSQL.

## 3. Price and quantity
- `price` uses `BigDecimal` with precision 12 and scale 2.
- Request validation requires price greater than zero, up to 10 integer digits and 2 fractional digits.
- `quantity` is an `Integer`; negative values are rejected.

The Product quantity field is part of the original catalogue model. It must not be treated as the authoritative stock ledger once Inventory Service owns stock operations.

## 4. Soft delete
Delete sets `active=false`; it does not physically remove the row.

Expected effects:
- Product identity and catalogue fields remain stored.
- `createdAt` remains unchanged.
- `updatedAt` is refreshed by the update lifecycle callback.
- Queries can still include inactive records unless they explicitly filter them.

Policy questions for future design:
- Can an inactive SKU be reused?
- Should GET by ID return inactive products?
- Should list default to active products only?
- Is reactivation supported?
- How are historical order snapshots retained?

## 5. Audit timestamps
`createdAt` and `updatedAt` use `OffsetDateTime` and map to PostgreSQL `TIMESTAMPTZ`.

- `@PrePersist` sets both timestamps before insert.
- `@PreUpdate` refreshes `updatedAt`.
- `createdAt` is non-updatable for normal entity updates.

Persistence tests use `saveAndFlush()` where they need SQL execution and lifecycle callbacks to occur before assertions. For stronger determinism, an injected `Clock` is preferable to timing sleeps.

## 6. Database integrity
The documented entity design includes:
- Generated primary key `id`.
- Unique `sku`.
- Required name, price, SKU, quantity, active state and audit timestamps.
- Length and numeric precision constraints aligned with request validation.

Inspect the actual Flyway SQL and live PostgreSQL catalog before treating this as a complete list of every index and constraint.

## 7. Hardening checklist
1. Add a concurrent duplicate-SKU test against PostgreSQL.
2. Verify constraint-violation translation to a stable 409 response.
3. Decide inactive-SKU reuse policy.
4. Define inactive visibility for GET and list.
5. Use a deterministic `Clock` for audit timestamp tests.
6. Add PostgreSQL migration tests from an empty database.
7. Keep Product catalogue quantity separate from the Inventory ledger.
