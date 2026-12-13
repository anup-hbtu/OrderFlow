# Inventory Service – Transaction Management and Concurrency

## 1. Overview

Inventory management is a concurrency-sensitive operation. Multiple orders may attempt to reserve stock for the same product simultaneously.

Without proper concurrency control, the application could reserve more stock than is actually available, resulting in overselling.

The Inventory Service addresses these problems using:

- Spring transaction management.
- Atomic SQL updates.
- PostgreSQL constraints.
- Unique constraints for reservation idempotency.
- Pessimistic locking for reservation state transitions.

This document explains how these mechanisms work together.

## 2. Transaction Management with Spring

The Inventory Service uses Spring's `@Transactional` annotation to define transaction boundaries.

A transaction groups multiple database operations into one logical unit of work.

### Example

```java
@Transactional
public ReservationResponse reserveStock(
        Long orderId,
        Long productId,
        Long quantity) {

    // Insert reservation.
    // Reserve stock.
    // Return reservation details.
}
```

The important principle is atomicity:

**Either all required database changes succeed, or the transaction rolls back.**

For example, if a reservation record is inserted but sufficient stock is unavailable, an exception is thrown and the transaction is rolled back.

The reservation insertion is therefore not committed independently of the stock update.

### Read-only transactions

Read operations use:

```java
@Transactional(readOnly = true)
```

This communicates that the operation is not intended to modify persistent data and can allow persistence-provider optimizations.

## 3. Preventing Overselling with Atomic SQL Updates

### The problem

Assume a product has:

- On-hand quantity: 10
- Reserved quantity: 0
- Available quantity: 10

Two orders arrive simultaneously:

- Order A requests 7 units.
- Order B requests 6 units.

A naive implementation might:

1. Read available stock.
2. Check whether the requested quantity is available.
3. Update the reserved quantity.

Both requests could read the same initial stock before either update is committed.

This creates a race condition.

### Our solution

The Inventory Service uses a conditional atomic database update.

Conceptually, the reservation operation is:

```sql
UPDATE inventory
SET reserved_quantity = reserved_quantity + :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND on_hand_quantity - reserved_quantity >= :quantity;
```

The database evaluates the condition as part of the update.

The operation returns the number of affected rows:

- `1`: Stock was successfully reserved.
- `0`: The update condition was not satisfied, or no matching inventory record existed.

The service subsequently checks whether the inventory exists to distinguish missing inventory from insufficient stock.

### Concurrent execution example

Initial stock:

```text
On-hand quantity: 10
Reserved quantity: 0
Available quantity: 10
```

Two requests arrive:

```text
Order A: Reserve 7
Order B: Reserve 6
```

Possible execution:

1. Order A executes the conditional update.
2. PostgreSQL locks the affected row while applying the update.
3. Order A successfully reserves 7 units.
4. Order A commits.
5. Order B attempts its update.
6. PostgreSQL evaluates the condition against the updated row.
7. Available quantity is now 3.
8. Order B's condition fails.
9. The update affects zero rows.
10. The service reports insufficient stock.

Final state:

```text
On-hand quantity: 10
Reserved quantity: 7
Available quantity: 3
```

The system prevents the combined reservation of 13 units.

## 4. Idempotency Using Database Constraints

### The problem

A client may retry a request because of:

- Network timeouts.
- Lost HTTP responses.
- Temporary communication failures.
- Client-side retry mechanisms.

Without idempotency, the same order could reserve stock more than once.

### Our implementation

The Inventory Service uses a unique database constraint:

```sql
ALTER TABLE inventory.inventory_reservations
ADD CONSTRAINT uk_reservation_order_product
UNIQUE (order_id, product_id);
```

It also uses PostgreSQL:

```sql
INSERT INTO inventory.inventory_reservations (...)
VALUES (...)
ON CONFLICT (order_id, product_id)
DO NOTHING;
```

The repository checks the affected row count.

- `1`: A new reservation was inserted.
- `0`: A reservation already exists for the same order and product.

The service then retrieves the existing reservation.

### Duplicate request behavior

| Request | Result |
|---|---|
| First request: Order 101, Product 10, Quantity 5 | New reservation |
| Retry: Order 101, Product 10, Quantity 5 | Existing reservation returned |
| Retry: Order 101, Product 10, Quantity 8 | Conflict |
| New order: Order 102, Product 10, Quantity 5 | New reservation if stock permits |

This ensures that a repeated request with the same order, product and quantity does not reserve stock again.

**Important:** The idempotency scope is the `(order_id, product_id)` combination.

## 5. Pessimistic Locking for Reservation State Transitions

### Why locking is necessary

Consider a reservation with status `RESERVED`.

Two requests arrive simultaneously:

- Request A attempts to confirm the reservation.
- Request B attempts to release the reservation.

Both operations must not independently transition the same reservation from its original state.

### Our implementation

The repository uses:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("""
    SELECT r
    FROM InventoryReservation r
    WHERE r.id = :reservationId
    """)
