# Inventory Service – REST API Documentation

## 1. Overview

The Inventory Service exposes REST APIs for managing product inventory and handling stock reservations.

It supports inventory creation, stock retrieval, stock addition, reservation creation, reservation confirmation and reservation release.

**Base URL:** `http://localhost:8082`

**API Base Paths:**
- Inventory: `/api/inventory`
- Reservations: `/api/inventory/reservations`

**Content Type:** `application/json`

## 2. API Summary

| HTTP Method | Endpoint | Description | Success Status |
|---|---|---|---|
| POST | `/api/inventory` | Create inventory | 201 |
| GET | `/api/inventory/{productId}` | Retrieve inventory | 200 |
| PATCH | `/api/inventory/{productId}/stock` | Add stock | 200 |
| POST | `/api/inventory/reservations` | Reserve stock | 201 |
| POST | `/api/inventory/reservations/{reservationId}/confirm` | Confirm reservation | 200 |
| POST | `/api/inventory/reservations/{reservationId}/release` | Release reservation | 200 |

---

# 3. Inventory APIs

## 3.1 Create Inventory

**Endpoint:** `POST /api/inventory`

**Purpose:** Creates an inventory record for a product.

### Request Body

```json
{
  "productId": 101,
  "initialQuantity": 100
}
```

### Field Details

| Field | Type | Validation |
|---|---|---|
| productId | Long | Required, positive |
| initialQuantity | Long | Required, zero or positive |

### Successful Response

**HTTP Status:** `201 Created`

```json
{
  "id": 1,
  "productId": 101,
  "onHandQuantity": 100,
  "reservedQuantity": 0,
  "availableQuantity": 100,
  "createdAt": "2026-12-13T10:00:00+05:30",
  "updatedAt": "2026-12-13T10:00:00+05:30"
}
```

### Possible Errors

| Status | Scenario |
|---|---|
| 400 | Invalid product ID or initial quantity |
| 409 | Inventory already exists for the product |
| 500 | Unexpected server error |

## 3.2 Get Inventory by Product ID

**Endpoint:** `GET /api/inventory/{productId}`

**Purpose:** Retrieves inventory details for a specific product.

### Example Request

```http
GET /api/inventory/101
```

### Successful Response

**HTTP Status:** `200 OK`

```json
{
  "id": 1,
  "productId": 101,
  "onHandQuantity": 100,
  "reservedQuantity": 20,
  "availableQuantity": 80,
  "createdAt": "2026-12-13T10:00:00+05:30",
  "updatedAt": "2026-12-13T10:15:00+05:30"
}
```

### Possible Errors

| Status | Scenario |
|---|---|
| 400 | Invalid product ID |
| 404 | Inventory does not exist |
| 500 | Unexpected server error |

## 3.3 Add Stock

**Endpoint:** `PATCH /api/inventory/{productId}/stock`

**Purpose:** Adds stock to an existing product inventory.

### Example Request

```http
PATCH /api/inventory/101/stock
Content-Type: application/json
```

### Request Body

```json
{
  "quantity": 50
}
```

### Field Details

| Field | Type | Validation |
|---|---|---|
| quantity | Long | Required, positive |

### Successful Response

**HTTP Status:** `200 OK`

```json
{
  "id": 1,
  "productId": 101,
  "onHandQuantity": 150,
  "reservedQuantity": 20,
  "availableQuantity": 130,
  "createdAt": "2026-12-13T10:00:00+05:30",
  "updatedAt": "2026-12-13T10:30:00+05:30"
}
```

### Possible Errors

| Status | Scenario |
|---|---|
| 400 | Invalid product ID or quantity |
| 404 | Inventory does not exist |
| 500 | Unexpected server error |

---

# 4. Reservation APIs

## 4.1 Reserve Stock

**Endpoint:** `POST /api/inventory/reservations`

**Purpose:** Reserves available stock for an order.

### Request Body

```json
{
  "orderId": 5001,
  "productId": 101,
  "quantity": 5
}
```

### Field Details

| Field | Type | Validation |
|---|---|---|
| orderId | Long | Required, positive |
| productId | Long | Required, positive |
| quantity | Long | Required, positive |

### Successful Response

**HTTP Status:** `201 Created`

```json
{
  "id": 1,
  "orderId": 5001,
  "productId": 101,
  "quantity": 5,
  "status": "RESERVED",
  "createdAt": "2026-12-13T11:00:00+05:30",
  "updatedAt": "2026-12-13T11:00:00+05:30"
}
```

### Idempotency Behavior

The service uses a unique constraint on `(order_id, product_id)`.

| Scenario | Behavior |
|---|---|
| First reservation request | Creates a reservation |
| Duplicate request with same quantity | Returns existing reservation |
| Duplicate request with different quantity | Returns HTTP 409 Conflict |
| Insufficient stock | Returns HTTP 409 Conflict |

A repeated request with the same order ID, product ID and quantity does not reserve stock again.

