# Inventory Service – Database Design

## 1. Overview

The Inventory Service uses PostgreSQL 16 as its primary relational database.

It maintains product stock and reservation information within a dedicated PostgreSQL schema named `inventory`.

The database design focuses on:

- Maintaining accurate stock quantities.
- Tracking stock reserved for orders.
- Preventing negative inventory.
- Preventing duplicate reservations.
- Supporting efficient reservation lookups.
- Maintaining creation and update timestamps.

Database schema changes are managed through Flyway migrations.

## 2. Database Configuration

| Property | Value |
|---|---|
| Database | PostgreSQL |
| Version | 16 |
| Database name | orderflow |
| Schema | inventory |
| Host port | 5433 |
| JDBC driver | PostgreSQL JDBC |
| ORM | Hibernate / Spring Data JPA |
| Migration tool | Flyway |

JDBC connection:

```text
jdbc:postgresql://localhost:5433/orderflow
```

The database runs inside Docker, while Inventory Service currently runs directly on the Windows host.

## 3. Database Schema

The Inventory Service maintains two primary tables:

1. `inventory`
2. `inventory_reservations`

### 3.1 Inventory Table

**Purpose:** Stores the current stock information for each product.

Table: `inventory.inventory`

| Column | Data Type | Constraints | Description |
|---|---|---|---|
| id | BIGINT | Primary key, identity | Unique inventory record ID |
| product_id | BIGINT | NOT NULL, UNIQUE | Product identifier |
| on_hand_quantity | BIGINT | NOT NULL, DEFAULT 0 | Total physical stock |
| reserved_quantity | BIGINT | NOT NULL, DEFAULT 0 | Stock reserved for orders |
| created_at | TIMESTAMPTZ | NOT NULL | Creation timestamp |
| updated_at | TIMESTAMPTZ | NOT NULL | Last update timestamp |

### Business calculations

Available stock is calculated as:

```text
Available Quantity = On-hand Quantity - Reserved Quantity
```

Example:

```text
On-hand Quantity : 100
Reserved Quantity: 20
---------------------
Available Quantity: 80
```

The service calculates available quantity rather than maintaining it as a separate database column.

### 3.2 Inventory Reservations Table

**Purpose:** Stores reservation information associated with orders and products.

Table: `inventory.inventory_reservations`

| Column | Data Type | Constraints | Description |
|---|---|---|---|
| id | BIGINT | Primary key, identity | Unique reservation ID |
| order_id | BIGINT | NOT NULL | Associated order ID |
| product_id | BIGINT | NOT NULL | Associated product ID |
| quantity | BIGINT | NOT NULL | Reserved quantity |
| status | VARCHAR(20) | NOT NULL, DEFAULT RESERVED | Reservation lifecycle status |
| created_at | TIMESTAMPTZ | NOT NULL | Creation timestamp |
| updated_at | TIMESTAMPTZ | NOT NULL | Last update timestamp |

Supported reservation statuses:

- RESERVED
- CONFIRMED
- RELEASED

The unique constraint on `(order_id, product_id)` ensures that one order cannot create multiple reservation records for the same product.

## 4. Entity Relationship

The logical relationship between the tables is:

```text
+-------------------------+
|        inventory        |
+-------------------------+
| PK id                   |
| UQ product_id           |
|    on_hand_quantity     |
|    reserved_quantity    |
|    created_at           |
|    updated_at           |
+-------------------------+
             |
             | Logical association
             | through product_id
             |
+-------------------------------+
|    inventory_reservations     |
+-------------------------------+
| PK id                         |
|    order_id                   |
|    product_id                 |
|    quantity                   |
|    status                     |
|    created_at                 |
|    updated_at                 |
+-------------------------------+
```

**Important:** The current schema does not define a physical foreign key between these tables. The product and order identifiers are maintained as identifiers owned by other services.

The association is maintained through application-level business logic.

## 5. Database Constraints

Database constraints provide an additional layer of data integrity.

### 5.1 Inventory Constraints

```sql
CONSTRAINT chk_inventory_on_hand_non_negative
CHECK (on_hand_quantity >= 0);

CONSTRAINT chk_inventory_reserved_non_negative
CHECK (reserved_quantity >= 0);

CONSTRAINT chk_inventory_reserved_not_exceed_on_hand
CHECK (reserved_quantity <= on_hand_quantity);
```

These constraints guarantee:

