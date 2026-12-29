# Backend Configuration

All configuration is YAML, in `src/main/resources`.

## 1. Files and profiles

| File | When it applies | Contents |
|---|---|---|
| `application.yaml` | Always | Database connection (defaults + environment variables), JPA settings (`ddl-auto: validate`, `open-in-view: false`, UTC, batching), Flyway, server port, health endpoints, OpenAPI paths, `app.*` settings |
| `application-dev.yaml` | Profile `dev` | DEBUG logging for `com.mandi`, SQL logging, full health details |

Planned later: `application-staging.yaml` and `application-prod.yaml`.
Their secrets come only from environment variables or the secret store,
never from files.

## 2. Environment variables and the `.env` file

Every value that differs between machines is an environment variable, with a default after the
`:` in the YAML (`${DB_PORT:5432}`).

| Where the value comes from | Used on |
|---|---|
| `backend/.env` (git-ignored), read by `spring.config.import` in `application.yaml` | Your machine |
| Real environment variables (secret store, container settings) | Servers: no `.env` file there |

**A real environment variable always wins over `.env`** (checked: `DB_NAME=no_such_db` set in
the environment beat the `.env` value). `.env.example` is the committed template: copy it to
`.env` on a new machine.

| Variable | Default | Meaning |
|---|---|---|
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5432` | PostgreSQL port |
| `DB_NAME` | `mandi_dev` | Database name |
| `DB_USERNAME` | `root` | Database user |
| `DB_PASSWORD` | empty | Database password: **local `.env`, servers the secret store** |
| `DB_URL` | built from host / port / name | Full JDBC URL instead of the three above; leave unset normally (an empty `DB_URL=` line would break the connection) |
| `DB_POOL_SIZE` | `10` | Maximum connections per backend instance |
| `DB_POOL_MIN_IDLE` | `2` | Connections kept open when idle |
| `DB_CONNECTION_TIMEOUT_MS` | `10000` | How long a request waits for a free connection |
| `FLYWAY_BASELINE` | `false` | `true` for **one** start only, on a database whose tables were created before Flyway ([database.md](database.md) §4) |
| `PORT` | `8080` | HTTP port |
| `APP_BUSINESS_TIME_ZONE` | `Asia/Kolkata` | Time zone of business dates |
| `SESSION_COOKIE_SECURE` | `true` | Session cookie sent over HTTPS only. **`.env` sets `false`** so login works on `http://localhost` |
| `SESSION_IDLE_TIMEOUT` | `7d` | Logged out after this long without use. Closing the browser does not log out |
| `SMS_PROVIDER` | `log` | Where OTPs go. `log`: development only, the code is written to the local log and nothing is sent. A real provider (MSG91) comes before go-live |
| `OTP_FIXED_CODE` | empty; **`123456` with the `dev` profile** | Development only: every OTP is this code, for every mobile number. Empty = random codes. The app refuses to start with a fixed code and a real `SMS_PROVIDER` |
| `SMS_API_KEY`, `SMS_SENDER_ID` | (commented out) | For the real SMS provider; not read yet |

The `.env` format is `NAME=value`, one per line, `#` for comments, and no quotes needed.

Connection pool settings that are the same everywhere (HikariCP, times in milliseconds):

| Setting | Value | Why |
|---|---|---|
| `pool-name` | `mandi-db` | Easy to find in logs and metrics |
| `idle-timeout` | `600000` (10 min) | Spare connections are closed after 10 minutes unused |
| `max-lifetime` | `1800000` (30 min) | Connections are renewed before PostgreSQL or a proxy drops them |
| `ApplicationName` | `mandi-backend` | Shows in `pg_stat_activity`, so you can see which connections are the backend's |
| `reWriteBatchedInserts` | `true` | Many rows inserted together (journal lines, stock movements) go in one round trip |

## 3. Adding a new variable

1. Use it in YAML with a default: `some-setting: ${MY_VARIABLE:default}`.
2. Add it to **both** `.env.example` (committed, empty or default value) and your `.env`.
3. Add a row to the table above.

## 4. Application settings (`app.*`)

| Key | Value | Meaning |
|---|---|---|
| `app.name` | `${spring.application.name}` | Shown by `/api/v1/system/info` |
| `app.business-time-zone` | `${APP_BUSINESS_TIME_ZONE:Asia/Kolkata}` | Time zone of business dates: purchase date, lock date, "today", financial year |
| `app.sms.provider` | `${SMS_PROVIDER:log}` | Which `SmsPort` adapter sends OTPs |
| `app.otp.fixed-code` | `${OTP_FIXED_CODE:}`; `application-dev.yaml`: `123456` | Fixed development OTP (`OtpSafetyCheck` guards it) |

**Switching to real SMS** (when the provider account exists): set `app.sms.provider` (or
`SMS_PROVIDER`) to the provider, and remove `app.otp.fixed-code` from `application-dev.yaml`
(or set `OTP_FIXED_CODE` empty). Codes are then random and sent by SMS; no screen changes.

They bind to the record `infrastructure.config.properties.AppProperties`: the one
`infrastructure` package other layers may import ([architecture.md](architecture.md) §4.2).

The JVM default time zone is set to UTC in `MandiApplication`, so system
timestamps (`created_at`, etc.) are always UTC. Code that needs "today"
for a business rule uses `BusinessCalendar.today(clock.instant(), businessTimeZone)`,
never the server's zone, and takes "now" from the `Clock` bean (`AppConfig`).

## 5. Other notable settings

| Setting | Why |
|---|---|
| `spring.jpa.hibernate.ddl-auto: validate` | Entities are checked against the real tables on start; Hibernate never creates or changes tables |
| `spring.jpa.open-in-view: false` | No lazy loading after the transaction ends (no surprise queries from controllers) |
| `hibernate.jdbc.time_zone: UTC`, `batch_size: 50`, ordered inserts/updates | Timestamps in UTC; many rows saved in few round trips |
| `spring.threads.virtual.enabled: true` | Java 21+ virtual threads: handles many requests with few resources |
| `server.shutdown: graceful` | Finishes running requests before stopping (no half-saved purchases on deploy) |
| `management.endpoints.web.exposure.include: health,info` | Only health and info are public; nothing else from Actuator |
| `spring.flyway.*` | Creates and upgrades the tables before `validate` checks them; a failed file is rolled back and the backend does not start |
| `logging.pattern.level: "%5p [%X{requestId:-}]"` | Every log line shows the request id from `RequestIdFilter` |

## 6. Local overrides

Machine-specific values go in `backend/.env` (section 2). Never put a password in a YAML file.
