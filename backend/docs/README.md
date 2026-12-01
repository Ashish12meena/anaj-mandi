# Backend Documentation

Spring Boot backend for the Grain Trading & Mandi Firm Management System.

| Document | What it covers |
|---|---|
| [setup.md](setup.md) | Install the tools, create the local database, run the backend |
| [configuration.md](configuration.md) | The YAML files, profiles and environment variables |
| [database.md](database.md) | How the tables are created from `sql/v1`, resetting the database, changing a table |
| [architecture.md](architecture.md) | **Start here for code.** Layers, import rules, the doors, naming, the eight steps for a new endpoint, errors and envelope, differences from the reference architecture |

## At a glance

| | |
|---|---|
| Language | Java 23 (the JDK on the development machine; move to 25 LTS before production) |
| Framework | Spring Boot 4.2 (Spring Web MVC) |
| Build | Maven (wrapper included: `mvnw` / `mvnw.cmd`) |
| Configuration | YAML (`src/main/resources/application*.yaml`) |
| Database | PostgreSQL 17+, Spring Data JPA (Hibernate); 45 entities validated against the tables on every start |
| Tables | Plain SQL in [`../../sql/v1`](../../sql/v1), one file per module |
| Structure | Layered: `api` → `application` → `domain`, with `infrastructure` and `common`; rules checked by ArchUnit (`LayerRulesTest`) |
| API | REST + JSON under `/api/v1`, standard envelope, `X-Request-Id` on every response; OpenAPI at `/v3/api-docs` |

## Quick start

```powershell
cd D:\Project\mandi\backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev,db-init"   # first time: creates the tables
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"           # every time after that
```

Then open <http://localhost:8080/api/v1/system/info>. It shows today's business date and the financial
year in the standard envelope. <http://localhost:8080/actuator/health> shows the database status.

Related documents: [PRD v2](../../prd/v2/grain_trading_mandi_management_prd_v2.md) ·
[Data model v2](../../prd/v2/logical_data_model_v2.md) ·
[Tech stack](../../prd/v2/tech_stack_v1.md) ·
[Database schema](../../sql/v1/README.md)
