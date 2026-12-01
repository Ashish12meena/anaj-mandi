# anaj-mandi

Grain Trading & Mandi Firm Management System: a record-keeping tool for a mandi firm (purchases, sales, stock, party ledgers, cash and bank books).

| Folder | What it holds |
|---|---|
| [frontend/](frontend/) | React + Vite web app (installable PWA). See [frontend/README.md](frontend/README.md) |
| [backend/](backend/) | Spring Boot (Java 23) API. See [backend/README.md](backend/README.md) |
| [sql/](sql/) | Database scripts, one file per module. See [sql/v1/README.md](sql/v1/README.md) |
| [prd/](prd/) | Product requirements, data model and tech stack |

## Run locally

1. Backend: copy `backend/.env.example` to `backend/.env`, fill in the database password, then follow [backend/README.md](backend/README.md).
2. Frontend: `cd frontend && npm install && npm run dev`, then open http://localhost:5173.
