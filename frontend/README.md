# Frontend — Empanadas Ops

React 19 + TypeScript + Vite 8 + Tailwind 4. The UI copy is in Spanish (Argentina) on purpose; code and notes are in English.

## Commands

```bash
npm install          # install dependencies (once)
npm run dev          # dev server on http://localhost:5173
npm run build        # typecheck + production build into dist/
npm run preview      # serve dist/ locally
npm run lint         # oxlint
npm run typecheck    # TypeScript only
npm run api:types    # regenerate types from the backend (needs :8080 running)
npm run sin-conexion # offline check with Playwright (needs npm run preview running)
node scripts/tablero-en-vivo.mjs  # live board (SSE) check with Playwright, against dist/ (needs npm run build)
node scripts/alertas-sonido.mjs   # sound alerts check with Playwright, against dist/ (needs npm run build)
node scripts/usuarios.mjs         # My account and Configuración › Usuarios check with Playwright, against dist/ (needs npm run build)
node scripts/demo.mjs             # demo login panel check with Playwright, against dist/ (pass the same VITE_DEMO_MODE as the build)
```

## Demo mode

Building with `VITE_DEMO_MODE=true` (for example `VITE_DEMO_MODE=true npm run build`, or the
environment variable in the demo's Vercel project) adds a "Demo" panel under the login card: the
shared password `empanadas123`, one-click "Entrar como Dueño" / "Entrar como Empleado" buttons
(`duenio@demo.com`, `empleado@demo.com`, they use the same login as the form) and a note that the
free server may take about a minute to wake up. It is read at build time: without it the login is
unchanged and the panel is left out of the bundle. Use it only for the public demo, never for the
shop's instance.

## How it connects to the backend

In development Vite acts as a proxy: every `/api/**` request is forwarded to
`http://localhost:8080`. For the browser it is the same origin, so the
`SESSION` cookie and CSRF work without CORS.

In production Caddy (VPS) or Vercel (free tier) does the same job: it serves `dist/` and proxies `/api`.
On Vercel the proxy is `vercel.ts`, which Vercel runs at build time.

## Per-installation variables

Every installation builds the same code; what changes is set in its Vercel project (Settings →
Environment Variables) and read **at build time**, so a change needs a redeploy:

- **`BACKEND_URL`** (Vercel build, required): the backend that `vercel.ts` proxies `/api/*` and
  `/actuator/health` to, for example `https://empanadas-backend.onrender.com`. It must start with
  `https://`; a trailing `/` is ignored. Without it, or with another scheme, the Vercel build fails
  with a message instead of deploying a frontend that proxies nowhere. `npm run build` does not
  read it (only Vercel runs `vercel.ts`). To see what Vercel would get:
  `BACKEND_URL=https://example.onrender.com node -e "import('./vercel.ts').then((m) => console.log(JSON.stringify(m.config.rewrites, null, 2)))"`.
- **`VITE_NOMBRE_LOCAL`** (optional): the shop's name on the login, the sidebar, the connection-error
  screen and the browser tab (title and description of `index.html`). Unset or blank, it is "La Casa
  de las Empanadas" (`vite.config.ts` fills it in, `src/app/local.ts` exports it), for example
  `VITE_NOMBRE_LOCAL="Empanadas Don Pepe" npm run build`.
- **`VITE_DEMO_MODE`**: see Demo mode above.

## Structure

```
src/
├── api/          HTTP client (client.ts) and generated types (schema.d.ts)
├── app/          UI entry point, routes and shell
├── features/     one folder per feature (auth, inicio, pedidos...)
├── shared/       reusable components (ui/) and utilities (lib/)
├── index.css     design tokens (colours, radii, shadows)
└── main.tsx      mounts React into the DOM
```

Rule: screens use components from `shared/ui` and the tokens; they never write
loose colours. That way a redesign happens in `index.css` and `shared/ui`. The
design system is documented in [docs/design-system.md](../docs/design-system.md).

## Notes

- **`src/api/schema.d.ts` is committed.** CI cannot start the backend to
  regenerate it. Update it by hand with `npm run api:types` when the API changes.
- **The generated types are strict thanks to the backend.** The DTO records
  (`MeResponse`, `CsrfResponse`) annotate each field with `@NotNull`, and
  springdoc turns that into `required` in the OpenAPI document. If a field shows
  up with `?` in `schema.d.ts`, the Java record is missing that annotation; the
  field is not really optional.
- **TypeScript is pinned to 5.9**, not 7. `openapi-typescript` 7 uses the
  TypeScript compiler API, which version 7 (native) no longer exposes the same
  way (`ts.factory` / `ts.SyntaxKind` are `undefined`). Revisit when
  `openapi-typescript` ships TS 7 support.
- **Optional fields arrive as `null`, not `undefined`.** The generated type says
  `costoUnitario?: number`, but Jackson sends `null`. Compare with `== null`
  (covers both cases), never with `=== undefined`.
- **Router (React Router) and TanStack Query since R1.** `App.tsx` chooses between
  loading, error, login or the app; with a session, `AppRoutes` builds the routes
  inside `AppLayout`. `SoloDuenio` hides screens from employees, but that is UX:
  the real security is the backend's 403.
- **Server state = TanStack Query; form state = `useState`.** Each feature has
  its `queries.ts` with the query keys and hooks. After a mutation the affected
  keys are invalidated (registering a purchase invalidates purchases **and**
  supplies, because the backend recalculates the cost).
- **Business dates (`"2026-11-02"`) are not converted to `Date`.** `new Date`
  reads them as UTC midnight, which in Argentina is still the previous day. Use
  `shared/lib/fechas.ts`.
- **Money:** the API speaks in cents; `shared/lib/dinero.ts` formats and parses
  pesos in Argentine format (`10.000`, `10000,50`).
- **No `crypto.randomUUID()`:** it only exists on HTTPS or localhost, and the
  tablet opens the app over plain HTTP on the LAN.

## Offline (S4, S6)

- **Loaded data is saved in `localStorage`** (`empanadas-ops:consultas`, with
  `@tanstack/react-query-persist-client` and `@tanstack/query-async-storage-persister`,
  pinned versions): it lasts 24 h and is discarded when the `package.json`
  version changes (buster). If the shape of a response changes, bump the version.
  The print queue (it would reprint), the order-taking data and the quote are not
  saved. Logging out or a 401 from `/api/me` clears everything saved.
- **Offline**, queries pause with their data (no error screens), the pill
  "Sin conexión, datos de HH:MM" appears at the top and `apiFetch` rejects every
  request with a clear message (`src/api/conexion.ts`): nothing is sent. When the
  connection returns, the pill goes away and data is refetched. Opening the app
  offline uses the last saved user and confirms it with the server as soon as it
  is back.
- **Service worker** (`sw/sw.js`, built by a plugin in `vite.config.ts` only on
  `vite build`): caches `index.html` and the build files so the app opens
  offline; it never touches `/api`. Pages go network-first, and a new version
  takes control immediately. It is not installable: there is no manifest. It is
  not registered under `npm run dev`.

## Live board and sound (S2, S3)

- **A single subscription** (`features/pedidos/enVivo/tableroEnVivo.ts`, mounted in
  `App.tsx` when there is a session): an `EventSource` to `/api/pedidos/eventos`
  (same origin, with the cookie). Each event invalidates all of `pedidos` (print
  queue included), grouping bursts into one reload; on (re)connect it refetches
  once, because SSE is not the source of truth. Offline or on logout it closes;
  when back, it reopens. If the browser stops retrying (401, 503), it retries with
  growing backoff up to 60 s.
- **Fallback polling:** with the stream up, the board and the print queue poll
  every 30 s (`useRefrescoPedidos`); if it is down for more than 6 s, they go back
  to 10 s and 5 s.
- **`X-Origen`:** every change to `/api/pedidos` carries the tab id
  (`src/api/origen.ts`, in `sessionStorage`); the event echoes it, so an order
  taken here does not chime here.
- **Sound** (`features/pedidos/alertas/`, with Web Audio, no files): a new order
  from another tab or device, and an upcoming pickup (N minutes before `retiraA`,
  15 by default, order Pendiente or En preparación, once per order and day on this
  device). It never chimes for data restored offline. Mute and the minutes
  (Configuración › Pedidos, 5–60) are saved in this device's `localStorage`. Until
  the first tap the browser blocks audio: "Activar sonido" appears at the top.
  Each chime emits `empanadas:sonido` on `window` (the checks use it).
  `avisarPedidoPorConfirmar` is ready for the bot's orders (R3).
