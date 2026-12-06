# Database

## 1. Where the tables come from

The tables are **not** defined in the backend project. They live in one
place, [`sql/v1`](../../sql/v1) at the repository root, as plain SQL with
one file per module. During development there are no migration files,
functions, procedures or triggers ([sql/v1/README.md](../../sql/v1/README.md)).

```
sql/v1/01_identity.sql ... 15_session.sql        (source, reviewed by the owner)
        │  copied by Maven at build time (pom.xml, <resources>)
        ▼
backend/target/classes/db/schema/*.sql            (inside the app)
        │  run in order by Spring Boot when the "db-init" profile is on
        ▼
PostgreSQL database: 47 tables
```

The order of the files is set in `application.yaml`
(`spring.sql.init.schema-locations`). It follows the links between tables:
for example, `ledger` comes before `settings`, and `opening` before `money`.
`00_create_all.sql` is a helper for `psql` only, and is not copied.

## 2. Create the tables

On an empty database:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev,db-init"
```

Normal runs use only `dev`. The tables are left as they are.

Without the backend, `psql` can do the same:

```powershell
cd D:\Project\mandi\sql\v1
psql -U root -d mandi_dev -v ON_ERROR_STOP=1 -f 00_create_all.sql
```

## 3. Start again from scratch

In development, a changed table is applied by rebuilding the database.
**This deletes all data in `mandi_dev`.**

```sql
-- as postgres, in psql
DROP DATABASE mandi_dev;
CREATE DATABASE mandi_dev OWNER root;
```

Then run the `db-init` step again.

## 4. Changing a table

1. Edit the module's file in `sql/v1` (e.g. a new column in `07_purchase.sql`).
2. If the change adds a rule the database can't hold by itself, add it to
   that file's **"Backend must enforce"** header.
3. Update `sql/v1/README.md` if the change is worth the owner's review.
4. Reset the local database (section 3) and run `db-init`.
5. Update the matching entity / enum (section 5), then start the backend: `validate` checks them.

Before the first real data goes live, the tables will be frozen as a
baseline and changes from then on will be versioned. That is a later
decision, and nothing is needed for it now.

## 5. The tables in Java: JPA entities

Every table except the two Spring Session tables (`15_session.sql`, read and written only by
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
  type. Hibernate never creates or changes tables; they come only from `sql/v1`.
- `EntityMappingIT` writes and reads real rows (a firm, a purchase with charge lines, a payment,
  a balanced journal entry), then rolls back. Run it against a database built from `sql/v1`:
  ```powershell
  $env:MANDI_IT_DB_URL = "jdbc:postgresql://localhost:5432/mandi_dev"
  $env:MANDI_IT_DB_USER = "root"; $env:MANDI_IT_DB_PASSWORD = "your-password"
  .\mvnw.cmd test -Dtest=EntityMappingIT
  ```

**After changing a file in `sql/v1`**: change the matching entity (and enum, if a CHECK list
changed) by hand, then start the backend. `validate` tells you at once if the two disagree.

## 6. Rules the backend must enforce

The database checks links, required fields, allowed values, uniqueness
and "one rule at a time". Everything else (balanced journal entries,
never editing confirmed records, the lock date, allocation limits, and
so on) is the backend's job. Each SQL file lists its rules at the top;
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
