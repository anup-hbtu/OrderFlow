# OrderFlow – Product Service Database Design

## 1. Database context

| Property | Recorded value |
|---|---|
| Engine | PostgreSQL 16 |
| Database | `orderflow` |
| Docker container | `orderflow-postgres` |
| Host port | `5433` |
| Container port | `5432` |
| Main table | `products` |
| Schema evolution | Flyway |

Port `5433` is intentional because another local PostgreSQL project uses host port `5432`. Do not stop or modify that other database to operate OrderFlow.

## 2. Product table

The Product entity maps to `products`.

| Field | Java type | Documented database design | Purpose |
|---|---|---|---|
| `id` | `Long` | Generated primary key | Product identifier. |
| `name` | `String` | Required, max 150 | Product name. |
| `description` | `String` | Optional, max 1,000 | Catalogue detail. |
| `price` | `BigDecimal` | `NUMERIC(12,2)` | Monetary value. |
| `sku` | `String` | Required, unique, max 50 | Catalogue business identifier. |
| `quantity` | `Integer` | Required, non-negative | Existing Product field; not the future inventory ledger. |
| `active` | `Boolean` | Required, default true | Soft-delete state. |
| `created_at` | `OffsetDateTime` | `TIMESTAMPTZ` | Creation time. |
| `updated_at` | `OffsetDateTime` | `TIMESTAMPTZ` | Last update time. |

```mermaid
erDiagram
  PRODUCTS {
    BIGINT id PK
    VARCHAR name
    VARCHAR description
    NUMERIC price
    VARCHAR sku UK
    INTEGER quantity
    BOOLEAN active
    TIMESTAMPTZ created_at
    TIMESTAMPTZ updated_at
  }
```

This is a summary of the documented entity design. Confirm exact nullability, defaults, index names and constraint names from the actual migration SQL and PostgreSQL catalog before schema operations.

## 3. Uniqueness and validation
The repository exposes `existsBySku(sku)` and `existsBySkuAndIdNot(sku, id)`. Application checks provide readable business errors; the database unique constraint is the final guard under concurrent writes.

Request-level rules:
- Name required, maximum 150 characters.
- Description optional, maximum 1,000 characters.
- Price positive, maximum 10 integer digits and 2 fractional digits.
- SKU required, maximum 50 characters.
- Quantity non-negative.

## 4. Audit columns
`created_at` and `updated_at` use `OffsetDateTime` / PostgreSQL `TIMESTAMPTZ`.

- `@PrePersist` sets both values at insert.
- `@PreUpdate` refreshes `updated_at`.
- `created_at` is not updated during normal entity updates.

PostgreSQL stores the instant; display offset can depend on session time-zone settings.

## 5. Soft delete
The service changes `active` to false and retains the row. Inactive records can still appear in reads unless the query filters them out. The current list API supports `active=true`.

## 6. Product and Inventory ownership
The existing Product entity contains `quantity`, reflecting the initial catalogue implementation. Inventory Service now owns stock-related workflows such as stock updates and reservations. Do not treat Product `quantity` as a concurrency-safe stock ledger. Any future removal/deprecation requires an agreed migration and compatibility plan.

## 7. Local infrastructure safety
- Local credentials are development-only.
- `infrastructure/.env` should remain ignored by Git.
- `.env.example` must contain placeholders, not secrets.
- Do not run `docker compose down -v` casually; it removes persistent Compose-managed volumes.
- Do not modify the separate ResolveAI PostgreSQL service on host port `5432`.

## 8. Read-only schema inspection

```sql
SELECT table_schema, table_name
FROM information_schema.tables
WHERE table_name = 'products';
```

```sql
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_name = 'products'
ORDER BY ordinal_position;
```

```sql
SELECT indexname, indexdef
FROM pg_indexes
WHERE tablename = 'products';
```
