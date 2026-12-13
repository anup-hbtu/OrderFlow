# Inventory Service – Flyway Database Migrations

## 1. Overview

The Inventory Service uses Flyway to manage PostgreSQL database schema changes.

Flyway provides version-controlled database migrations, allowing schema changes to be applied in a predictable and repeatable sequence.

Instead of relying on Hibernate to create or modify database tables automatically, the service uses SQL migration scripts.

This approach provides better control over database evolution and helps maintain consistency across development and deployment environments.

## 2. Technology and Configuration

| Component | Configuration |
|---|---|
| Database | PostgreSQL 16 |
| Migration Tool | Flyway |
| Migration Format | Versioned SQL |
| Schema | inventory |
| Migration History Table | inventory.flyway_schema_history |
| Hibernate DDL Mode | validate |

Configuration in `application.yml`:

```yaml
spring:
  flyway:
    enabled: true
    default-schema: inventory
    schemas: inventory
    create-schemas: true

  jpa:
    hibernate:
      ddl-auto: validate
```

### Why use `ddl-auto: validate`?

Hibernate validates the entity mappings against the database schema without automatically changing the schema.

Flyway remains responsible for applying database changes.

## 3. Migration File Naming Convention

Flyway versioned migration files follow this convention:

```text
V<version>__<description>.sql
```

Examples:

```text
V1__initial_schema.sql
V2__create_inventory_tables.sql
V3__add_inventory_indexes.sql
V4__add_unique_order_product_constraint.sql
```

Important naming rules:

- Start with an uppercase `V`.
- Use a unique version number.
- Separate the version and description using two underscores.
- Use SQL as the migration file extension.
- Do not reuse an existing migration version.

## 4. Current Inventory Service Migration History

The Inventory Service currently has the following recorded migration history.

| Version | Migration | Status |
|---|---|---|
| V1 | Initial migration | Applied; empty migration |
| V2 | Create inventory tables | Applied |
| V3 | Intermediate migration | Applied; empty migration |
| V4 | Add unique order-product constraint | Applied |

### V1 – Initial Migration

V1 was created as the initial migration baseline.

It is an empty migration in the current implementation.

Its purpose is to establish the beginning of the migration history.

### V2 – Create Inventory Tables

V2 creates the core inventory database tables:

- `inventory`
- `inventory_reservations`

It also defines the primary keys, quantity constraints and reservation indexes.

The migration establishes the initial database structure required by the Inventory Service.

### V3 – Intermediate Migration

V3 is an empty migration in the current implementation.

It is retained as part of the existing migration history.

### V4 – Add Unique Order-Product Constraint

Migration file:

`V4__add_unique_order_product_constraint.sql`

SQL:

```sql
ALTER TABLE inventory.inventory_reservations
ADD CONSTRAINT uk_reservation_order_product
UNIQUE (order_id, product_id);
```

**Purpose:**

Prevents an order from creating multiple reservation records for the same product.

This database constraint also supports the idempotent reservation insertion logic using PostgreSQL's `ON CONFLICT` functionality.

The migration was successfully applied and its recorded checksum was verified.

## 5. Flyway Schema History

Flyway maintains a migration history table:

```text
inventory.flyway_schema_history
```

This table records migration execution information, including:

- Version.
- Description.
- Type.
- Script name.
- Checksum.
- Execution status.
- Execution time.

Example query:

```sql
SELECT
    installed_rank,
    version,
    description,
    type,
    script,
    checksum,
    success
FROM inventory.flyway_schema_history
ORDER BY installed_rank;
```

This query helps verify which migrations have been successfully applied.

## 6. Migration Execution Flow

When the Inventory Service starts:

1. Spring Boot initializes the application context.
2. Flyway reads the configured migration location.
3. Flyway checks the migration history table.
4. It identifies migrations that have not yet been applied.
5. Pending migrations are executed in version order.
6. Migration execution details are recorded in the history table.
7. Hibernate validates entity mappings against the resulting schema.
8. The application continues startup.

Conceptual flow:

