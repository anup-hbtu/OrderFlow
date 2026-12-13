# Inventory Service – Business Workflows

## 1. Overview

The Inventory Service is responsible for managing product stock and handling stock reservations throughout the order lifecycle.

It ensures that stock availability is maintained correctly and prevents multiple orders from reserving more stock than is available.

## 2. Core Business Operations

The Inventory Service supports the following operations:

- Create inventory for a product.
- Retrieve inventory details.
- Add stock.
- Reserve stock for an order.
- Confirm a stock reservation.
- Release a stock reservation.

## 3. Inventory Creation Workflow

**Purpose:** Initialize inventory for a product.

**Execution flow:**

1. Client sends a POST request to `/api/inventory`.
2. Request validation checks the product ID and initial quantity.
3. Service checks whether inventory already exists for the product.
4. If it already exists, a conflict is returned.
5. Otherwise, a new inventory record is created.
6. The response contains the newly created inventory details.

**Business rule:** Only one inventory record is allowed per product.

## 4. Add Stock Workflow

**Purpose:** Increase the available stock of an existing product.

**Execution flow:**

1. Client sends a PATCH request to `/api/inventory/{productId}/stock`.
2. The requested quantity is validated.
3. Service executes an atomic database update.
4. The update increases the on-hand quantity.
5. Updated inventory details are returned.

**Business rule:** Stock addition must be greater than zero.

## 5. Stock Reservation Workflow

**Purpose:** Temporarily reserve stock for an order.

**Execution flow:**

1. Order-related request provides order ID, product ID and quantity.
2. Service validates all required values.
3. Service attempts to insert a reservation record.
4. Database uniqueness constraint prevents duplicate reservations for the same order and product.
5. If the reservation already exists:
   - Same quantity: return the existing reservation.
   - Different quantity: return a conflict.
6. If a new reservation is inserted, the service attempts an atomic stock update.
7. Stock is reserved only if sufficient available quantity exists.
8. If stock is insufficient, the transaction rolls back.
9. Successful reservation details are returned.

**Business rule:**

Available quantity = On-hand quantity − Reserved quantity.

A reservation cannot exceed available stock.

## 6. Reservation Confirmation Workflow

**Purpose:** Finalize a previously reserved quantity after the order is ready for confirmation.

**Execution flow:**

1. Client provides the reservation ID.
2. Service retrieves the reservation using a pessimistic write lock.
3. Service verifies that the reservation status is `RESERVED`.
4. An atomic database update decreases both on-hand and reserved quantities.
5. Reservation status changes to `CONFIRMED`.
6. Updated reservation details are returned.

**Business rule:** Only a reservation in `RESERVED` status can be confirmed.

## 7. Reservation Release Workflow

**Purpose:** Return reserved stock to available inventory when an order is cancelled or reservation is no longer required.

**Execution flow:**

1. Client provides the reservation ID.
2. Service retrieves the reservation using a pessimistic write lock.
3. Service verifies that its status is `RESERVED`.
4. An atomic database update decreases the reserved quantity.
5. Reservation status changes to `RELEASED`.
6. Updated reservation details are returned.

**Business rule:** Only a reservation in `RESERVED` status can be released.

## 8. Reservation State Transitions

The implemented reservation states are:

| Current State | Operation | New State |
|---|---|---|
| RESERVED | Confirm | CONFIRMED |
| RESERVED | Release | RELEASED |
| CONFIRMED | Confirm again | Not allowed |
| RELEASED | Release again | Not allowed |
| CONFIRMED | Release | Not allowed |
| RELEASED | Confirm | Not allowed |

A reservation cannot be confirmed or released more than once.

## 9. Transaction Management

Write operations use Spring's `@Transactional` annotation.

This ensures that related database operations are treated as a single transaction.

For example, during stock reservation:

- Reservation insertion is attempted.
- Stock quantity is updated atomically.
- If stock is insufficient, the transaction rolls back.
- No incomplete reservation is committed.

## 10. Concurrency Protection

The service uses multiple database-level protections:

- Atomic SQL updates to prevent overselling.
- Database constraints to enforce data integrity.
- Unique constraints to prevent duplicate order-product reservations.
- Pessimistic locking during reservation confirmation and release.

These mechanisms protect inventory consistency when multiple requests execute concurrently.

## 11. Error Scenarios

| Scenario | Expected Result |
|---|---|
| Invalid product ID | HTTP 400 |
| Inventory not found | HTTP 404 |
| Duplicate inventory creation | HTTP 409 |
| Insufficient stock | HTTP 409 |
| Duplicate reservation with different quantity | HTTP 409 |
| Invalid reservation state transition | HTTP 409 |
| Unknown endpoint | HTTP 404 |
| Unexpected server failure | HTTP 500 |

## 12. Future Integration with Order Service

The Order Service will coordinate the order lifecycle and communicate with Inventory Service.

The planned integration will involve:

1. Receiving an order request.
2. Requesting stock reservation from Inventory Service.
3. Proceeding with the order workflow based on the reservation result.
4. Confirming or releasing reservations according to the order outcome.

Distributed transaction coordination and compensation will be addressed during the Order Service and Saga implementation.

---

**Document status:** Inventory Service business workflows documented.

**Scope:** Reflects the currently implemented Inventory Service functionality. Future integration behavior is identified separately.