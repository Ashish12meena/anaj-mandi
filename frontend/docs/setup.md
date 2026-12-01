# Frontend Setup

## 1. Tools

| Tool | Version |
|---|---|
| Node.js | 24 LTS (tested with 24.21) |
| npm | 11 (comes with Node) |

## 2. Install and run

```powershell
cd D:\Project\mandi\frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The dev server forwards these addresses to
the backend on port 8080, so the app and API share one address like in
production:

| Path | Goes to |
|---|---|
| `/api/...` | Backend REST API |
| `/actuator/...` | Backend health check |
| `/v3/api-docs` | Backend OpenAPI description |

## 3. Scripts

| Command | What it does |
|---|---|
| `npm run dev` | Development server with instant reload |
| `npm run typecheck` | TypeScript check (no output files) |
| `npm test` | Unit tests (Vitest) |
| `npm run lint` | Lint (oxlint) |
| `npm run build` | Type check + production build into `dist/` (includes the service worker) |
| `npm run preview` | Serve the production build locally |
| `npm run gen:api` | Generate API types from the running backend into `src/api/schema.d.ts` |

## 4. Windows: open the folder as `D:\`, not `d:\`

On Windows, **Vitest fails** if the terminal's current folder starts with
a small drive letter (`d:\Project\...`). The error is:

```
TypeError: Cannot read properties of undefined (reading 'config')
```

The same tests pass when run from `D:\Project\...`. VS Code sometimes
opens its terminal at `d:\`. Fix: run `cd D:\Project\mandi\frontend`
first, or open the folder in VS Code as `D:\Project\mandi`. `npm run dev`
and `npm run build` are not affected.

## 5. Troubleshooting

| Problem | Fix |
|---|---|
| Home page says "Server: Not reachable" | Start the backend (`backend/docs/setup.md`) |
| `Port 5173 is in use` | Another dev server is running; stop it, or Vite picks the next free port |
| `npm run gen:api` fails | The backend must be running on port 8080 |
| Hindi text shows as boxes | Hard-refresh the page; the Devanagari font is bundled with the app |