- Physical stock cannot become negative.
- Reserved stock cannot become negative.
- Reserved stock cannot exceed on-hand stock.

### 5.2 Reservation Constraints

```sql
CONSTRAINT chk_reservation_quantity_positive
CHECK (quantity > 0);

CONSTRAINT chk_reservation_status
CHECK (status IN ('RESERVED', 'CONFIRMED', 'RELEASED'));
```

### 5.3 Unique Product Constraint

The inventory table has a unique constraint on `product_id`.

This ensures that each product has only one inventory record.

### 5.4 Unique Reservation Constraint

```sql
ALTER TABLE inventory.inventory_reservations
ADD CONSTRAINT uk_reservation_order_product
UNIQUE (order_id, product_id);
```

This constraint is also used by the idempotent reservation insertion logic.

## 6. Database Indexes

Indexes improve the performance of frequently executed queries.

The reservation table includes:

| Index | Column | Purpose |
|---|---|---|
| Primary key index | id | Reservation lookup |
| Unique index | order_id, product_id | Duplicate prevention |
| idx_inventory_reservations_product_id | product_id | Product reservation lookup |
| idx_inventory_reservations_order_id | order_id | Order reservation lookup |
| idx_inventory_reservations_status | status | Reservation status filtering |

The inventory table also benefits from the unique index on `product_id`.

Indexes should be reviewed against actual query patterns and execution plans as the application grows.

## 7. Important Database Operations

### 7.1 Retrieve Inventory

```sql
SELECT *
FROM inventory.inventory
WHERE product_id = 101;
```

### 7.2 Add Stock

```sql
UPDATE inventory.inventory
SET on_hand_quantity = on_hand_quantity + :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId;
```

### 7.3 Reserve Stock

```sql
UPDATE inventory.inventory
SET reserved_quantity = reserved_quantity + :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND on_hand_quantity - reserved_quantity >= :quantity;
```

### 7.4 Confirm Reservation

```sql
UPDATE inventory.inventory
SET on_hand_quantity = on_hand_quantity - :quantity,
    reserved_quantity = reserved_quantity - :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND reserved_quantity >= :quantity
  AND on_hand_quantity >= :quantity;
```

### 7.5 Release Reservation

```sql
UPDATE inventory.inventory
SET reserved_quantity = reserved_quantity - :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND reserved_quantity >= :quantity;
```

These statements illustrate the business operations. Refer to the actual repository SQL for the authoritative implementation.

## 8. Timestamp Management

The entities use Hibernate timestamp annotations:

- `@CreationTimestamp`
- `@UpdateTimestamp`

Timestamp fields use `OffsetDateTime` in Java and `TIMESTAMPTZ` in PostgreSQL.

Native SQL updates explicitly set `updated_at = CURRENT_TIMESTAMP` because native updates bypass Hibernate's automatic entity timestamp handling.

## 9. Database Access Architecture

The service uses Spring Data JPA repositories.

### InventoryRepository

Responsible for:

- Retrieving inventory by product ID.
- Checking inventory existence.
- Saving inventory records.
- Adding stock atomically.
- Reserving stock atomically.
- Confirming reservations atomically.
- Releasing reserved stock atomically.

### InventoryReservationRepository

Responsible for:

- Creating reservation records.
- Retrieving reservations by order and product.
- Retrieving reservations by status.
- Performing pessimistic locking.
- Preventing duplicate reservation insertion.

## 10. Database Migration Management

Flyway manages database schema evolution.

Hibernate uses:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
```

This allows Hibernate to validate the entity mapping against the existing schema rather than automatically creating or modifying tables.

The schema is maintained through versioned SQL migration files.

Detailed migration history is documented in:

`docs/database/flyway-migrations.md`

## 11. Database Integrity and Concurrency

The database plays an important role in protecting inventory consistency.

The implementation combines:

- Atomic conditional SQL updates.
- Unique constraints.
- Check constraints.
- Transaction management.
- Pessimistic locking for reservation transitions.

This design helps protect against concurrent stock reservation requests and invalid reservation states.

## 12. Conclusion

The Inventory Service database design separates inventory stock information from individual reservation records.

PostgreSQL constraints protect data integrity, while atomic SQL operations and transaction management maintain stock consistency.

Flyway provides controlled database schema evolution, and Spring Data JPA provides the persistence abstraction used by the application.

**Document status:** Documents the current Inventory Service database design and implemented persistence model.