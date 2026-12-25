# Database

## 1. Where the tables come from

Flyway creates and upgrades the tables when the backend starts, on every
machine and on the server (owner decision, 26 Dec 2026). The files are in
[`src/main/resources/db/migration`](../src/main/resources/db/migration):

```
V1_01__identity.sql ... V1_15__session.sql    the first version, one file per module: 51 tables
V2__..., V3__...                              every later change, one file each
```

On every start Flyway runs the files that this database has not had yet, in
order, each in its own transaction, and writes them down in the table
`flyway_schema_history`. Then Hibernate checks the entities against the
tables. If a file fails, its changes are rolled back and the backend does
not start.

What the tables mean and why: [sql/v1/README.md](../../sql/v1/README.md).

## 2. Changing a table

**Never edit a file that has run on any database you want to keep.** Flyway
compares it with what it ran, and the backend refuses to start.

1. Add a file with the next number: `V2__short_description.sql` (two
   underscores). It holds only the change (`ALTER TABLE ...`), and also fills
   in or corrects existing rows when the change needs it.
2. If the change adds a rule the database can't hold by itself, write it at
   the top of the file under **"Backend must enforce"**.
3. Update the matching entity or enum (section 5) and `sql/v1/README.md`.
4. Start the backend: Flyway runs the file, then `validate` checks the entities.

On a push, the server does the same by itself. The old version may still be
running for a moment, so don't remove or rename a column in the same push
that stops using it.

## 3. Start again from scratch

**This deletes all data in `mandi_dev`.**

```sql
-- as postgres, in psql
DROP DATABASE mandi_dev;
CREATE DATABASE mandi_dev OWNER root;
```

Then start the backend.

## 4. A database from before Flyway

Flyway refuses a database that has tables but no history, so it can never
change the wrong one. To take over a mandi database made before 26 Dec 2026:

1. Back it up.
2. Run the scripts in `sql/upgrades` that it has not had, in date order.
3. Start the backend once with `FLYWAY_BASELINE=true`. Flyway notes the
   tables as version 1.15 and changes nothing.
4. Remove `FLYWAY_BASELINE`.

## 5. The tables in Java: JPA entities

Every table except the two Spring Session tables (`V1_15__session.sql`, read and written only by
Spring Session) has a JPA entity in `domain.entity.<module>`: **45 entities and 41 enums**, in the
style of the owner's template service. The conventions are in
[architecture.md §3.1](architecture.md).

```
src/main/java/com/mandi/domain/
├── entity/base/        BaseEntity (id), AuditableEntity (created/updated by/at), LowercaseEnumConverter
├── entity/identity/    User, OtpRequest, PlatformAdmin, FirmMembership
├── entity/firm/        Firm, Godown, DocumentSequence
├── entity/masters/     Mandi, Crop, Standard*Rule, StandardCropDefault
├── entity/settings/    FirmMandi, ChargeRule, WeightDeductionRule, RoundingRule, MandiCropDefault, FirmCropDefault
├── entity/parties/     Party
├── entity/ledger/      LedgerAccount, MoneyAccount, ExpenseCategory, JournalEntry (+ lines), JournalLine
├── entity/purchase/    Purchase (+ chargeLines), PurchaseChargeLine, StockReceipt
├── entity/sales/       Sale (+ chargeLines), SaleChargeLine
├── entity/stock/       StockMovement, StockBalance (+ StockBalanceId), StockTransfer, StockAdjustment
├── entity/opening/     OpeningBalanceEntry
├── entity/money/       Payment, PaymentAllocation, Expense, FarmerAdjustmentRequest
├── entity/period/      LockEvent, FinancialYearClosure
├── entity/audit/       Attachment, AuditLog, PrintLog
└── enums/              DocumentStatus, PaymentKind, ChargeBasis, ... (one per CHECK list)
infrastructure/idempotency/IdempotencyKey   (a web concern, as in the reference)
```

| SQL | Java |
|---|---|
| `bigint` id | `Long id` (from `BaseEntity`; never leaves the backend) |
| `uuid public_id` | `UUID publicId` (made in Java; the `id` on the wire) |
| `numeric` money, weight, rate, cost | `BigDecimal` (precision/scale on `@Column`) |
| `date` | `LocalDate` |
| `timestamptz` | `Instant` (UTC) |
| `jsonb` | `String` + `@JdbcTypeCode(SqlTypes.JSON)` |
| `text` with a CHECK list | an enum, stored lower-case via its `JpaConverter` |
| `boolean NOT NULL` | `boolean isActive` → `isActive()` / `setActive(...)` |

**How they are kept right**

- `spring.jpa.hibernate.ddl-auto: validate`: on every start Hibernate compares every entity with
  the real tables, and the backend **refuses to start** if a column is missing or has the wrong
  type. Hibernate never creates or changes tables; they come only from Flyway.
- `EntityMappingIT` writes and reads real rows (a firm, a purchase with charge lines, a payment,
  a balanced journal entry), then rolls back. Run it against a throwaway database (an empty one is filled by Flyway):
  ```powershell
  $env:MANDI_IT_DB_URL = "jdbc:postgresql://localhost:5432/mandi_dev"
  $env:MANDI_IT_DB_USER = "root"; $env:MANDI_IT_DB_PASSWORD = "your-password"
  .\mvnw.cmd test -Dtest=EntityMappingIT
  ```

**After adding a migration file**: change the matching entity (and enum, if a CHECK list
changed) by hand, then start the backend. `validate` tells you at once if the two disagree.

## 6. Rules the backend must enforce

The database checks links, required fields, allowed values, uniqueness
and "one rule at a time". Everything else (balanced journal entries,
never editing confirmed records, the lock date, allocation limits, and
so on) is the backend's job. Each `db/migration` file lists its rules at the top;
[sql/v1/README.md §3](../../sql/v1/README.md) lists them all.

## 7. Conventions for database code (JPA)

- Spring Data repositories (`*CommandRepository`, `*QueryRepository`) live only in
  `infrastructure.persistence.jpa`, behind a port, enforced by `LayerRulesTest`.
- Write queries explicitly (`@Query` JPQL). A status change is a **guarded update** that returns
  the row count (`... WHERE id = :id AND status = :from`); 0 means someone else changed it first.
- `open-in-view` is off: load what a use case needs inside its transaction (`join fetch`), never
  rely on lazy loading afterwards.
- Every port method takes `firmId`, and every query on a firm-owned table filters by it; an
  adapter rejects a null `firmId` ([architecture.md](architecture.md) §3.3).
- Look rows up from the API by `public_id` **and** `firm_id`; return `public_id` as `id`. The
  `bigint` id never leaves the backend ([architecture.md](architecture.md) §6.3).
- Money columns are `numeric(14,2)`, weights `numeric(14,3)`, rates
  `numeric(14,4)`: map them to `BigDecimal`, never `double`.
- Use `SELECT ... FOR UPDATE` where the data model asks for a row lock:
  document numbers, stock balances, allocation targets then payments.
- A confirm or cancel is one database transaction (`@Transactional`, in `application.service` only).
- Journal, stock, lock checks, numbering and audit go through their doors (architecture.md §3.4).
