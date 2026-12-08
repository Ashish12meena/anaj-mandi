# Backend Setup

## 1. Tools

| Tool | Version | Notes |
|---|---|---|
| JDK | **23** | Already installed on the development machine (`C:\Program Files\Java\jdk-23`). Java 25 (LTS) is recommended before production |
| Maven | Not needed | The project includes the Maven wrapper (`mvnw.cmd`), which downloads Maven 3.9.11 on first use |
| PostgreSQL | 17 or later | Installed locally (or in Docker later) |
| IDE | Any | IntelliJ IDEA or VS Code with the Java extensions; open the `backend` folder as a Maven project |

Check Java:

```powershell
java -version        # must show version "23..." or later
```

If more than one JDK is installed, set `JAVA_HOME` to the JDK 23 folder before running `mvnw.cmd`.

## 2. Create the local database

The backend connects to **`localhost:5432`, database `mandi_dev`, user `root`**.

PostgreSQL has no `root` user out of the box (its built-in superuser is `postgres`). If you
haven't created `root` yet, run this once in `psql` as `postgres`:

```sql
CREATE ROLE root LOGIN PASSWORD 'your-password';
CREATE DATABASE mandi_dev OWNER root;
```

If `root` already exists, only the second line is needed.

**Put the password in `backend/.env`** (already created, git-ignored, never committed):

```properties
DB_USERNAME=root
DB_PASSWORD=your-password
```

`application.yaml` reads `.env` on start. The same file holds every other setting (host, port,
database name, pool size, server port); see [configuration.md](configuration.md) §2. A new
developer copies `.env.example` to `.env` and fills it in.

## 3. Create the tables (first time only)

```powershell
cd D:\Project\mandi\backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev,db-init"
```

The `db-init` profile runs the 15 module SQL files from `sql/v1` in order
and creates all 47 tables. Run it **only on an empty database**. See
[database.md](database.md) to start again from scratch.

### 3a. Load the development mandis (first time only)

A fresh database has no mandis, so **Create firm** has no standard charges to copy. Load the
development data once, after the tables exist:

```powershell
psql -h localhost -U root -d mandi_dev -v ON_ERROR_STOP=1 -f D:\Project\mandi\sql\dev\seed_dev.sql
```

It adds the system crops (wheat, paddy, maize, mustard) and three mandis with published standard
settings: **Khanna** (the app default), Rajpura and Karnal, the same as the design preview.
Running it a second time stops at the first duplicate and changes nothing. Never run it on
staging or production.

### 3b. The first platform administrator

On a server, keep mandis and crops in the admin area (`/admin`) instead of the seed. An
administrator is a registered user with a `platform_admins` row. To make the first one: register
the number in the app, set `ADMIN_BOOTSTRAP_MOBILE` to it (environment or `backend/.env`) and
restart. While no administrator exists, that user becomes one (the log says so); after that the
setting does nothing.

## 4. Run the backend

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

| Address | What |
|---|---|
| <http://localhost:8080/api/v1/system/info> | Reference endpoint: business date and financial year, in the standard envelope |
| <http://localhost:8080/actuator/health> | Health check, including the database connection |
| <http://localhost:8080/swagger-ui.html> | API explorer (the API is added module by module) |
| <http://localhost:8080/v3/api-docs> | OpenAPI description (used by the frontend's `npm run gen:api`) |

## 5. Build and test

```powershell
.\mvnw.cmd test        # layer rules, domain, web tests (no database needed)
.\mvnw.cmd package     # builds target\mandi-backend-0.1.0-SNAPSHOT.jar
java -jar target\mandi-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
```

`mvnw.cmd test` runs `LayerRulesTest` (architecture), plain JUnit domain tests and `@WebMvcTest` web
tests. A class in the wrong layer fails the build; see [architecture.md](architecture.md) §8.

## 6. Running with the frontend

Start the backend on port 8080 first, then the frontend (`frontend/docs/setup.md`).
The frontend forwards `/api`, `/actuator` and `/v3/api-docs` to the
backend, so both work from <http://localhost:5173>. Its home page calls
`/api/v1/system/info`.

**Testing sign-in locally** (`npm run dev` uses the backend for sign-in and firms):

1. Open <http://localhost:5173/register>, enter a name, any valid 10-digit mobile number and a
   password.
2. No SMS is sent. With the `dev` profile the code is always **`123456`**, for every number
   (`app.otp.fixed-code` in `application-dev.yaml`). It is also in the backend console, on a line
   like `DEV SMS (not sent) to=+91 ******3210 otp=123456`.
3. After the code, **Create firm** opens. Leave the mandi on the default (Khanna) or pick one.
4. The app opens on the new firm. Log out and log in again with the mobile and password; try
   "Forgot password?" (code `123456` again).

The other screens still show sample data until their endpoints are built.

## Troubleshooting

| Problem | Fix |
|---|---|
| `release version 23 not supported` | Maven is using an older JDK. Set `JAVA_HOME` to JDK 23 |
| `Connection refused` on startup | PostgreSQL is not running, or DB_URL / port is wrong |
| `password authentication failed for user "root"` | `DB_PASSWORD` in `.env` is empty or wrong, or the `root` role doesn't exist (step 2) |
| `database "mandi_dev" does not exist` | Run the `CREATE DATABASE` line in step 2 |
| Create firm says no mandis are set up | Load the development mandis (step 3a) |
| `relation "users" already exists` | You ran `db-init` on a database that already has the tables. Use the `dev` profile only, or reset ([database.md](database.md)) |
| `Port 8080 already in use` | Another backend is running; stop it or set `$env:PORT = "8081"` |
