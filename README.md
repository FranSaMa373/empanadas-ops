# Empanadas Ops

![CI](https://github.com/FranSaMa373/empanadas-ops/actions/workflows/ci.yml/badge.svg)

**Try it:** [empanadas-demo.vercel.app](https://empanadas-demo.vercel.app)

| User | Email | Password |
|---|---|---|
| Owner (Dueño) | `duenio@demo.com` | `empanadas123` |
| Employee (Empleado) | `empleado@demo.com` | `empanadas123` |

The login page has one-click buttons for both. The employee cannot see costs or purchases.
All data is fictitious, and the free server may take about a minute to wake up on the first load.

Empanadas Ops is the operations system for an Argentine empanada shop, built alongside one real family business. The owner gets recipe costing that follows inflation (the cost of each empanada comes from the latest supplier prices), a stock ledger for supplies and empanadas, and fixed costs with a break-even point. The counter staff get a screen that copies the paper order slip, printed 80 mm tickets for the counter and the kitchen, and a live kitchen board that updates on every device. The panel keeps showing data without a connection, and order moves made offline are sent when the connection is back. Phone and paper always remain the fallback.

> **Status:** `0.3.0-alpha.1`, being tested in the shop. Release R1 is complete; see the [roadmap](#status-and-roadmap).
> **Language:** the UI is in Spanish (Argentina) on purpose, because its users are the shop's owner and staff. Code, comments and docs are in English.
> **Data:** this repository contains no real business data. Menu, prices and costs in examples are fictitious.

## Features

**Counter and kitchen**
- **Order taking** on a screen that copies the shop's paper slip: oven-baked and fried counts per flavour, pickup time in 5-minute slots within the day's opening hours (or "counter, now"), a daily order number, and the cheapest combination of combos applied automatically. Prices and combos are frozen on the order.
- **Printed tickets:** two 80 mm copies (counter and kitchen) printed from the browser to a thermal printer through a print queue; printing moves the order to "in preparation" and takes its empanadas out of stock.
- **Live kitchen board:** a kanban of tonight's orders (taken, in preparation, ready for pickup, picked up, cancelled) that updates over Server-Sent Events, with sound alerts for new orders and upcoming pickups. Payment (Mercado Pago or cash) is tracked apart from preparation.
- **Offline mode:** loaded data stays visible and the app opens without a connection (service worker plus a persisted query cache); board moves made offline are queued and sent in order when the connection returns.
- **Weekly opening hours** with several intervals per day; pickup slots and opening days are derived from them.

**Back office (owner only)**
- **Supplies and purchases:** units and conversions, purchases from supplier tickets (register, edit, void) with automatic recalculation of each supply's current cost.
- **Recipes and costing:** ingredient quantities and batch yield per recipe, cost per empanada and per dozen.
- **Catalog:** price lists, owner-defined combos, contribution margin per empanada and per combo, and a price quoter.
- **Stock:** an append-only ledger of movements (in, out, adjustment by count, production from a recipe) for supplies and empanadas.
- **Finances:** fixed costs with their frequency and amount history, break-even in dozens per day and per week, and a daily cash close.

**Users and accounts**
- **User management (owners):** create users with a role (owner or employee), edit their alias, change roles, deactivate and reactivate, and reset a forgotten password. Nobody can deactivate themselves, and the last active owner cannot be deactivated or demoted.
- **My account (everyone):** change your own alias, shown in the menu with your role, and your password; the change closes your other sessions.
- **Password rule and session safety:** at least 10 characters, 3 digits and no spaces for every new password; a per-account attempt limit on the current-password check; deactivating someone, changing their role or resetting their password closes their sessions and live streams, and every API request rechecks that the session's user still exists, is active and keeps the same role.

## Screenshots

| | |
|---|---|
| ![Login page with the demo panel](docs/images/login.png) | ![Live order board](docs/images/pedidos.png) |
| Login with the one-click demo panel. | Tonight's orders on the live board ("Pedidos"). |
| ![Order taking screen](docs/images/toma-pedido.png) | ![Catalog margins](docs/images/costos.png) |
| Order taking ("Tomar pedido"), copying the paper slip. | Price, recipe cost and margin per empanada ("Catálogo › Márgenes"). |

## Stack

| Layer | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4.1, Spring Modulith 2.1, Spring Security, Spring Session JDBC, Spring Data JPA |
| Database | PostgreSQL 18, Flyway |
| Frontend | React 19, TypeScript 5.9, Vite 8, Tailwind CSS 4, React Router 8, TanStack Query 5 |
| API contract | OpenAPI (springdoc 3.2) with generated TypeScript types (`openapi-typescript`) |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers, Spring Modulith module verification, Playwright scripts |
| Infrastructure | Docker, Docker Compose, Caddy, GitHub Actions, Vercel, Render, Neon |

## Architecture

A **modular monolith** with Spring Modulith: one Spring Boot application split into business modules (`usuarios`, `abastecimiento`, `productos`, `catalogo`, `stock`, `finanzas`, `pedidos`, `tablero`, plus a small `shared` kernel). Each module exposes a small public API and keeps everything else under `internal`; the allowed dependencies between modules are declared and checked by a test (`ApplicationModules.verify()`). Modules talk through public interfaces or domain events. The React frontend is organised by feature and talks to the backend through one fetch client, with types generated from the OpenAPI contract.

```
Browser (React SPA) ──/api──▶ Spring Boot (modular monolith) ──▶ PostgreSQL
        ▲                          │
        └──── SSE /api/pedidos/eventos (live board)
```

Domain names are in Spanish (`pedido`, `insumo`, `compra`) because they mirror the shop's vocabulary. The full design, data model and decision log are in [docs/architecture.md](docs/architecture.md).

## Key technical decisions

- **Money as `long` cents.** Totals and prices are whole cents; supply unit costs are `numeric(18,6)` so cheap ingredients keep their precision, and rounding happens once, at the end.
- **Cost computed at read time.** A product's cost is calculated from its recipe and the current supply costs when it is read, so price changes show up immediately and there is no stored cost to go stale. A supply's current cost is its last purchase price (replacement cost), the number that matters under inflation.
- **PostgreSQL only, no Redis or broker.** The print queue is the set of orders waiting to print, live-board events stay in process, and durable work goes through PostgreSQL too: Spring Modulith's event publication registry and, for the planned WhatsApp inbox, a table read with `SELECT … FOR UPDATE SKIP LOCKED`. One less piece to operate.
- **SSE for the live board,** not WebSockets: the server only pushes. Events carry no order data; the client refetches, so SSE is never the source of truth, and polling remains as a fallback.
- **Idempotency keys on every command.** An `Idempotency-Key` header (stored in PostgreSQL for 24 hours) makes a double click or a retry after a network error register one purchase or one stock movement, not two.
- **Session auth, not JWT.** Email and password (BCrypt, cost 12) with the session stored in PostgreSQL through Spring Session: revoking a session is deleting a row, and the panel works on a LAN without an external identity provider. CSRF protection, `httpOnly` cookies, role checks per endpoint and a login rate limit.
- **Append-only history.** Stock is a ledger that is never edited or deleted; an edited purchase keeps its code and the earlier version as history; orders freeze their prices.
- **Synchronised contract.** TypeScript types are generated from OpenAPI and committed, so a backend contract change breaks the frontend build instead of a user.

## Repository layout

```
.
├─ backend/     # Spring Boot application (Maven)
├─ frontend/    # React + TypeScript + Vite
├─ deploy/      # Docker Compose for development and production (Caddy, backups)
├─ docs/        # architecture, deploy guide, changelog, product and design system
└─ .github/     # CI workflow
```

## Running locally

**Requirements:** JDK 25, Node.js (LTS) and Docker.

```bash
# 1. Database
docker compose -f deploy/docker-compose.yml up -d

# 2. Environment variables (in your shell or your IDE's run configuration)
export DB_URL=jdbc:postgresql://localhost:5432/empanadas
export DB_USERNAME=empanadas
export DB_PASSWORD=empanadas
# Only needed on the first start, to create the initial owner.
export BOOTSTRAP_OWNER_EMAIL=owner@example.com
export BOOTSTRAP_OWNER_PASSWORD=<a-long-password>

# 3. Backend
cd backend
./mvnw spring-boot:run

# 4. Frontend (in another terminal)
cd frontend
npm install
npm run dev
```

The backend listens on `:8080` and the frontend on `:5173`. Vite proxies `/api` to the backend, so the browser sees a single origin and cookies work without CORS. These values are for local development only.

| Variable | Required | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Yes | PostgreSQL connection |
| `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD` | First start only | Create the first owner when the `usuario` table is empty; they do nothing afterwards |
| `SPRING_PROFILES_ACTIVE=prod` | Production | `Secure` cookie, Swagger and OpenAPI off, only `/actuator/health` exposed, client IP from the proxy's `X-Forwarded-For` |

There is no public sign-up. The first owner comes from the bootstrap variables.

**Counter PC printing:** set the 80 mm thermal printer as the system default (graphics mode) and open Chrome with `--kiosk-printing` so tickets print without a dialog:

```bash
google-chrome --kiosk --kiosk-printing http://<server>/pedidos/nuevo
```

Keep the print queue open on one PC only: the backend does not yet hand out queued orders, so two PCs would print the same ticket.

**API types:** `frontend/src/api/schema.d.ts` is generated from `/v3/api-docs` and committed. Regenerate it with `cd frontend && npm run api:types` while the backend runs on `:8080`.

## Testing

```bash
cd backend && ./mvnw verify                  # needs Docker (Testcontainers)
cd frontend && npm run lint && npm run build # lint + typecheck + build
```

- **Backend:** unit tests for the pure calculators (costs, prices and combos, break-even), web tests with MockMvc for endpoints, permissions and errors, integration tests against a real PostgreSQL started by **Testcontainers** (locks, migrations, idempotency), and a Spring Modulith test that verifies the module boundaries.
- **Frontend:** **Playwright** scripts that check the production build against a mocked API: offline mode, the live board over SSE, sound alerts, and offline board moves. See [frontend/README.md](frontend/README.md) for the commands.
- **CI:** GitHub Actions runs the backend and frontend jobs on every pull request, each only when its folder changed.

## Deploy

The [deploy guide](docs/deploy.md) covers two paths, plus the public demo:

- **Free tier for the trial stage:** frontend on Vercel (rewrites `/api` to the backend named by the Vercel project's `BACKEND_URL` variable, so the browser keeps a single origin and no backend URL is committed), backend on Render as a Docker web service ([render.yaml](render.yaml)) and PostgreSQL on Neon. It costs nothing; the backend sleeps after 15 minutes without traffic and takes a while to wake up.
- **One installation per shop:** every installation (the shop, the demo, a new shop) deploys the same `main` with its own Neon, Render and Vercel projects; only the variables change (`BACKEND_URL`, `VITE_NOMBRE_LOCAL` for the shop's name, the database and the first owner). See [docs/deploy.md §12](docs/deploy.md#12-adding-an-installation-a-new-shop).
- **Public demo:** one more installation from `main`, running the `demo` Spring profile (fictitious data, protected demo accounts) and a frontend built with `VITE_DEMO_MODE` (one-click login panel). See [docs/deploy.md §11](docs/deploy.md#11-demo-instance).
- **VPS:** Docker Compose with Caddy (automatic HTTPS), the `prod` profile and daily PostgreSQL backups, plus how to migrate the data from Neon.

## Status and roadmap

- [x] **R0 — Foundations:** repository, CI, migrated database, authentication and the frontend shell.
- [x] **R1 — Operations and costing:** catalog, supplies, recipes, stock, fixed costs and break-even, counter orders, printed tickets, manual payment, cash close, live kitchen board and offline mode (`0.2.0-alpha.1`).
- [ ] **R2 — Owner assistant on WhatsApp (next):** the owner records purchases and expenses by message, with confirmation and undo, and gets an alert when a price rise cuts a product's margin.
- [ ] **R3 — Customer bot:** WhatsApp orders in natural language with human review, scheduled pickup and online payment.
- [ ] **R4 — Full management:** sellable quantity from stock, dashboard, margin per channel and delivery platforms.

## Documentation

- [Architecture and decisions](docs/architecture.md)
- [Deploy: free tier and VPS](docs/deploy.md)
- [Changelog](docs/CHANGELOG.md)
- [Product context](docs/product.md)
- [Design system](docs/design-system.md)
- [Frontend notes](frontend/README.md)

## Author

Built by **Francisco San Martín** · [GitHub @FranSaMa373](https://github.com/FranSaMa373)

All rights reserved until a license is chosen.
