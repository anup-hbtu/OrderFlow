# OrderFlow – Product Service Business Workflows

## 1. Scope
This document records catalogue workflows: create, retrieve, search/list, update and soft delete. It does not describe inventory reservation or order processing.

## 2. Create product
```mermaid
flowchart TD
  A["POST /api/products"] --> B["Bind ProductRequest"]
  B --> C["@Valid checks constraints"]
  C --> D{"Valid?"}
  D -- No --> E["400 Bad Request"]
  D -- Yes --> F["Check existsBySku"]
  F --> G{"SKU already used?"}
  G -- Yes --> H["ProductAlreadyExistsException → 409"]
  G -- No --> I["Create Product entity"]
  I --> J["Repository save"]
  J --> K["PostgreSQL generates ID"]
  K --> L["Map ProductResponse → 201"]
```

Rules:
- Name and SKU are required.
- Price must be positive.
- Quantity cannot be negative.
- SKU must be unique.
- New products start with `active=true`.
- `createdAt` and `updatedAt` are initialized by entity lifecycle callbacks.

The pre-check provides a clear business response. The database unique constraint remains the final protection against concurrent duplicates.

## 3. Retrieve product
```mermaid
flowchart TD
  A["GET /api/products/{id}"] --> B["Controller → Service"]
  B --> C["Load by ID"]
  C --> D{"Found?"}
  D -- No --> E["404 Not Found"]
  D -- Yes --> F["Map ProductResponse → 200"]
```

## 4. Search and list
Supported optional filters:

| Filter | Behaviour |
|---|---|
| `name` | Partial, case-insensitive match. |
| `sku` | Exact, case-insensitive match. |
| `minPrice` | Inclusive lower bound. |
| `maxPrice` | Inclusive upper bound. |
| `active` | Exact boolean match. |

Filters are combined with AND. Only supplied filters contribute predicates.

```mermaid
flowchart TD
  A["GET /api/products with query parameters"] --> B["Validate page, size and sort"]
  B --> C["Validate price range"]
  C --> D["Build Specification predicates"]
  D --> E["Add id ASC tie-breaker if needed"]
  E --> F["findAll(specification, pageable)"]
  F --> G["Map PageResponse"]
  G --> H["200 OK"]
```

Safeguards: page is zero-based and non-negative; size is 1–100; sort field is `id`, `name`, `price` or `createdAt`; direction is `ASC` or `DESC`; price bounds cannot be negative; minimum cannot exceed maximum.

The current implementation does not automatically exclude inactive products from every query. Clients can use `active=true` to request active products only.

## 5. Update product
```mermaid
flowchart TD
  A["PUT /api/products/{id}"] --> B["Validate request"]
  B --> C["Load existing product"]
  C --> D{"Found?"}
  D -- No --> E["404"]
  D -- Yes --> F["existsBySkuAndIdNot"]
  F --> G{"SKU used by another ID?"}
  G -- Yes --> H["409"]
  G -- No --> I["Apply fields and save"]
  I --> J["@PreUpdate refreshes updatedAt"]
  J --> K["200 OK"]
```

The derived repository method excludes the current ID, allowing the product to retain its own SKU while preventing another product from using it.

## 6. Soft delete
```mermaid
flowchart TD
  A["DELETE /api/products/{id}"] --> B["Load product"]
  B --> C{"Exists and active?"}
  C -- No --> D["404 Not Found"]
  C -- Yes --> E["Set active=false"]
  E --> F["Persist entity update"]
  F --> G["Refresh updatedAt"]
  G --> H["204 No Content"]
```

The row remains in the database. `createdAt` is preserved and `updatedAt` changes on update. A repeated delete returns 404 under the current documented behaviour.

## 7. Lifecycle state
```mermaid
stateDiagram-v2
  [*] --> Active: Created
  Active --> Active: Updated
  Active --> Inactive: Soft deleted
  Inactive --> [*]: Retained in database
```

A reactivation workflow is not documented as implemented.

## 8. Transaction and failure considerations
`ProductService` owns transaction demarcation; read methods use read-only transactions. SKU pre-checks alone cannot prevent concurrent duplicate inserts. The database unique constraint is essential. Verify the exception translation for a constraint race and add a PostgreSQL-backed concurrency test before claiming that case is fully handled.

## 9. Inventory boundary
Product Service has a `quantity` property in its existing entity. It does not implement stock reservation, reservation confirmation/release, atomic stock decrement or overselling protection. Those workflows belong to Inventory Service.
