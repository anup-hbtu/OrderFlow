# OrderFlow – Product Service API Documentation

## Scope
Product Service owns catalogue operations: create, retrieve, search/list, update and deactivate products.

**Base path:** `/api/products` · **Content type:** JSON

## Endpoint summary

| Method | Endpoint | Success |
|---|---|---|
| POST | `/api/products` | `201 Created` |
| GET | `/api/products` | `200 OK` |
| GET | `/api/products/{id}` | `200 OK` |
| PUT | `/api/products/{id}` | `200 OK` |
| DELETE | `/api/products/{id}` | `204 No Content` |

## Create product

```http
POST /api/products
Content-Type: application/json
```

```json
{
  "name": "Wireless Headphones",
  "description": "Bluetooth over-ear headphones",
  "price": 2499.00,
  "sku": "AUDIO-HEADPHONE-001",
  "quantity": 25
}
```

The `ProductRequest` DTO is validated with Jakarta Bean Validation. A successful request returns a `ProductResponse` with generated ID, catalogue fields, active status and audit timestamps.

Possible errors: `400 Bad Request` for invalid input; `409 Conflict` when the SKU is already in use.

## List, filter, sort and paginate

```http
GET /api/products?page=0&size=10&sortBy=price&direction=ASC
```

| Parameter | Default | Description |
|---|---:|---|
| `page` | `0` | Zero-based page index; non-negative. |
| `size` | `10` | Page size, 1–100. |
| `sortBy` | `id` | `id`, `name`, `price` or `createdAt`. |
| `direction` | `ASC` | `ASC` or `DESC`. |
| `name` | — | Partial, case-insensitive match. |
| `sku` | — | Exact, case-insensitive match. |
| `minPrice` | — | Inclusive lower price bound. |
| `maxPrice` | — | Inclusive upper price bound. |
| `active` | — | Boolean active-state filter. |

Filters are combined with logical AND. Only supplied filters contribute predicates.

Example:

```http
GET /api/products?page=0&size=5&sortBy=price&direction=DESC&name=phone&minPrice=10000&maxPrice=50000&active=true
```

Validation safeguards:
- Page cannot be negative.
- Size must be 1–100.
- Sort field must be allowlisted.
- Direction must be `ASC` or `DESC`.
- Price bounds cannot be negative.
- `minPrice` cannot exceed `maxPrice`.

When sorting by a field other than `id`, the service appends `id ASC` as a tie-breaker. This makes ordering deterministic for equal primary values, but does not provide a snapshot across separate requests while data changes.

The response uses `PageResponse`, with content and page metadata (`pageNumber`, `pageSize`, `totalElements`, `totalPages`, `first`, `last`, `hasNext`, `hasPrevious`).

## Get by ID

```http
GET /api/products/1
```

Returns `200 OK` when found and `404 Not Found` when the ID does not resolve.

## Update product

```http
PUT /api/products/1
Content-Type: application/json
```

The request uses the `ProductRequest` contract. The service loads the product, checks whether the SKU belongs to another product using `existsBySkuAndIdNot(sku, id)`, applies the update and returns `ProductResponse`.

Expected outcomes: `200 OK`, `400 Bad Request`, `404 Not Found` or `409 Conflict`.

## Soft delete

```http
DELETE /api/products/1
```

Returns `204 No Content` after setting `active=false`. The row is retained; it is not physically deleted. A repeated delete of an inactive product is documented to return `404 Not Found`.

## Validation rules

| Field | Rule |
|---|---|
| `name` | Required; max 150 characters. |
| `description` | Optional; max 1,000 characters. |
| `price` | Required; greater than zero; max 10 integer digits and 2 fractional digits. |
| `sku` | Required; max 50 characters. |
| `quantity` | Required; non-negative. |

`BigDecimal` is used for price to avoid binary floating-point representation errors.

## Error handling

`GlobalExceptionHandler` translates known application and validation failures into `ApiErrorResponse`.

| Scenario | Status |
|---|---:|
| Invalid body or query parameter | 400 |
| Product not found | 404 |
| Duplicate SKU detected by service validation | 409 |
| Successful create | 201 |
| Successful read/update | 200 |
| Successful soft delete | 204 |

Consult `ApiErrorResponse` and the current exception handler for the exact JSON fields.

## OpenAPI

Springdoc OpenAPI integration and `OpenApiConfig` are present. Conventional paths documented by the project are `/swagger-ui/index.html` and `/v3/api-docs`. Use the port configured in the current `application.yaml`.

## Domain boundary

The current Product entity contains `quantity`, but Product Service does not implement stock reservation, atomic stock decrement, overselling protection or order orchestration. Those responsibilities belong to the separate Inventory and Order services.