### Possible Errors

| Status | Scenario |
|---|---|
| 400 | Invalid order ID, product ID or quantity |
| 404 | Inventory does not exist |
| 409 | Insufficient stock |
| 409 | Duplicate reservation with different quantity |
| 500 | Unexpected server error |

## 4.2 Confirm Reservation

**Endpoint:** `POST /api/inventory/reservations/{reservationId}/confirm`

**Purpose:** Confirms an existing stock reservation.

Confirmation consumes the reserved quantity by reducing both on-hand and reserved quantities.

### Example Request

```http
POST /api/inventory/reservations/1/confirm
```

### Successful Response

**HTTP Status:** `200 OK`

```json
{
  "id": 1,
  "orderId": 5001,
  "productId": 101,
  "quantity": 5,
  "status": "CONFIRMED",
  "createdAt": "2026-12-13T11:00:00+05:30",
  "updatedAt": "2026-12-13T11:05:00+05:30"
}
```

### Possible Errors

| Status | Scenario |
|---|---|
| 404 | Reservation does not exist |
| 409 | Reservation is not in RESERVED state |
| 500 | Unexpected server error |

## 4.3 Release Reservation

**Endpoint:** `POST /api/inventory/reservations/{reservationId}/release`

**Purpose:** Releases previously reserved stock.

The reserved quantity decreases, making the stock available for other orders. The on-hand quantity remains unchanged.

### Example Request

```http
POST /api/inventory/reservations/1/release
```

### Successful Response

**HTTP Status:** `200 OK`

```json
{
  "id": 1,
  "orderId": 5001,
  "productId": 101,
  "quantity": 5,
  "status": "RELEASED",
  "createdAt": "2026-12-13T11:00:00+05:30",
  "updatedAt": "2026-12-13T11:10:00+05:30"
}
```

### Possible Errors

| Status | Scenario |
|---|---|
| 404 | Reservation does not exist |
| 409 | Reservation is not in RESERVED state |
| 500 | Unexpected server error |

---

# 5. Common Error Response Structure

The Inventory Service uses a centralized exception handler to return consistent error responses.

### Example: Insufficient Stock

**HTTP Status:** `409 Conflict`

```json
{
  "timestamp": "2026-12-13T11:00:00+05:30",
  "status": 409,
  "error": "Conflict",
  "message": "Insufficient stock available",
  "path": "/api/inventory/reservations"
}
```

The exact message depends on the exception raised by the service.

### Error Response Fields

| Field | Description |
|---|---|
| timestamp | Time when the error occurred |
| status | HTTP status code |
| error | HTTP error description |
| message | Application error message |
| path | Requested API path |

## 6. HTTP Status Code Reference

| Status Code | Meaning | Typical Use |
|---|---|---|
| 200 | OK | Successful retrieval or update |
| 201 | Created | Inventory or reservation created |
| 400 | Bad Request | Invalid input or validation failure |
| 404 | Not Found | Inventory, reservation or endpoint not found |
| 409 | Conflict | Insufficient stock or invalid state transition |
| 500 | Internal Server Error | Unexpected application failure |

## 7. Request Correlation

The service supports the optional request header:

```http
X-Correlation-ID: order-request-123
```

If a valid correlation ID is supplied, it is propagated into the response header and application logging context.

If the header is missing or invalid, the service generates a UUID.

This helps trace individual HTTP requests during troubleshooting.

## 8. API Testing

The APIs can be tested using:

- Postman.
- cURL.
- PowerShell Invoke-RestMethod.
- Automated Spring Boot controller tests.

### Example: PowerShell request to create inventory

```powershell
$body = @{
    productId = 101
    initialQuantity = 100
} | ConvertTo-Json

Invoke-RestMethod `
    -Uri "http://localhost:8082/api/inventory" `
    -Method Post `
    -ContentType "application/json" `
    -Body $body
```

### Example: Retrieve inventory

```powershell
Invoke-RestMethod `
    -Uri "http://localhost:8082/api/inventory/101" `
    -Method Get
```

## 9. Important API Design Notes

- Request DTOs are used to validate incoming data.
- Response DTOs prevent direct exposure of JPA entities.
- Business rules are enforced in the service layer.
- Database constraints provide additional integrity protection.
- Stock updates use atomic database operations.
- Reservation operations support idempotent duplicate handling.
- HTTP error responses are handled centrally.

## 10. Scope and Limitations

The documented endpoints represent the current Inventory Service implementation.

The following are not currently documented as implemented capabilities:

- Authentication and authorization.
- API rate limiting.
- OpenAPI/Swagger integration.
- Distributed transaction coordination.
- Kafka-based reservation events.
- Outgoing inter-service HTTP communication.

These can be introduced during the broader OrderFlow integration and production-hardening phases.

---

**Document status:** Inventory Service REST API documentation prepared from the current controller and DTO design.

**Base URL:** `http://localhost:8082`