```text
Spring Boot Startup
        |
        v
   Flyway Initialization
        |
        v
Read Migration Files
        |
        v
Check Schema History
        |
        v
Find Pending Migrations
        |
        v
Execute SQL Migrations
        |
        v
Update Migration History
        |
        v
Hibernate Schema Validation
        |
        v
Application Startup
```

## 7. Migration Immutability

An important database engineering principle is that an applied migration should be treated as immutable.

Once a migration has been applied to a database, do not:

- Modify its SQL statements.
- Rename the migration file.
- Delete the migration file.
- Reuse its version number.
- Change its description.

Flyway calculates and stores checksums for versioned migrations.

Changing an already-applied migration can cause checksum validation failures during application startup.

### Example

Suppose V4 has already been applied.

If the SQL inside V4 is modified afterward, Flyway may report a checksum mismatch.

The correct approach is to create a new migration.

For example:

```text
V5__add_new_inventory_constraint.sql
```

This preserves the migration history and makes schema evolution traceable.

## 8. Handling Checksum Mismatch

A checksum mismatch means that the migration file currently available does not match the version recorded in the Flyway history table.

Recommended troubleshooting:

1. Stop modifying migration files.
2. Identify the migration reported by Flyway.
3. Inspect the migration file.
4. Check its recorded checksum.
5. Determine whether the migration was modified accidentally.
6. Restore the original migration content when appropriate.
7. Use a new migration for any additional schema changes.

**Important:** Do not run `flyway repair` merely to suppress a checksum mismatch.

Repair changes Flyway metadata and should only be considered after understanding and reconciling the actual database state.

## 9. Adding a New Migration

Suppose a future requirement introduces a new column.

Create a new versioned migration:

```text
V5__add_inventory_description.sql
```

Example SQL:

```sql
ALTER TABLE inventory.inventory
ADD COLUMN description VARCHAR(500);
```

Before applying a migration:

- Verify the SQL syntax.
- Check existing database data.
- Consider whether the change is backward compatible.
- Consider table locking and migration duration.
- Test the migration against a representative database.
- Review rollback and recovery implications.

Once the migration is applied, retain it unchanged.

## 10. Docker and Persistent Database Storage

The PostgreSQL database runs in Docker using a persistent named volume.

The persistent volume protects database data when the PostgreSQL container is stopped or recreated.

**Important operational rule:**

Never use:

```powershell
docker compose down -v
```

for the current OrderFlow environment.

The `-v` option removes Compose-managed volumes and can permanently delete the database data.

Use the following command to stop containers without removing volumes:

```powershell
docker compose down
```

To start them again:

```powershell
docker compose up -d
```

## 11. Migration Verification

Useful commands:

### Check migration status

Run the following SQL:

```sql
SELECT version, description, success
FROM inventory.flyway_schema_history
ORDER BY installed_rank;
```

### Check inventory tables

```sql
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'inventory'
ORDER BY table_name;
```

### Check unique constraint

```sql
SELECT
    conname,
    contype
FROM pg_constraint
WHERE connamespace = 'inventory'::regnamespace;
```

### Check application startup

Review application logs for Flyway migration execution and Hibernate schema validation.

## 12. Best Practices

1. Use versioned migrations for database changes.
2. Never modify an already-applied migration.
3. Keep migration scripts small and focused.
4. Use descriptive migration names.
5. Test migrations before deployment.
6. Maintain persistent database storage.
7. Review database constraints carefully.
8. Avoid manual schema changes outside migration management.
9. Back up important data before risky schema changes.
10. Treat migration history as part of the application's source-controlled engineering history.

## 13. Conclusion

Flyway provides controlled and traceable database schema evolution for the Inventory Service.

The current migration history establishes the inventory tables, database constraints and reservation uniqueness requirements.

Combined with Hibernate schema validation and PostgreSQL persistent storage, this provides a controlled foundation for maintaining the service database as the OrderFlow platform evolves.

**Document status:** Documents the current V1–V4 migration history and database migration practices.