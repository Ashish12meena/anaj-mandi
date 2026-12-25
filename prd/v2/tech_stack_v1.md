# Grain Trading & Mandi Firm Management System

## Technology Stack

| | |
|---|---|
| **Version** | 1.0 |
| **Date** | 9 November 2026 |
| **Based on** | PRD v2.0 and Logical Data Model v2.0 (both approved 9 November 2026) |
| **Status** | Backend (Java + Spring Boot) and frontend (React + Vite) confirmed by the owner on 29 November 2026; Section 12 questions still open |

------------------------------------------------------------------------

## 1. Decisions

| Area | Decision |
|---|---|
| Database | **PostgreSQL** |
| Backend | **Java 23 (development; 25 LTS before production) + Spring Boot 4**, Maven |
| Frontend app | **React + Vite + TypeScript**, installable web app (PWA) |
| Public website (later) | **Next.js (website only)**, separate from the app, when search ranking is needed |
| Architecture | **Modular monolith**: one backend application with strictly separated modules, one database |

Use the latest stable patch release of each tool at project start, and
keep them updated.

------------------------------------------------------------------------

## 2. Architecture

### 2.1 Overview

```
 Phone / desktop browser
 ┌──────────────────────────────────────────┐
 │ React app (PWA)                          │
 │  - all screens (English / Hindi)         │
 │  - offline purchase calculator           │
 │  - bill printing (A4 / receipt printer)  │
 └───────────────┬──────────────────────────┘
                 │ HTTPS, JSON, secure session cookie
                 ▼
 app.<domain>/api
 ┌──────────────────────────────────────────┐
 │ Spring Boot backend (modular monolith)   │
 │  identity · firm · masters · settings    │
 │  parties · purchase · sales · stock      │
 │  money · opening · ledger · period       │
 │  reporting · audit · calculation         │
 └───────┬───────────────────────┬──────────┘
         ▼                       ▼
   PostgreSQL               SMS provider (OTP)
```

### 2.2 Why a modular monolith, not microservices

- Confirming a purchase must update the purchase, journal, stock, farmer
  balance and allocations **in one database transaction** (Data Model
  §12.1). Microservices would split this across services and lose that
  guarantee.
- One application is far easier to build, test, deploy and debug for a
  small team.
- **Maintainability** comes from strict module boundaries inside the
  application (enforced automatically, Section 3.3), not from separate
  services.
- **Scalability:** the backend is stateless, so more copies can run
  behind a load balancer as usage grows. A module can be split out into
  its own service later if a real need appears.

### 2.3 Addresses

| Address | Purpose |
|---|---|
| `app.<domain>` | The React app; marked "do not index" for search engines |
| `app.<domain>/api` | Backend API (same site as the app: no cross-site cookie or CORS issues) |
| `www.<domain>` | Reserved for the future public website |

------------------------------------------------------------------------

## 3. Backend

### 3.1 Stack

