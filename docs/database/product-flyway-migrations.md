# OrderFlow – Product Service Flyway Migration History

## 1. Purpose and evidence boundary
This document records the known Product Service Flyway filenames and the database history reported during project work. The exact SQL body of every migration was not present in the documentation sources inspected for this set. Therefore, no per-version DDL details are invented here.

## 2. Migration directory

```text
product-service/src/main/resources/db/migration/
├── V1__create_products_table.sql
├── V2__add_product_audit_columns.sql
├── V3__add_product_audit_columns.sql
├── V4__add_product_audit_columns.sql
├── V5__restore_products_table.sql
├── V6__restore_products_table.sql
├── V7__repair_products_table.sql
├── V8__create_products_table.sql
├── V9__restore_products_table.sql
└── V10__create_products_table.sql
```

## 3. Recorded history

Project notes report that PostgreSQL `flyway_schema_history` contained successful entries for V1 through V10, with V1 recorded as a Flyway baseline.

| Version | Filename | Evidence-safe description |
|---|---|---|
| V1 | `V1__create_products_table.sql` | V1 was recorded as a baseline. Exact SQL effect not established by filename. |
| V2 | `V2__add_product_audit_columns.sql` | Filename indicates audit-column work; inspect SQL for exact DDL. |
| V3 | `V3__add_product_audit_columns.sql` | Repeated audit-column description; exact SQL not verified here. |
| V4 | `V4__add_product_audit_columns.sql` | Prior worklog identifies a `TIMESTAMPTZ` audit-column statement in V4; verify current file contents. |
| V5 | `V5__restore_products_table.sql` | Restore-related filename; exact SQL not verified. |
| V6 | `V6__restore_products_table.sql` | Restore-related filename; exact SQL not verified. |
| V7 | `V7__repair_products_table.sql` | Repair-related filename; exact SQL not verified. |
| V8 | `V8__create_products_table.sql` | Table-creation filename; exact SQL not verified. |
| V9 | `V9__restore_products_table.sql` | Restore-related filename; exact SQL not verified. |
| V10 | `V10__create_products_table.sql` | Table-creation filename; exact SQL not verified. |

The repeated restore/repair/create names indicate the migration history evolved during troubleshooting. A filename alone does not establish exactly what a script changed.

## 4. H2 versus PostgreSQL migration incident

A recorded repository-test failure occurred because an H2-based JPA slice test attempted to run PostgreSQL-specific Flyway SQL containing `TIMESTAMPTZ`.

Observed sequence:
1. H2 reported an unsupported/unknown `TIMESTAMPTZ` type.
2. Flyway failed while initializing the test context.
3. Flyway was disabled for that H2 test context.
4. Hibernate validation then reported that the fresh H2 database had no `products` table.
5. The test-only configuration was updated so Hibernate creates a temporary schema from entity mappings.

Recorded test-only settings:

```properties
spring.flyway.enabled=false
spring.jpa.hibernate.ddl-auto=create-drop
```

This allows selected H2 tests to validate JPA/repository behaviour. It does **not** validate PostgreSQL migration SQL. The application runtime database remains PostgreSQL.

## 5. Safe migration practices
1. Treat applied migrations as immutable.
2. Add a new versioned migration for future schema changes.
3. Do not rename or delete applied scripts.
4. Do not edit old migration SQL just to make a fresh local database pass.
5. Inspect Flyway checksums and schema history before considering any repair.
6. Test PostgreSQL-specific DDL against PostgreSQL.
7. Keep entity mappings, migrations and live schema aligned.
8. Never delete a persistent database volume as a migration troubleshooting shortcut.

## 6. Read-only verification

```sql
SELECT installed_rank, version, description, type, script,
       checksum, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

```sql
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_name = 'products'
ORDER BY ordinal_position;
```

## 7. Follow-up required for a full migration walkthrough
Compare all ten SQL files in the current repository with the live `flyway_schema_history` rows and the live PostgreSQL `products` definition. Only then should each version be described as creating, altering, restoring or repairing a specific object.