Optional<InventoryReservation> findByIdForUpdate(
    @Param("reservationId") Long reservationId
);
```

The pessimistic write lock prevents another transaction from simultaneously acquiring a conflicting lock on the same reservation row.

### Execution flow

```text
Request A: Confirm             Request B: Release
       |                              |
       v                              v
 Begin transaction             Begin transaction
       |                              |
       v                              v
 Acquire row lock               Wait for lock
       |
       v
 Check status = RESERVED
       |
       v
 Confirm stock
       |
       v
 Update status = CONFIRMED
       |
       v
 Commit transaction
       |
       +------------------------------+
                                      |
                                      v
                               Acquire lock
                                      |
                                      v
                               Read latest status
                                      |
                                      v
                         Status is CONFIRMED
                                      |
                                      v
                              Reject release
```

The second operation sees the committed state and cannot perform an invalid transition.

## 6. Reservation State Management

The service supports three reservation states:

| Status | Meaning |
|---|---|
| RESERVED | Stock is temporarily reserved |
| CONFIRMED | Reserved stock has been consumed |
| RELEASED | Reserved stock has been returned to availability |

Valid transitions:

```text
              +-------------+
              |   RESERVED  |
              +-------------+
                     |
              +------+------+
              |             |
              v             v
       +-------------+ +-------------+
       |  CONFIRMED  | |   RELEASED  |
       +-------------+ +-------------+
```

Both terminal states prevent further confirmation or release operations.

## 7. Atomic Stock Confirmation

When a reservation is confirmed, the service must decrease both:

- `on_hand_quantity`
- `reserved_quantity`

Conceptually:

```sql
UPDATE inventory
SET on_hand_quantity = on_hand_quantity - :quantity,
    reserved_quantity = reserved_quantity - :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND reserved_quantity >= :quantity
  AND on_hand_quantity >= :quantity;
```

The update is conditional and atomic.

If no row is updated, the service treats the confirmation as a failed operation.

The reservation status transition and stock update occur within the same transaction.

## 8. Atomic Stock Release

When a reservation is released, stock is no longer held for that reservation.

The service decreases only the reserved quantity:

```sql
UPDATE inventory
SET reserved_quantity = reserved_quantity - :quantity,
    updated_at = CURRENT_TIMESTAMP
WHERE product_id = :productId
  AND reserved_quantity >= :quantity;
```

The on-hand quantity remains unchanged.

This increases available stock without incorrectly increasing physical stock.

## 9. Database-Level Integrity

Application validation alone is not sufficient for critical inventory operations.

The database also enforces integrity through check constraints:

```sql
CHECK (on_hand_quantity >= 0)

CHECK (reserved_quantity >= 0)

CHECK (reserved_quantity <= on_hand_quantity)
```

Reservation constraints include:

```sql
CHECK (quantity > 0)

CHECK (status IN ('RESERVED', 'CONFIRMED', 'RELEASED'))
```

These constraints provide a final protection against invalid database states.

## 10. Transaction Rollback Scenarios

| Scenario | Expected behavior |
|---|---|
| Reservation insertion succeeds but stock is insufficient | Entire transaction rolls back |
| Atomic stock update fails | Reservation is not committed |
| Confirmation fails | Stock and reservation state changes roll back |
| Release fails | Reservation state change rolls back |
| Duplicate reservation with same quantity | Existing reservation is returned |
| Duplicate reservation with different quantity | Conflict is returned |

## 11. Important Engineering Considerations

### Transaction boundaries

The reservation insertion and stock update must execute in the same transaction.

### Lock ordering

When multiple database rows are locked in one transaction, consistent lock ordering helps reduce deadlock risk.

### Native SQL and persistence context

Native SQL updates directly modify database rows and may bypass Hibernate's managed entity state and automatic timestamp handling.

The implementation explicitly updates `updated_at` in these SQL statements.

The service should also avoid relying on stale managed entity values after native updates.

### Transaction isolation

The PostgreSQL default isolation level is READ COMMITTED unless changed by configuration.

The atomic conditional updates and database constraints are important to the correctness of the current implementation under this isolation level.

## 12. Testing Strategy

The concurrency and transaction design should be verified through:

- Successful stock reservation tests.
- Insufficient stock tests.
- Duplicate reservation tests.
- Reservation confirmation tests.
- Reservation release tests.
- Invalid state transition tests.
- Transaction rollback tests.
- Concurrent reservation integration tests.

PostgreSQL integration tests use Testcontainers so that database-specific behavior can be tested against a real PostgreSQL instance.

## 13. Conclusion

The Inventory Service uses multiple layers of protection to maintain stock consistency:

1. Spring transaction management provides atomic business operations.
2. Atomic SQL updates prevent overselling.
3. Unique constraints enforce reservation idempotency.
4. Pessimistic locking protects reservation state transitions.
5. Check constraints protect database integrity.

Together, these mechanisms provide a robust foundation for inventory management in a concurrent microservices environment.

**Document status:** Documents the implemented transaction and concurrency mechanisms. Distributed transactions and Saga orchestration belong to the future OrderFlow integration scope.