| Area | Choice | Why |
|---|---|---|
| Language | **Java 23** for development (the installed JDK, owner decision 29 Nov 2026); Java 25 (LTS) before production | Virtual threads for handling many requests efficiently |
| Framework | **Spring Boot 4** (Spring Web MVC) | Mature; strong transaction handling |
| Structure | **Layered** (`api`, `application`, `domain`, `infrastructure`, `common`) following the owner's reference architecture; **ArchUnit** `LayerRulesTest` | Build fails if a class breaks a layer rule (`backend/docs/architecture.md`) |
| Database access | **Spring Data JPA (Hibernate)**, entities in the domain, Command/Query repositories (owner decision 29 Nov 2026, following the owner's template service) | `ddl-auto: validate` against the tables; explicit JPQL; guarded updates and `SELECT ... FOR UPDATE` for stock and number sequences |
| Database schema | **Flyway** with plain SQL files in `backend/src/main/resources/db/migration`, run when the backend starts (owner decision, 26 Dec 2026; before that, plain SQL without migrations). No functions or triggers | Every database is created and upgraded the same way, without running scripts by hand |
| Connection pool | HikariCP (Spring Boot default) | |
| Validation | Jakarta Bean Validation | Request field checks |
| Security | **Spring Security** | Login, roles, permission checks |
| Sessions | **Spring Session (stored in PostgreSQL)**, secure http-only cookie | Backend stays stateless; deactivating a staff member ends their session immediately |
| Password hashing | Argon2 | PRD §23 security |
| Rate limiting | Bucket4j | OTP resend limits and login blocking (PRD §4.1) |
| API documentation | **springdoc-openapi** | Generates the API description used to create frontend types |
| Monitoring | Spring Boot Actuator + Micrometer, structured JSON logs | Health checks, metrics |
| Error tracking | Sentry (or similar) | See production errors quickly |
| Build | **Maven** (wrapper included), **YAML** configuration (owner decision, 29 Nov 2026) | |
| Tests | JUnit, **Testcontainers** (real PostgreSQL), shared calculation test cases | |

**Persistence (updated 29 Nov 2026):** JPA/Hibernate replaces the earlier jOOQ choice, following the
owner's reference service. Row locks and ledger queries are written explicitly (`@Lock`, JPQL / native SQL).

### 3.2 Modules

| Module | Responsibility (PRD section) |
|---|---|
| `identity` | Users, OTP, login, sessions, memberships, platform admins (§4.1, §4.6, §4.8) |
| `firm` | Firms, firm settings, godowns, money accounts, expense categories, numbering (§4.2–4.3, §18) |
| `masters` | Supported mandis, standard settings, system crops — administrator only (§5.1, §6) |
| `settings` | Firm mandis, charge/weight/rounding rules, bag weight defaults, applying standard updates (§5) |
| `parties` | Farmers and clients (§7) |
| `calculation` | Purchase and sale calculation engine — no database access (§9.4, §14.4) |
| `purchase` | Drafts, confirmation, cancellation, stock receipts (§9, §11.2) |
| `sales` | Sales, confirmation, cancellation (§14) |
| `stock` | Movements, balances, transfers, adjustments, valuation (§11) |
| `money` | Payments, receipts, allocations, expenses, additional deductions (§12, §13, §15) |
| `opening` | Opening balances (§16) |
| `ledger` | Ledger accounts, journal entries, posting rules (§17) |
| `period` | Lock date, year closing, central lock check (§20.4) |
| `reporting` | Dashboard, registers, statements, profit, Financial Overview (§19) |
| `audit` | Audit log, print log (§20.1, §10.3) |

### 3.3 Rules that keep it maintainable

- Each module exposes a small public API; everything else is internal.
  ArchUnit `LayerRulesTest` fails the build on violations.
- Business rules live in services, never in controllers.
- Every confirm and cancel is one `@Transactional` service method.
- The **lock rule** (Data Model §9.1) and **firm isolation** are checked
  in one central place that every write goes through.
- Owner/staff/administrator permissions are checked on the server for
  every request, not only hidden in the screen.

------------------------------------------------------------------------

## 4. Database

| Area | Choice |
|---|---|
| Engine | **PostgreSQL** (latest stable version offered by the hosting provider) |
| Money / weight / rate columns | `NUMERIC` with fixed scale (money 2, weight 3, rate 4) |
| Business dates | `DATE` |
| Timestamps | `TIMESTAMPTZ`, stored in UTC |
| Snapshots | `JSONB` (`calc_snapshot`) |
| Journal balance check | Database constraint trigger: debits = credits per entry |
| Append-only tables | Triggers block update/delete on journal, stock movements, audit log |
| Firm isolation safety net | **Row-level security** on firm-owned tables, using the active firm set for each transaction, in addition to the application check |
| Backups | Automated daily backups + point-in-time recovery; restore tested regularly |

------------------------------------------------------------------------

## 5. Frontend App

| Area | Choice | Why |
|---|---|---|
| Framework | **React + TypeScript** | |
| Build tool | **Vite** | Fast development and small production builds |
| Routing | React Router | |
| Server data | TanStack Query | Caching, loading and error states |
| Forms | React Hook Form + Zod | Purchase form with live preview |
| UI | Tailwind CSS + shadcn/ui | Fast to build; works on small screens |
| API types | Generated from the backend OpenAPI description (openapi-typescript) | Frontend and backend types never drift apart |
| Money / weight maths | **decimal.js** | Exact decimals in the browser |
| Offline | **vite-plugin-pwa** (service worker) | Offline purchase calculator; installable on phone home screen |
| Language | **react-i18next**, Noto Sans Devanagari font | English/Hindi screens and bills (PRD §4.7) |
| Printing | Browser print layouts (A4, 58 mm and 80 mm receipt printers) | Hindi prints correctly; no server PDF engine needed |
| Tests | Vitest (units + shared calculation test cases), Playwright (end-to-end) | |

Performance target: usable on low-cost Android phones on slow mobile
networks. Screens load in parts (code splitting); the purchase screen and
calculator load first.

------------------------------------------------------------------------

## 6. Calculation Engine in Two Languages

PRD §9.10 and Data Model §11.3 require the offline calculator and the
server to give **exactly the same result**. With a Java backend, the
calculation exists twice:

| Where | Language | Used by |
|---|---|---|
| `backend` → `calculation` module | Java, `BigDecimal` | Purchase/sale confirmation (the official result) |
| `frontend` → `packages/calc` | TypeScript, `decimal.js` | Live preview and offline calculator |

### 6.1 Shared test cases

- One folder, `calc-test-cases/`, holds test cases as JSON files: inputs,
  settings and the exact expected results.
- It starts with the PRD examples: the ₹1,21,864.00 purchase (PRD §9.6),
  the sale example (PRD §17.5), and the rounding rule 3.50 → 3,
  3.51 → 4.
- Both the Java and TypeScript test suites run **every** case on every
  build. If either result differs from the expected value, the build
  fails.
- **Rule for developers:** any change to calculation logic starts by
  adding or changing a test case.

### 6.2 Rounding modes

| PRD rounding method | Java `RoundingMode` | decimal.js |
|---|---|---|
| Half up | `HALF_UP` | `ROUND_HALF_UP` |
| Half down | `HALF_DOWN` | `ROUND_HALF_DOWN` |
| Always up | `CEILING` | `ROUND_CEIL` |
| Always down | `FLOOR` | `ROUND_FLOOR` |

Rounding to a precision such as 0.5 kg = round(value ÷ 0.5) × 0.5, using
the same mode. All amounts in the calculation are positive.

### 6.3 Server is always the authority

The server recalculates every purchase and sale on confirmation. A
result sent from the browser is never trusted.

------------------------------------------------------------------------

## 7. Conventions

### 7.1 Money and weight

- Java: `BigDecimal` only; never `double` or `float`. Compare with
  `compareTo`, not `equals`.
- API: decimals are sent as **strings** in JSON (e.g. `"123750.00"`), never
  as JSON numbers.
- TypeScript: convert to `Decimal` on arrival; never use JavaScript
  `number` for money or weight.

### 7.2 Dates and time

- Business dates (purchase date, payment date, lock date) are calendar
  dates in **India time (Asia/Kolkata)**. Financial year and lock checks
  use these dates.
- System timestamps are stored in UTC and shown in India time.

### 7.3 API

- REST + JSON under `/api`, versioned (`/api/v1/...`).
- The active firm is part of the session or request path and always
  checked against the user's membership.
- Errors are returned in one standard format with a clear message key,
  translated in the app (English/Hindi).

------------------------------------------------------------------------

## 8. External Services

| Service | Choice | Notes |
|---|---|---|
| SMS OTP | **MSG91** (or another DLT-registered Indian provider) | Behind an `SmsSender` interface so the provider can be changed; in development, OTPs are printed to the local log only |
| Error tracking | Sentry (or similar) | Frontend and backend |
| Email | Not used in the current scope | |

------------------------------------------------------------------------

## 9. Hosting and Delivery

### 9.1 Hosting (India region)

| Part | Recommended (AWS, Mumbai region) |
|---|---|
| Backend | Docker containers on **ECS Fargate**, 2 copies behind a load balancer |
| Database | **Amazon RDS for PostgreSQL**, automated backups and point-in-time recovery |
| Frontend | S3 + CloudFront (static files); `/api` routed to the backend |
| Secrets | AWS Secrets Manager |

**Lower-cost start (optional):** one virtual machine running the backend
with Docker, plus managed PostgreSQL. Containers make it easy to move to
the setup above later without code changes.

Another cloud provider with an India region is acceptable; the design
does not depend on AWS-specific features.

### 9.2 Environments

| Environment | Purpose |
|---|---|
| Local | Developer machine; PostgreSQL in Docker |
| Staging | Copy of production for testing and owner review |
| Production | Live |

### 9.3 Build and deploy (CI/CD)

GitHub Actions (or similar) on every change:

1. Backend: compile, unit tests, module-boundary tests, Testcontainers
   tests, shared calculation test cases.
2. Frontend: type check, lint, unit tests, shared calculation test cases,
   production build.
3. On merge to main: deploy to staging; apply database changes; run
   Playwright end-to-end tests.
4. Production deploy by manual approval.

------------------------------------------------------------------------

## 10. Repository Structure

One repository (monorepo):

```
mandi/
├── prd/                    PRD, data model, tech stack documents
├── sql/v1/                 Notes on the database tables (files: backend db/migration)
├── backend/                Spring Boot application (Maven); docs/ = backend docs
├── frontend/               React + Vite app; docs/ = frontend docs
├── packages/
│   ├── calc/               TypeScript calculation engine
│   └── ui/                 Shared design: colours, fonts, logo, components
│                           (reused by the future Next.js website)
├── calc-test-cases/        Shared JSON calculation test cases
├── infra/                  Docker Compose (local), deployment configuration
└── .github/workflows/      CI/CD
```

------------------------------------------------------------------------

## 11. Future Public Website

When search ranking is needed:

- Build it with **Next.js (website only)** at `www.<domain>`, separate
  from the app.
- Reuse `packages/ui` for the same look.
- English and Hindi pages, each with title, description, sitemap and
  language links.
- The app at `app.<domain>` stays hidden from search engines.

Not part of the first release.

------------------------------------------------------------------------

## 12. Questions for Review

| # | Question |
|---|---|
| 1 | **Hosting budget:** start with the recommended AWS setup, or the lower-cost single-server start (Section 9.1)? |
| 2 | **Domain name** for `app.` and `www.`? (Needed before staging.) |
| 3 | **Code hosting:** GitHub, or another service? |
