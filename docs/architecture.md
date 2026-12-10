# Project architecture and structure

> Stack: **Java 25 + Spring Boot 4.1 + Spring Modulith** on the backend, **React + TypeScript** on the frontend and **PostgreSQL** as the only database.
> Note: dependency names and versions are verified when they are added (Spring Boot 4 renamed several starters).

---

## 1. Summary of decisions

| Topic | Decision |
|---|---|
| Backend | Java 25 (LTS), Spring Boot 4.1, Maven |
| Style | **Modular monolith** with Spring Modulith, event-based communication and ports/adapters at the edges |
| Database | PostgreSQL 18, Flyway (migrations), `ddl-auto=validate` |
| Queues | **No Redis**: inbox table in Postgres + Modulith event publication registry |
| Real time | SSE (Server-Sent Events) to the board |
| Auth | **Local login with email and password** (BCrypt, cost 12) + session in Postgres via Spring Session JDBC; role-based authorization `DUENIO` (owner) / `EMPLEADO` (employee). No OAuth, no JWT |
| Frontend | React + TypeScript + Vite + Tailwind + TanStack Query (arrives in R1), as a PWA |
| Front/back contract | OpenAPI (springdoc) → TypeScript types with `openapi-typescript`; `schema.d.ts` is committed and regenerated with `npm run api:types` |
| AI | LLM behind a port, **two separate interpreters** (customers and owner), the model never writes to the user |
| Repository | **A single repo (monorepo)** with `backend/`, `frontend/`, `deploy/` and `docs/` |
| Delivery | Out of scope. PedidosYa is recorded as a channel with a **daily summary** |

## 2. Scope covered by this architecture

Two products in one, delivered in steps:

1. **Operations:** orders (WhatsApp, phone, counter), real-time board, payments, scheduled pickup.
2. **Business management:** supplies, recipes, cost per empanada and per dozen, purchases and expenses, fixed costs and break-even point, margin per channel, and a **WhatsApp assistant for the owner** that records purchases and expenses.

| Delivery | Content | Modules |
|---|---|---|
| **Step 0** | Spreadsheet with 1 or 2 real recipes (no code) | — |
| **R0** Foundations | Repo, CI, auth, migrated database, empty deployment | `usuarios`, `shared` |
| **R1** | Catalog, supplies, recipes and cost per dozen, fixed costs and break-even, manually entered orders, board, manual payments | `catalogo`, `abastecimiento`, `productos` (recipes), `finanzas`, `pedidos`, `pagos`, `tablero`, `configuracion` |
| **R2** | Owner assistant (purchases and expenses) and inflation margin alert | `asistente`, `mensajeria` |
| **R3** | Customer bot, scheduled pickup, upfront payment, pilot with human review | `conversaciones`, `clientes`, `notificaciones` |
| **R4** | "Predictable quantity" and availability for sale based on stock, full dashboard, PedidosYa channel (summary or import) | `stock`, `finanzas` |

R2 and R3 can be swapped depending on what the demand test shows.

**Stock brought forward (2026-11-05):** supply and empanada stock, planned for R4 as "estimated stock with counting", already exists as a **movement ledger** (module `stock`, §6.3.3): purchases move it automatically and a count is an adjustment. The "predictable quantity" and availability for sale are still pending.

## 3. Principles

1. **Modular monolith:** one deployable application, modules with tool-verified boundaries.
2. **Events between modules:** nobody calls into another module's internals; domain events are published.
3. **Ports and adapters:** WhatsApp, the LLM, payments and backups sit behind interfaces.
4. **Pure domain:** calculation rules (prices, costs, break-even) are functions without Spring or a database, easy to test.
5. **The AI model only proposes data:** it never decides prices, never executes actions, never writes to the user.
6. **Simple first:** a single JVM, a single database, no microservices or brokers.
7. **Everything important leaves a trace:** status history and a log of assistant actions.

## 4. Repository

### 4.1 One repo or several? → Just one (monorepo)

**Why:**
- A single history, a single PR queue and a single place to search.
- An API change and its screen go in **the same commit** (front/back contract always in sync).
- A single CI with path filters, and the documentation versioned alongside the code.

**When it would be reconsidered:** if the system is deployed for several businesses, the **code** stays in the monorepo and the **configuration of each installation** (variables, domains, compose) lives in a separate private repo.

### 4.2 Structure

```
empanadas-ops/
├─ backend/                        # Maven · Java 25 · Spring Boot 4.1
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/sanmartin/empanadas_backend/   # see section 6.3
│     ├─ main/resources/
│     │  ├─ application.properties
│     │  └─ db/migration/          # V1__..., V2__... (immutable)
│     └─ test/java/...
├─ frontend/                       # React + TypeScript + Vite + Tailwind
│  ├─ src/
│  │  ├─ api/                      # client.ts (the only fetch) + generated schema.d.ts
│  │  ├─ features/                 # auth, inicio, pedidos, catalogo...
│  │  ├─ shared/                   # ui/ (components) and lib/ (utilities)
│  │  └─ app/                      # entry point; routes from R1 on
│  └─ package.json
├─ deploy/
│  ├─ docker-compose.yml           # development: postgres
│  ├─ docker-compose.prod.yml      # (planned) production: postgres + api + caddy
│  ├─ Caddyfile                    # (planned)
│  └─ scripts/                     # (planned) backup.sh, restore.sh, deploy.sh
├─ docs/                           # architecture and decisions
├─ .github/workflows/              # ci.yml (backend + frontend); deploy.yml (planned)
├─ .env.example
├─ .gitignore
└─ README.md
```

### 4.3 Workflow
- **Short-lived branches** and a PR to `main` even when working alone: CI runs and history is kept.
- **Conventional Commits** (`feat:`, `fix:`, `docs:`, `chore:`).
- **CI with path filters:** `backend/**` triggers the Java CI; `frontend/**`, the Node one.
- **Releases** with tags (`v0.1.0`); deployment comes from `main` or from a tag.
- **Immutable Flyway migrations:** if there is a mistake, it is fixed with a new migration.

### 4.4 Data and secrets
- The repository **contains no real data** from any business: menu, prices and costs are examples.
- Credentials, backups and customer data are never versioned.
- Secrets live only as environment variables; `.env` is ignored by Git and `.env.example` documents the variables.

## 5. Overview

```
                    ┌──────────────────────── VPS (Docker Compose) ────────────────────────┐
Customer WhatsApp ─►│ Caddy (HTTPS)                                                         │
Owner WhatsApp ────►│   ├─ /webhooks/* ─┐                                                   │
Tablet (React PWA)─►│   ├─ /api/*  ─────┼─► Spring Boot (a single JVM) ─► PostgreSQL        │
        ▲           │   └─ static files │      ├─ modules (Modulith)                         │
        └── SSE ────┤                   │      ├─ message inbox + worker (@Scheduled)        │
                    │                   │      └─ event publication registry                 │
                    └──────────────────────────────────────────────────────────────────────┘
                              │                    │                    │
                              ▼                    ▼                    ▼
                    WhatsApp Cloud API          LLM API         Mercado Pago (R3)
```

## 6. Backend

### 6.1 Stack

| Layer | Technology | Comment |
|---|---|---|
| Language | Java 25 | Records, `sealed`, pattern matching, virtual threads. No preview features |
| Framework | Spring Boot 4.1 | Modular starters (`webmvc`, `data-jpa`, `security`, `validation`) |
| Modules | Spring Modulith | Boundary verification, events and publication registry |
| Persistence | Spring Data JPA + Hibernate | `@Version`, `LAZY`, auditing (`@CreatedDate`/`@LastModifiedDate`) |
| Migrations | Flyway | Confirm PostgreSQL 18 support in the version brought by the BOM |
| Mapping | Lombok (MapStruct if mappings grow) | Lombok only in entities; DTOs and events as `record`. MapStruct is not in the `pom.xml` yet |
| Validation | Bean Validation | Plus our own domain validation |
| Security | Spring Security (local form login) + Spring Session (JDBC) | `httpOnly` cookie, CSRF with `XSRF-TOKEN`, BCrypt 12 passwords |
| API | springdoc-openapi | Source of the TypeScript client |
| Errors | `ProblemDetail` | Single error format. The domain throws `DatoInvalidoException` (400), `NoEncontradoException` (404) and `ConflictoException` (409) from `shared.exception`, without depending on Spring Web |
| Validation | Bean Validation in two places | Web DTOs only carry `@NotNull` (JSON shape and strict TypeScript types). Field rules (`@Positive`, `@Digits`, `@PastOrPresent`...) go on the **application command**, validated with `@Validated` on the service, so they protect every channel (REST and chatbot). Rules that need data (exists, active, compatible unit) are use-case or domain code. `@PastOrPresent` uses the system `Clock` with the business time zone |
| Observability | Actuator (today), structured logging and Sentry (pending) | `/actuator/health` public, the rest of actuator blocked |
| Tests | JUnit 5, Mockito, MockMvc, Testcontainers, `ApplicationModules.verify()`; explicit ArchUnit and `@ApplicationModuleTest` once there are layer rules and more modules | Real Postgres in tests |
| LLM | Own HTTP client or official SDK if one exists | Always behind a port |
| WhatsApp | `RestClient` + Jackson | There is no official Java SDK |
| Threads | `spring.threads.virtual.enabled=true` (pending, arrives with WhatsApp/LLM) | Useful for external calls |

### 6.2 Modules

| Module | Responsibility | Publishes | Consumes | Delivery |
|---|---|---|---|---|
| `shared` | Minimal shared kernel: `Dinero` (money), `Clock`, base errors | — | — | R0 |
| `usuarios` | Users, roles, session, authorized numbers; own account (alias and password) and the owner's user management (§6.3.7) | `SesionesRevocadas` (consumed by `tablero`). Public API: `UsuarioActualProvider`, `NombresUsuarios` | — | R0 |
| `configuracion` | Opening hours, channels and fees, texts, parameters (today the `configuracion` table has no keys in use: V20 deleted `finanzas.dias_abiertos`, `pedidos.apertura` and `pedidos.cierre`; the weekly schedule lives in `jornada_intervalo`, owned by `pedidos`, and the open days are derived from it) | `configuracion.actualizada` | — | R1 |
| `catalogo` | What the empanada sells for: price tiers (price per unit; Común (regular) by default) and their assignment to each product, owner combos, price calculator and contribution margins. Availability, categories and aliases are left out for now | —. Public API: `MargenesProductos` / `MargenUnidad` (margin per empanada for each active product), consumed by `finanzas`; `PreciosPedidos` / `PrecioOptimo` / `ComboAplicado` (cheapest price with automatic combos, `CalculadoraCombos`), consumed by `pedidos` | Public API `RecetasProductos` / `CostoProducto` from `productos` (`allowedDependencies`: `shared`, `productos`) | R1 (done) |
| `abastecimiento` | Supplies, purchases, expenses, units | `CompraRegistrada`, `CompraAnulada`, `CompraCorregida` (done); `gasto.registrado`, `insumo.costo_cambiado` (planned). Public API: `CostosInsumos`, `CantidadInsumo` | — | R1 |
| `productos` | The product is the empanada (the flavor): its recipe (yield, gross quantities) and its direct cost, computed on read | — (for now). Public API: `RecetasProductos` / `ProductoConReceta`, `CostoProducto` / `EstadoCosto`; `RecetasProductos.productosDeComanda()` / `ProductoDeComanda` (rows of the order ticket: active products in the owner's order, with short name) | Public API `CostosInsumos` from `abastecimiento` | R1 (done) |
| `stock` | Supply and empanada stock as an immutable movement ledger (inflow, outflow, adjustment); the balance is a rebuildable cache. Used by `pedidos` | —. Public API: `StockDePedidos` (deduct and return an order's empanadas, product balances for order taking) | `CompraRegistrada`, `CompraAnulada`, `CompraCorregida` (synchronous, same transaction); APIs `CostosInsumos`/`CantidadInsumo`, `RecetasProductos`/`ProductoConReceta` and `NombresUsuarios` | Brought forward from R4 (done) |
| `finanzas` | Fixed costs with their frequency and amount history, and break-even point per open day (done; the open days come from the `pedidos` schedule); margin per channel and dashboard (planned). Salaries are fixed costs in the `SUELDOS` category; there is no employee record. Owner only | `alerta_margen.generada` (planned) | Public APIs `MargenesProductos` from `catalogo` and `DiasDeAtencion` from `pedidos` (`allowedDependencies`: `shared`, `catalogo`, `pedidos`; `pedidos` does not depend on `finanzas`, so the graph stays acyclic); `receta.costo_cambiado`, orders and payments (planned) | R1 (partly: fixed costs and break-even done) |
| `pedidos` | Counter orders (Horno (baked) and Frita (fried) per flavor, frozen prices and combos, number of the day, pickup or Mostrador (counter)), print queue for the order ticket, statuses, manual payment (Mercado Pago or cash) as a separate status, weekly schedule with intervals per day and cash closing per day (§6.3.5). Planned: status history, nights that cross midnight, events | Public API `DiasDeAtencion` (days with opening hours, consumed by `finanzas`); `PedidoCambiado` (every change to an order, consumed by `tablero`, §6.3.6) | Public APIs `RecetasProductos` from `productos`, `PreciosPedidos` from `catalogo`, `StockDePedidos` from `stock`, `UsuarioActualProvider` / `NombresUsuarios` from `usuarios` (`allowedDependencies`: `shared`, `usuarios`, `productos`, `catalogo`, `stock`) | R1 (partly: manual entry, order ticket and cash closing done) |
| `pagos` | Mercado Pago payments (upfront payment, links). Today the manual payment is an order status, inside `pedidos` | `pago.registrado`, `pago.anulado` | — | R3 |
| `tablero` | SSE to the Pedidos (orders) screens (§6.3.6) | — | `PedidoCambiado` from `pedidos` and `SesionesRevocadas` from `usuarios` (`allowedDependencies`: `pedidos`, `usuarios`); conversations (R3) | R1 (orders done) |
| `mensajeria` | Webhook, inbox, sending, history, WhatsApp adapter | `mensaje.recibido` | send requests | R2 |
| `asistente` | Owner bot: commands, confirmation, action log | — | `mensaje.recibido`, `alerta_margen.generada` | R2 |
| `clientes` | Customers by phone number | — | — | R3 |
| `conversaciones` | Customer bot: state machine and order interpreter | `pedido.solicitado`, `conversacion.derivada_a_humano` | `mensaje.recibido` | R3 |
| `notificaciones` | Customer notices and reminders | — | `pedido.estado_cambiado`, `pago.registrado` | R3 |

**Decision:** the **business day** (jornada) and the **cash closing** live inside `pedidos`; if they grow, they get extracted.

**Dependency rules**
- A module only uses another module's **public API** (events and facade in its root package).
- Nobody depends on another module's `internal`. Verified with `ApplicationModules.verify()` and with ArchUnit.
- Cycles between modules are forbidden; they are broken with events.

### 6.3 Package structure

```
com.sanmartin.empanadas_backend
├─ EmpanadasBackendApplication.java
├─ shared/                        # open module (OPEN): its subpackages are public too
│  ├─ exception/                  # business exceptions, ApiExceptionHandler, ProblemDetailWriter
│  ├─ persistence/                # Auditable
│  └─ config/                     # Clock and business time zone, validation (ClockProvider), OpenAPI
├─ abastecimiento/                # R1: supplies and purchases (replacement cost)
├─ usuarios/                      # R0: login, session, roles
│  ├─ Rol.java                    # module public API
│  ├─ UsuarioActual.java
│  ├─ UsuarioActualProvider.java
│  ├─ internal/
│  │  ├─ domain/                  # Usuario (alias, owner guards), Email, Contrasenia (rule S3)
│  │  ├─ application/             # use cases (service), command/ (what comes in) and query/ (what goes out)
│  │  ├─ infrastructure/          # JPA, security (SecurityConfig, UserDetailsService)
│  │  └─ web/                     # AuthController, MeController, UsuariosController and DTOs
├─ pedidos/                       # R1: same shape
├─ productos/                     # Producto (the empanada) + Receta + IngredienteReceta; cost on read; public API: RecetasProductos, ProductoConReceta
├─ abastecimiento/                # public API: UnidadBase, CostoInsumo, CostosInsumos, CantidadInsumo and the purchase events; the rest in internal/
├─ stock/                         # movement ledger for supplies and empanadas; public API: StockDePedidos (used by pedidos)
└─ …
```

**What goes in each layer (pragmatic hexagonal, see ADR 13)**
- `domain`: pure rules and calculations, and each object's **invariants** (for example, a purchase's total is maintained by `addItem`). Entities carry JPA annotations; their logic does not call JPA.
- `application`: use cases, which orchestrate the domain and the **rules that need context** (that something exists, that it is not duplicated in the database, that another module allows it).
  - `command/`: what comes in to change something (`RegistrarCompra`), with Bean Validation, validated with `@Validated` on the service so every channel (REST, chatbot) gets the same rules.
  - `query/`: what goes out for reading (`CompraResumen`, `CompraDetalle`). Services return these records, not entities: the JPA entity does not leave the transaction.
- `infrastructure`: Spring Data repositories and adapters for external services (WhatsApp, LLM, payments), the latter always behind a port.
- `web`: API controllers and DTOs; web validation is shape only (`@NotNull`).

**Naming conventions:** technical verbs are in English (`get`, `update`, `add`, `lockByIds`, `nextCodigo`) and domain concepts in Spanish (`Compra`, `Insumo`, `anular`, `reemplazoDe`).

**Identifiers:** the `id` is a technical key and is never shown. What people see is a separate **business code** (for example `compra.codigo`, from the `compra_codigo_seq` sequence), which is kept when an edit replaces a record.

**Purchase code format:** the value object `CodigoCompra` (in `abastecimiento/internal/domain`) is the only one that knows the text: number 12 is shown as `CO-12` (prefix `CO-`, no leading zeros) and `CodigoCompra.parse` reads `CO-12`, `co-12`, ` CO-12 ` or `12` (anything else is not a code: `Optional.empty()`, no exception). The database stores the number (`bigint`, for sorting and for the sequence); the API exposes `codigo` (number) and `codigoVisible` (text), so the frontend does not format. The list search uses the same `parse`: if the whole text is a code, it filters by that exact code instead of the `LIKE`.

**Editing rules for a supply:** the name can always be changed (`Insumo.rename`; unique case-insensitively, excluding itself); the base unit only if the supply has no purchase item at all, voided or not (the service decides, because it needs data). Deactivate/reactivate is a soft delete (`deactivate`/`activate`, 409 if it was already in that state); an inactive supply is not listed by default (`?estado=ACTIVOS|INACTIVOS|TODOS`) and `Compra.addItem` rejects it. Concurrent editing is detected with the `version` sent by the client (409 if it does not match); the service locks the row (`lockByIds`) so a simultaneous purchase cannot slip in between the "has purchases" check and the unit change.

**Editing without changes:** `corregirCompra` builds a transient purchase from what came in (same `addItem` rules, without requesting a code from the sequence, never saved) and asks the original `isSameAs`; if it is equal, it returns the original without voiding or creating anything. The comparison is by content, not identity: JPA entities do not override `equals`/`hashCode`.

Events and DTOs as `record`; events as a `sealed interface` when there are variants.

### 6.3.1 Paginated lists

- **The database filters, sorts and paginates.** Lists that grow (purchases) are queried with a projection (`CompraResumen`) that loads no collections; only the page's rows reach the JVM. The detail (`CompraDetalle`) is requested separately (`GET /{id}`) and is the only one that loads the items (`@EntityGraph`).
- **Contract:** `GET /api/compras?texto=&estado=VIGENTES|ANULADAS|TODAS&desde=&hasta=&pagina=0&tamanio=20` (`texto` can be a code, `CO-12`) returns `Pagina<T>` (`contenido`, `pagina`, `tamanio`, `total`, `totalPaginas`), our own record in `shared/persistence`; Spring's `Page` is not exposed.
- **Limits in the service:** page size 20 by default and 100 at most, page ≥ 0, `desde` ≤ `hasta`. Out of range is 400.
- **Fail fast:** an invalid parameter (unknown status, malformed date) is 400, never silently ignored.
- **Text search:** `PatronBusqueda.contiene` builds the `LIKE` (`%texto%`, lowercase) and escapes `%` and `_` (`ESCAPE '\'`).
- **Code search:** if the whole text is a code (`CodigoCompra.parse`), the service sends `codigo` and not the pattern: `c.codigo = COALESCE(:codigo, c.codigo)`, with the other filters and without replaced versions.
- **Optional filters in JPQL:** `col = COALESCE(:param, col)`, not `(:param IS NULL OR ...)`, which Postgres rejects ("could not determine data type of parameter").
- **Sorting:** `orden=<field>,<asc|desc>`. Purchases: `fecha`, `codigo`, `proveedor`, `total`; products: only `nombre`. Without `orden`, the usual one (purchases: date descending; products: name A–Z). The parameter arrives as text and is parsed by a record in `application/query` (`OrdenCompra`, `OrdenProducto`) against an allowlist (an enum that maps to the entity path: `total` → `totalCentavos`); an unknown field or direction is 400 (`DatoInvalidoException`) and no client text reaches the query. The JPQL query has no `order by` of its own: the `Sort` goes in the `PageRequest` and Spring Data adds it. **Stable tie-break:** purchases by `codigo` and then `id`; products by `id`, in the same direction, so two pages never repeat or skip rows. Supplier and name sort case-insensitively (`lower(...)`), and purchases without a supplier go last in both directions (`nulls last`). A product's cost **does not sort**: it is computed when each page is read (§6.3.2), so the database cannot sort by it; nor by the number of ingredients.
- **Supplies sort in the browser**, on purpose: the list is not paginated (the set is bounded and the purchase form and the recipe editor need all of them), so it is already complete on the client. It sorts by name, current cost (the number the column shows, per kg/l/u) and last updated; those without a cost or purchases go last in both directions. The sort lives in the URL (`?orden=costo-desc`) just like in the paginated lists.
- **Strict contract:** read records carry `@NotNull` (on primitives too) so springdoc marks the fields as required and the generated TypeScript types are not optional.

### 6.3.2 Cross-module reads (productos → abastecimiento)

- **Public interface, internal implementation.** `abastecimiento` exposes `CostosInsumos` (contract) and `CostoInsumo` (its own record, never the entity) in its root package. The implementation, `ConsultaCostosInsumos`, is package-private inside `internal/application`, separate from `AbastecimientoService`: it serves other modules and changes for other reasons.
- **A public type cannot expose an internal one.** That is why `UnidadBase` moved to the `abastecimiento` root package. It does not go to `shared`: it is a supply concept; it moves to `shared` only when two otherwise unrelated modules need it.
- **No JOIN between modules.** The product list runs 3 fixed queries: the page, a lightweight projection of that page's ingredients and **one** batch call to `costosDe`. What is lost: cost cannot be sorted or filtered in the database.
- **No FK between modules:** `receta_ingrediente.insumo_id` has no foreign key; the service validates existence and status through the API.
- **Recipe concurrency:** changing only child rows does not bump the parent's `version`. `Producto.receta_actualizada_en` changes on every recipe edit, so the product row changes and `@Version` protects the whole recipe.

### 6.3.3 Stock (movement ledger)

- **A single module for supplies and empanadas.** `stock` keeps a generic ledger: each row has an item type (`INSUMO` / `PRODUCTO`) and the item's id in its own module, without a foreign key. It depends on `shared`, `usuarios`, `abastecimiento` and `productos` (`allowedDependencies`); `pedidos` depends on it through the `StockDePedidos` port. Names and units are requested in batch from the public APIs (`CostosInsumos.costosDe`, `RecetasProductos.nombresDe`, `NombresUsuarios.nombresDe`), as in §6.3.2.
- **Immutable movements, balance as a cache.** `movimiento_stock` is never updated or deleted (ledger order = `id`); `saldo_stock` stores the sum of each item's movements (no row = 0) and can be rebuilt. Each movement stores the balance after it was applied.
- **The aggregate is one item's stock (`Stock`, table `saldo_stock`).** `ingresar`, `egresar`, `egresarHastaCero` and `ajustar` decide, apply and **return** the `Movimiento` that records it (the type comes from the sign; `ajustar` without a change returns nothing); the use case just adds it with `MovimientoRepository.save`. Deliberate shortcut: the history is never loaded as a collection, because it only grows. Each movement receives a `ContextoMovimiento` (origin, sealed reference `DeCompra` / `DeLote` / `Ninguna`, reason, user, instant). `egresar` throws `StockInsuficiente` with the data (item, available, requested) and the text is built in a single place (`MensajesStock`). A quantity with more than 4 decimals is rejected. `@Version` on the row is the second safety net behind the lock.
- **Separate use cases:** `ComandosStock` (manual commands, single or as a list), `Produccion` (empanada inflow with the checkbox: coordinates the product's stock and its supplies' stock, already locked), `ComprasEnStock` (reactions to purchases), `ConsultasStock` (balances and movements) and `BloqueoDeStock`, owner of the lock order. Each command is a list of lines; if one fails it travels in `ErrorEnLinea` and the web layer decides: list endpoints prefix "Línea N:" (Line N:), single-item ones show the error as is.
- **Database constraints (V12)**, in addition to the code ones: composite foreign key `movimiento_stock (tipo_item, item_id)` → `saldo_stock` (no movement without its stock); sign `CHECK` (`INGRESO` ⇒ `cantidad > 0`, `EGRESO` ⇒ `cantidad <= 0`; 0 only when the floor cut it); `CHECK` of valid origins; partial unique index `(compra_id, item_id, origen) WHERE compra_id IS NOT NULL` (a purchase moves each supply once per origin).
- **Purchases move stock with synchronous events, on purpose.** `AbastecimientoService` publishes `CompraRegistrada`, `CompraAnulada` and `CompraCorregida` (root-package records with `CantidadInsumo` in base unit) after `saveAndFlush`, inside its transaction; `ComprasEnStock` listens with a plain `@EventListener`, **not** `@ApplicationModuleListener` (§6.4): if stock fails, the purchase is rolled back. An edit without changes publishes nothing. Today stock is the only consumer and a purchase without its movement would be a ledger that lies, so atomicity is worth more than decoupling. **Trigger to move to `@ApplicationModuleListener`** (asynchronous, with publication registry): a **second consumer** of the purchase events appears (for example `finanzas`) or the **owner bot**, because then a slow or failed consumer must not block or roll back the purchase. That change requires stock to be idempotent per event (the V12 unique index already prevents counting a purchase twice) and accepting eventual consistency in the balance.
- **Rules:** register = one `INGRESO` per line; void = inverse outflows; correct = **one net movement per supply** (new − previous; 0 creates no movement). Void and correct are the only operations that stop at zero (`egresarHastaCero`): the movement stores what was applied in `cantidad` and what was requested in `solicitada`. A manual outflow and an empanada inflow with "Usar insumos actuales" (use current supplies) do not stop at zero: if there is not enough, 409 and nothing is saved. An adjustment receives the counted number and the balance the user saw; if the balance changed, 409. Adding stock to a product without a recipe is 409; empanada quantities are integers (400 otherwise).
- **Lock order:** before modifying, missing balance rows are created (`INSERT … ON CONFLICT DO NOTHING`) and locked with `PESSIMISTIC_WRITE`, **always products before supplies and by ascending id**, so two simultaneous operations never wait on each other crosswise.
- **Orders (V17, port `StockDePedidos`):** `descontarPedido` takes the empanadas out when the order ticket is printed (origin `PEDIDO`, reason "Pedido N° 37" (Order No. 37)). If a flavor falls short, it first records production of the shortfall (`PRODUCCION_PEDIDO`), which consumes the recipe's supplies like "Usar insumos actuales", but **without blocking**: the supply goes down to 0 (`egresarHastaCero`, with the requested amount in `solicitada`) and a warning is returned; without a recipe, the shortfall comes in without supplies, also with a warning. Only manual order taking may overshoot; a future channel (the bot) has to ask first. `devolverPedido` (cancellation) brings back in what the order took (`CANCELACION_PEDIDO`); automatic production is not undone. Both operations lock in the global order and are **idempotent per order**: `movimiento_stock.pedido_id` and the partial unique index `(pedido_id, tipo_item, item_id, origen)`. `saldosDeProductos` is a non-locking read for the order-taking screen (employees do not have `/api/stock`).
- **API (`/api/stock`, `DUENIO` only):** `GET /saldos?tipo=&ids=` (with `ids`, exactly one element per requested id, 0 if it never moved; without `ids`, the items that have a row), `GET /movimientos?tipo=&itemId=&movimiento=&pagina=&tamanio=` (paginated, newest first), `POST /insumos/{id}/egresos`, `PUT /insumos/{id}` (adjustment), `POST /productos/{id}/ingresos`, `POST /productos/{id}/egresos`, `PUT /productos/{id}` (adjustment). Commands return the resulting balance.

### 6.3.4 Command idempotency (`Idempotency-Key`)

- **Why.** "Si una persona aprieta 15 veces el botón de guardar compra igualmente se debería mandar una única compra" (owner; "if someone presses the save-purchase button 15 times, a single purchase should still be sent"). A double click, a retry after a network drop or a response that never arrived must not record two purchases or move stock twice. Disabling the button is not enough: the request may have arrived even if the response did not.
- **How.** A cross-cutting mechanism in `shared/idempotencia`, not repeated per service: the `@Idempotente` annotation on the controller method and a Spring AOP `MethodInterceptor` (infrastructure advisor; AspectJ is not on the classpath). The `Idempotency-Key` header (UUID) is **mandatory**: without it or with something that is not a UUID, 400. The interceptor opens the transaction around the controller (the services' `@Transactional` join it) and **first** inserts the key into `idempotencia` (V13: `clave`, `usuario_id`, `operacion` = method + path template, `hash_cuerpo` = SHA-256 of the concrete path and the canonical JSON of the body, `estado_http`, `respuesta jsonb`, `creada_en`; primary key `(usuario_id, clave)`), with `ON CONFLICT DO NOTHING`. Then it runs the command and stores the response in the same transaction.
- **What happens with a repeated key.** If it already exists, nothing runs and the stored response is returned (the same 201 with the same JSON, or the same 204). If the first one is still running, the second waits on the unique index until it finishes and returns the same. **Errors are not stored:** if the command fails, the transaction rolls back along with the key and the retry runs normally (for example, a 409 for missing stock that is retried after loading it). The same key with another body, another purchase or another endpoint is **422** "La clave de idempotencia ya se usó para otro pedido" (the idempotency key was already used for another request). For the hash, decimals are normalized without trailing zeros or exponent (`5`, `5.0`, `5.00` and `5E+0` are the same submission; `6` and `6.3` are not, because nothing is rounded); the body the command receives and the stored response do not change. The key belongs to each user: it is the identity of the submission, not the body (two identical purchases with different keys are two purchases).
- **Endpoints.** `POST /api/compras`, `POST /api/compras/{id}/corregir`, `POST /api/compras/{id}/anular`, `POST /api/insumos`, `POST /api/insumos/{id}/desactivar` and `/reactivar`, `POST /api/productos`, `POST /api/productos/{id}/desactivar` and `/reactivar`, every `POST` under `/api/stock` (single item and list) and the adjustments `PUT /api/stock/insumos/{id}` and `PUT /api/stock/productos/{id}`: repeating an adjustment would return a false 409 ("el stock cambió mientras editabas", the stock changed while you were editing); in `pedidos`, `POST /api/pedidos`, the transitions (`/impreso`, `/listo`, `/retirado`, `/cobrar`, `/anular-cobro`, `/cancelar`) and `POST /api/pedidos/cierre`. The name and recipe `PUT`s and the recipe `DELETE` do not carry it: the record's `version` already protects them. The OpenAPI contract declares the header as required on every annotated operation.
- **24 hours.** A key is valid for 24 h; once expired, it counts as new (it is deleted when reused) and a daily `@Scheduled` job (04:00, shop local time) deletes expired keys.
- **Frontend.** `src/api/idempotencia.ts`, used by `apiFetch({ idempotente: true })` on every mutation of those endpoints: the key belongs to a submission (method, path and body), is created when Guardar (Save) is pressed, is reused while that same submission is repeated unchanged and unsuccessfully (double click, network error, no response) and is forgotten after a success; changing the form changes the body and yields another key.

### 6.3.5 Counter orders (order ticket, print queue and cash register)

- **Flow.** Take (`POST /api/pedidos`: Horno and Frita per flavor, pickup at a time or Mostrador, optional name and phone) → the order is born `TOMADO`, which **is the print queue** (`GET /cola-impresion`: today's `TOMADO` orders, oldest first, each with the full order-ticket grid) → the counter PC prints and marks it (`POST /{id}/impreso`) → `EN_PREPARACION`, and in the same transaction `StockDePedidos.descontarPedido` takes out the empanadas (stock warnings stay on the order) → `PARA_RETIRAR` (button "Para retirar" (ready for pickup), transition `/listo`) → `RETIRADO` (only from `PARA_RETIRAR`). Payment is separate (`SIN_PAGAR` / `PAGADO` with method `MERCADO_PAGO` or `EFECTIVO`, and void payment). Cancelling returns the stock if it had already gone out (`devolverPedido`); a paid order cannot be cancelled. Today only the manual screen creates orders (`canal = MANUAL`); other channels enter the same queue.
- **Price** with `PreciosPedidos` (the cheapest combo, or per unit with "Quitar combo" (remove combo)); names, unit prices, combos and totals are **frozen** on creation. `POST /cotizacion` gives the live price without saving.
- **Number of the day** (business day in `America/Argentina/Buenos_Aires`): `pedido_numero_dia` with `INSERT … ON CONFLICT DO UPDATE … RETURNING`, which locks the row until commit; `UNIQUE (fecha, numero_del_dia)` is the safety net. A night that crosses midnight is not handled yet.
- **Weekly schedule** (`JornadaSemanal`, S15; replaces the single opening/closing time from P1): table `jornada_intervalo (dia 1–7, desde, hasta)` (V20), zero or more intervals per day on 5-minute marks (V23; previously 15), `desde < hasta`, non-overlapping (they may touch), within the same day (D1). A day without rows is closed. `GET/PUT /api/pedidos/configuracion` (`DUENIO` only) reads and replaces the whole week: `{dias:[{dia:"MARTES", intervalos:[{desde:"12:00",hasta:"14:00"}, …]}, …], diasQueAbre}`; the `PUT` requires all 7 days once each and answers 400 in Spanish ("Martes: los horarios de 12:00 a 14:00 y de 13:00 a 15:00 se superponen", "… tienen que ser cada 5 minutos (12:07 no lo es)", "… tiene que empezar antes de terminar", "Falta el jueves: mandá los 7 días de la semana", "El lunes está repetido" — overlap, not on a 5-minute mark, start not before end, missing day, repeated day). The replacement takes a `LOCK TABLE` so two simultaneous saves do not mix. Pickup times (`GET /api/pedidos/toma`, which also returns `jornada`, today's intervals) are the 5-minute marks inside today's intervals, **both ends included** (like the previous "≤ closing"), strictly after now. A pickup outside them gives 400 ("A esa hora no se toman pedidos: hoy se atiende de 12:00 a 14:00 y de 19:00 a 22:00" (no orders are taken at that time: today's hours are …); closed day: "… hoy no se atiende (solo Mostrador)" (closed today, counter only)). Mostrador is always valid. **Open days** = days with at least one interval (0–7), exposed through the `DiasDeAtencion` port; `finanzas` uses it for break-even (with 0 days there is no per-day figure: `docenasDia` is `null`). `GET/PUT /api/finanzas/configuracion` no longer exist.
- **Concurrency:** no `version` in requests; each transition locks the order row. A disallowed transition is 409, except repeating "impreso" (printed), which does nothing and returns the stored warnings. Every `POST` that changes something is `@Idempotente` (§6.3.4).
- **Cash closing** (`CierreCajaService`, `DUENIO` only): the expected amount is the sum of the day's paid orders per payment method; the owner enters the counted amount and the difference is stored (`cierre_caja`, one per day). Once a day is closed, its payments cannot change (409); earlier days can be closed, a future one is 400.
- **Permissions:** `/api/pedidos/**` for employees and owner, except `/configuracion` and `/cierre` (`DUENIO` only, in `SecurityConfig`). `GET /toma` gives employees the order-ticket products, server time, the schedule and each flavor's stock, because `/api/productos` and `/api/stock` belong to the owner.
- **Printing (frontend):** `window.print()` over an area that only exists while printing (`@page` of 80 mm, one page per copy). The queue runs on Tomar pedido (take order) and on Comandas (order tickets) (every ~5 s); an order is not printed twice in the session. **No claiming in the backend:** two PCs with the queue open would print the same thing, so there is only one. With `--kiosk-printing` Chrome prints without a dialog; without it, `window.print()` cannot tell whether it was cancelled and the order is marked anyway.

### 6.3.6 Live board (SSE)

- **Endpoint.** `GET /api/pedidos/eventos` (`text/event-stream`), module `tablero`. For owner and employees (falls under `/api/pedidos/**`); without a session, 401 with `ProblemDetail`. It is a `GET`, so no CSRF. Headers: `Cache-Control: no-store` (from `SecurityConfig`) and `X-Accel-Buffering: no`, so a proxy does not buffer it.
- **What it sends.** First `:conectado` and `retry:3000` (how long `EventSource` waits to reconnect); a `:latido` (heartbeat) comment every 20 s (`app.tablero.latido`), because Vercel and Render cut silent connections, and this also reveals a client that went away; and for each saved change to an order a `pedido` event:
  ```
  event:pedido
  data:{"tipo":"TOMADO","pedidoId":12,"numeroDelDia":41,"estado":"TOMADO","origen":"pestania-1"}
  ```
  `tipo`: `TOMADO`, `ESTADO_CAMBIADO` (Para retirar, Retirado, Volver or Preparar — ready for pickup, picked up, back, prepare), `IMPRESO` (first print only; reprinting changes nothing), `COBRADO`, `COBRO_ANULADO`, `CANCELADO`. `estado` is the order's status after the change. It does not carry the order data: **SSE is not the source of truth**, the screen refetches the orders on every event and on reconnect.
- **`origen`.** Every change to `/api/pedidos` accepts the optional `X-Origen` header (the id of the tab that made it: letters, digits, `-` and `_`, up to 64); the event echoes it so that tab does not chime for its own order. Without the header, or with anything else, `null`. Repeating a submission with the same `Idempotency-Key` runs nothing and emits nothing.
- **After commit.** `pedidos` publishes `PedidoCambiado` inside its transaction and `tablero` listens with `@TransactionalEventListener` (after commit): a 409 rolls back and nothing is sent. It does not go through the Modulith publication registry (`spring.modulith.events.registry-trigger-annotation` = `ApplicationModuleListener`): losing a notice breaks nothing and a row per event is not needed.
- **Threads and memory.** An open stream does not hold a Tomcat thread (Servlet async): only its socket, a small queue and a virtual thread that writes it, in order, to that client. Publishing an event or a heartbeat only drops it into each queue (in a single order for all of them), so neither the order that made the change nor the other screens wait for a slow client; a client that stopped reading fills its queue and with more than 50 pending only that stream is closed (the browser reconnects and refetches). A stream lasts at most 30 min (`app.tablero.duracion`; the browser reconnects on its own) and leaves the registry when it completes, times out, errors, a write fails, its queue fills up, or **that user logs out** (`POST /api/auth/logout` closes all their streams, on any device) or **loses access** (`SesionesRevocadas` from `usuarios`, after commit: deactivating them, changing their role or password, §6.3.7; it also closes the stream of the device that changed its own password, which reconnects on its own). At most 10 per user (`app.tablero.maximo-por-usuario`; one more closes the oldest, and this is checked before the total) and 100 in total (`app.tablero.maximo-total`; one more is 503 with `ProblemDetail` and the screen keeps polling). On shutdown all are closed before the server stops. In memory: a single instance.

### 6.3.7 Users: own account and owner management

- **Alias (S1).** `usuario.nombre` is the alias the shell shows (not unique; the email is the unique login). It is stored trimmed, 1 to 60 characters; otherwise 400 "El alias necesita entre 1 y 60 caracteres." (the alias needs between 1 and 60 characters).
- **Password rule (S3), in a single place** (`Contrasenia`, domain): at least 10 characters, at least 3 digits (`0`–`9`) and no whitespace (every Unicode space counts, such as the non-breaking space, U+2003 or U+3000, and the invisible U+200B, U+200C, U+200D, U+2060 and U+FEFF); also, at most 72 UTF-8 bytes (BCrypt ignores anything beyond; 72 ASCII characters fit exactly). It applies to changing one's own password, the owner's reset and user creation; the initial owner's (bootstrap) password is not validated. The 400 names everything missing at once: "La contraseña necesita al menos 10 caracteres." / "… al menos 3 números." / "… al menos 10 caracteres y 3 números." / "… al menos 10 caracteres, 3 números y ningún espacio." (needs at least 10 characters / 3 digits / no spaces); if only the spaces are wrong: "La contraseña no puede tener espacios."; more than 72 bytes: "La contraseña es demasiado larga." (too long). BCrypt 12 hash.
- **Sessions.** Deactivating someone, changing their role (their session stores the old role) or setting a new password for them publishes `SesionesRevocadas(email, salvoSesion)` (public API of `usuarios`) inside the transaction; after commit `CierreSesiones` deletes their Spring Session JDBC sessions (`FindByIndexNameSessionRepository.findByPrincipalName`) and `tablero` closes their streams. Changing one's own password (or one's own via `/api/usuarios`) keeps the session that made the change and closes the others; on `PUT /api/me/password` that session also changes id (`changeSessionId`, against session fixation: a new `SESSION` cookie arrives and the old one no longer works). The next request with a closed session is 401. An inactive user cannot log in (`UserDetails.disabled`, 401 "Credenciales inválidas" (invalid credentials)).
- **Revocation without relying on the hook.** Each `SesionesRevocadas` listener (`CierreSesiones` and `RegistroEmisores.alRevocarSesiones`) catches and logs its own failure: the change is already committed, so the response does not turn into 500 and the other listener still runs. In addition, every `/api/**` request authenticated by a session re-reads its user (`FiltroSesionVigente`, one query by email, before authorization): if the user no longer exists, is inactive or their role is not the one stored in the session, the session is invalidated and the response is 401 `ProblemDetail` "Necesitás iniciar sesión" (you need to log in). This way a deactivated user or a demoted owner is locked out even if their sessions could not be deleted.
- **Attempt limit for the current password.** `PUT /api/me/password` uses the same counter as login (`LimiteIntentosLogin`, in memory) but per account (key `u:<id>`, not per IP): 5 wrong current passwords in 15 minutes lock that account until the window ends, with 429 `ProblemDetail` "Demasiados intentos con la contraseña actual. Esperá unos minutos y volvé a intentar." (too many attempts, wait a few minutes) and `Retry-After` (seconds). It is checked before BCrypt, so while it lasts not even the correct one passes; a success does not clear the failures (as with login). A wrong attempt does not change the hash or close sessions.
- **Guards (S4).** Nobody can deactivate themselves (409 "No podés desactivarte a vos mismo."); deactivating or demoting the last active owner is 409 "Tiene que quedar al menos un dueño activo." (at least one active owner must remain). So that two owners are not demoted at the same time, the use case locks the active owners (`SELECT … FOR UPDATE`, in `id` order so two never wait on each other crosswise) before counting them: of two owners demoted at the same time, one gets 200 and the other 409. A repeated email (after normalizing) is 409 "Ya existe un usuario con ese email."; an email without email shape, 400 "El email no es válido.". Nonexistent id, 404 "No existe el usuario.".
- **Version.** `usuario.version` (V24, `@Version`). The `PUT`s under `/api/usuarios/{id}/…` send the version they saw; if it changed, 409 "Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar." (someone else changed it while you were editing) and nothing is saved. Every modification (including deactivation and password) bumps the version. Deactivate and reactivate carry no version: they are idempotent (repeating them returns the same) and carry `Idempotency-Key`, like creation.

**Own account** (any user with a session; `ProblemDetail` on errors; CSRF as always):

| Method and path | Body | Response |
|---|---|---|
| `GET /api/me` | — | `200 MeResponse` |
| `PUT /api/me/nombre` | `{ nombre: string }` | `200 MeResponse` with the new alias (other body fields, such as `rol`, `activo` or `id`, are ignored); 400 alias |
| `PUT /api/me/password` | `{ actual: string, nueva: string }` | `204` with a new `SESSION` cookie (same login, rotated id); 400 rule S3 or "La contraseña actual no es correcta." (current password is wrong; changes nothing and closes no sessions); 429 with `Retry-After` after 5 wrong current passwords in 15 min |

`MeResponse = { id: number, nombre: string, email: string, rol: "DUENIO" \| "EMPLEADO" }` (`id` is new, additive).

**Owner management** (`/api/usuarios/**`, `DUENIO` only; an employee gets 403):

| Method and path | Body | Response |
|---|---|---|
| `GET /api/usuarios` | — | `200 UsuarioResponse[]`, active first and by alias |
| `POST /api/usuarios` (`Idempotency-Key`) | `{ email: string, nombre: string, rol: Rol, password: string }` | `201 UsuarioResponse`; 400 email, alias or rule S3; 409 repeated email |
| `PUT /api/usuarios/{id}/nombre` | `{ nombre: string, version: number }` | `200 UsuarioResponse`; 400 alias; 409 version |
| `PUT /api/usuarios/{id}/rol` | `{ rol: Rol, version: number }` | `200 UsuarioResponse`; closes their sessions if it changed; 409 version or last owner |
| `POST /api/usuarios/{id}/desactivar` (`Idempotency-Key`) | — | `200 UsuarioResponse`; closes their sessions and streams; 409 on oneself or last owner |
| `POST /api/usuarios/{id}/reactivar` (`Idempotency-Key`) | — | `200 UsuarioResponse` |
| `PUT /api/usuarios/{id}/password` | `{ password: string, version: number }` | `200 UsuarioResponse`; closes their sessions (except the one of whoever changes it); 400 rule S3; 409 version |

`UsuarioResponse = { id: number, email: string, nombre: string, rol: "DUENIO" \| "EMPLEADO", activo: boolean, version: number }`. It never includes the hash.

### 6.4 Events

- **Live notices, without the registry:** `PedidoCambiado` and `SesionesRevocadas` are listened to with a plain `@TransactionalEventListener` (§6.3.6, §6.3.7). Only `@ApplicationModuleListener` creates rows in the publication registry (`spring.modulith.events.registry-trigger-annotation`).
- **Deliberate exception, stock:** purchase events are listened to with a synchronous `@EventListener` inside the purchase's transaction (§6.3.3), because the purchase and its stock movement must be saved together or not at all.
- **In process** with `@ApplicationModuleListener`: it is transactional and asynchronous, and the **event publication registry** keeps the event until the listener finishes successfully, following the *transactional outbox* pattern, so it is not lost even if a listener fails. It requires Modulith's JPA or JDBC starter.
- **Everything that cannot be lost** (incoming WhatsApp messages, payment webhooks) **also** goes through the **inbox in Postgres**: it is stored raw, marked `PENDIENTE` (pending) and a worker processes it with `SELECT … FOR UPDATE SKIP LOCKED`, with retries.
- **Deferred tasks** (closing inactive conversations, reminders): an `ejecutar_en` column and a `@Scheduled` that picks up pending ones. A single instance, nothing else is needed.

## 7. Ports and adapters

| Port | Initial adapter | Possible replacement |
|---|---|---|
| `MensajeriaPort` (text, buttons, lists, templates) | WhatsApp Cloud API | Another provider or a fake in tests |
| `InterpretePedidoPort` (text + menu → proposed order) | LLM | Another model, rules, or a fake in tests |
| `InterpreteComandoDuenoPort` (text → proposed action) | LLM | Same |
| `PagosPort` (create link, check payment) | Mercado Pago | Another payment method |
| `ImportadorVentasCanalPort` (file → daily summary) | PedidosYa CSV, if the portal exports it | API integration (backlog) |
| `Clock` (JDK) | System clock | Fixed clock in tests |
| `BackupStoragePort` | External storage | Another provider |

## 8. Data model

Implemented today (V1–V24): `event_publication`, `spring_session*`, `usuario`, `canal`, `configuracion`, `insumo`, `compra` and `compra_item` (V5–V8), `producto`, `receta` and `receta_ingrediente` (V9), `saldo_stock` and `movimiento_stock` (V10–V12), command idempotency (V13), `tarifa`, `producto_tarifa`, `combo` and `combo_tarifa` (V14), `costo_fijo` and `costo_fijo_monto` (V15), `producto.nombre_corto` and `orden_comanda` (V16), orders in `movimiento_stock` (V17), `pedido_numero_dia`, `pedido`, `pedido_linea` and `pedido_combo` (V18), `cierre_caja` (V19), `jornada_intervalo` (V20; 5-minute marks since V23), `movimiento_stock.costo_unitario` and the `AGREGADO_PEDIDO` origin (V21) `combo_dia` (V22) and `usuario.version` (V24); the rest of the tables are the planned design. Primary keys are `bigint GENERATED BY DEFAULT AS IDENTITY`.

Conventions: **money in cents (`bigint` / `long`)**, **ingredient unit costs in `numeric(18,6)`** (a gram of salt does not fit in whole cents) computed with `BigDecimal` and rounded at the end, dates in UTC (`timestamptz`), **append-only** history, soft delete with `activo` or `anulado`.

```dbml
Enum rol_usuario { DUENIO EMPLEADO }
Enum tipo_entrega { RETIRO DELIVERY }
// estado_pedido, estado_pago_pedido and medio_pago are text + CHECK in V18 (implemented)
Enum estado_pedido { TOMADO EN_PREPARACION EN_CAMINO PARA_RETIRAR RETIRADO CANCELADO }
Enum estado_pago_pedido { SIN_PAGAR PAGADO }
Enum medio_pago { MERCADO_PAGO EFECTIVO }
// planned, NOT implemented
Enum tipo_evento_pedido { CREADO CAMBIO_ESTADO EDITADO PAGO_REGISTRADO PAGO_ANULADO NOTA }
Enum estado_pago { PENDIENTE CONFIRMADO ANULADO }
Enum estado_conversacion { ARMANDO_PEDIDO CONFIRMANDO ESPERANDO_PAGO DERIVADA_A_HUMANO CERRADA }
Enum direccion_mensaje { ENTRANTE SALIENTE }
Enum estado_proceso { PENDIENTE PROCESANDO PROCESADO ERROR }
Enum unidad_base { GRAMO MILILITRO UNIDAD }
Enum origen_compra { MANUAL ASISTENTE }
Enum categoria_gasto { SERVICIOS ALQUILER SUELDOS MANTENIMIENTO PUBLICIDAD IMPUESTOS OTROS }
Enum origen_registro { MANUAL ASISTENTE IMPORTACION }
Enum estado_accion { PROPUESTA CONFIRMADA RECHAZADA DESHECHA EXPIRADA }

// ---------- Access and configuration ----------
Table usuario {
  id bigint [pk, increment]
  nombre text [not null]
  email text [not null, unique]
  password_hash text [not null, note: 'BCrypt cost 12; never exposed through the API']
  rol rol_usuario [not null, note: 'varchar + CHECK in migration V3']
  activo boolean [not null, default: true]
  version bigint [not null, default: 0, note: 'V24, @Version']
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table numero_autorizado {
  id bigint [pk, increment]
  telefono text [not null, unique, note: 'allowlist for the owner assistant']
  usuario_id bigint [not null]
  activo boolean [not null, default: true]
}

Table canal {
  id bigint [pk, increment]
  codigo text [not null, unique, note: 'WHATSAPP, TELEFONO, MOSTRADOR, PEDIDOSYA']
  nombre text [not null]
  comision_bps integer [not null, default: 0, note: 'basis points: 2500 = 25%']
  activo boolean [not null, default: true]
}

Table configuracion {
  clave text [pk]
  valor jsonb [not null, note: 'opening hours, bot texts, acepta_delivery, etc.; none in use today: the weekly schedule lives in jornada_intervalo (V20)']
  actualizado_en timestamptz [not null]
}

// ---------- Catalog and costing ----------
// productos module (V9, implemented): the product is the empanada; what is sold is something else (catalog).
Table producto {
  id bigint [pk, increment]
  nombre text [not null, note: 'case-insensitive unique: index on lower(nombre)']
  activo boolean [not null, default: true]
  receta_actualizada_en timestamptz [note: 'also makes the row change, so version protects the recipe']
  nombre_corto text [note: 'V16: 1 to 12 characters, for the order-ticket grid; null = the name']
  orden_comanda integer [not null, note: 'V16: position on the order ticket, >= 1; new ones go last']
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table receta {
  producto_id bigint [pk, note: 'one-to-one with producto (@MapsId)']
  rinde integer [not null, note: 'empanadas per batch; 1 if entered per empanada']
}

Table receta_ingrediente {
  id bigint [pk, increment]
  producto_id bigint [not null]
  insumo_id bigint [not null, note: 'from abastecimiento, WITHOUT a foreign key: modules do not reach into the tables of other modules']
  cantidad numeric(18,4) [not null, note: 'GROSS (what comes out of the bag), in base unit: waste is already included']

  indexes { (producto_id, insumo_id) [unique] }
}

// catalogo module (V14, implemented): what the empanada sells for. There is only a unit price:
// the dozen is × 12 and the half dozen × 6; discounts exist only as combos.
Table tarifa {
  id bigint [pk, increment]
  nombre text [not null, note: 'case-insensitive unique: index on lower(nombre)']
  precio_unidad bigint [note: 'cents, > 0; null only on Común (the regular tariff) until the owner enters it']
  comun boolean [not null, default: false, note: 'at most one (partial unique index); Común is created in V14 and is always active']
  activo boolean [not null, default: true]
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table producto_tarifa {
  producto_id bigint [pk, note: 'from productos, WITHOUT a foreign key; no row = Común']
  tarifa_id bigint [not null]
}

Table combo {
  id bigint [pk, increment]
  nombre text [not null, note: 'case-insensitive unique']
  cantidad integer [not null, note: 'empanadas in the combo, > 0']
  precio bigint [not null, note: 'cents, > 0']
  activo boolean [not null, default: true]
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table combo_tarifa {
  combo_id bigint [not null]
  tarifa_id bigint [not null, note: 'tariffs it accepts ("con lomo" (with beef) = Común + Lomo)']

  indexes { (combo_id, tarifa_id) [pk] }
}

Table combo_dia {
  combo_id bigint [not null]
  dia smallint [not null, note: 'weekday on which automatic pricing may use it, 1 = Monday … 7 = Sunday; no rows = every day (V22)']

  indexes { (combo_id, dia) [pk] }
}

Table insumo {
  id bigint [pk, increment]
  nombre text [not null, note: 'case-insensitive unique: index on lower(nombre)']
  unidad_base unidad_base [not null]
  costo_unitario numeric(18,6) [note: 'derived cache: cents per base unit from the latest valid purchase (by date); null with no purchases']
  costo_actualizado_en timestamptz
  activo boolean [not null, default: true]
  version bigint [not null, default: 0, note: 'optimistic locking']
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
  // alias (R2) and stock_minimo (R4) are added when needed; stock lives in the stock module (saldo_stock)
}

// Planned, NOT implemented: today the cost is computed on read. Only needed if
// cost history or margin alerts are wanted (flow 9.3).
Table receta_costo_historial {
  id bigint [pk, increment]
  receta_id bigint [not null]
  costo_por_unidad numeric(18,6) [not null]
  compra_id bigint
  calculado_en timestamptz [not null]
}

// ---------- Purchasing and expenses ----------
Table compra {
  id bigint [pk, increment]
  fecha date [not null, note: 'when it was bought; different from creado_en (when it was entered)']
  proveedor text
  origen origen_compra [not null]
  anulada boolean [not null, default: false]
  registrada_por bigint [not null]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
  // the total is computed by adding up the items
}

Table compra_item {
  id bigint [pk, increment]
  compra_id bigint [not null]
  insumo_id bigint [not null]
  cantidad numeric(18,4) [not null, note: 'already converted to the base unit; > 0']
  costo_centavos bigint [not null, note: 'total cost of the line; > 0']

  indexes { (compra_id, insumo_id) [unique] }
}

Table gasto {
  id bigint [pk, increment]
  categoria categoria_gasto [not null]
  descripcion text
  monto_centavos bigint [not null]
  fecha date [not null]
  periodo_desde date
  periodo_hasta date
  origen origen_registro [not null]
  registrado_por bigint
  anulado boolean [not null, default: false]
}

// ---------- Stock (V10–V12, implemented): one ledger for ingredients and empanadas ----------
Table saldo_stock {
  tipo_item text [not null, note: 'INSUMO or PRODUCTO']
  item_id bigint [not null, note: 'ingredient or product, WITHOUT a foreign key (another module)']
  cantidad numeric(18,4) [not null, note: 'cache: sum of the movements; >= 0. No row = 0']
  version bigint [not null, default: 0, note: '@Version (V12), second safety net behind the lock']

  indexes { (tipo_item, item_id) [pk] }
}

Table movimiento_stock {
  id bigint [pk, increment, note: 'ledger order; rows are never updated or deleted']
  tipo_item text [not null, note: 'INSUMO or PRODUCTO']
  item_id bigint [not null]
  tipo text [not null, note: 'INGRESO (in, cantidad > 0) or EGRESO (out, cantidad <= 0), CHECK in V12; an adjustment is INGRESO or EGRESO with origin AJUSTE (V11)']
  origen text [not null, note: 'CHECK (V12, V17): COMPRA, ANULACION_COMPRA, CORRECCION_COMPRA, EGRESO_MANUAL, AJUSTE, PRODUCCION, INGRESO_MANUAL, CONSUMO_PRODUCCION, PEDIDO, PRODUCCION_PEDIDO, CANCELACION_PEDIDO']
  cantidad numeric(18,4) [not null, note: 'signed, what was actually applied']
  solicitada numeric(18,4) [note: 'signed, what was requested when the zero floor cut it (void/correct a purchase); otherwise null']
  saldo numeric(18,4) [not null, note: 'balance after the movement; >= 0']
  compra_id bigint [note: 'no foreign key']
  compra_codigo text [note: 'CO-12, copy of the code']
  lote_id bigint [note: 'ingredient outflow caused by an inflow of empanadas']
  pedido_id bigint [note: 'V17, no foreign key; non-null exactly on the order origins (CHECK)']
  motivo text
  registrado_por bigint [not null, note: 'user, no foreign key']
  registrado_en timestamptz [not null]

  indexes {
    (tipo_item, item_id, id) [note: 'id DESC']
    (tipo_item, id) [note: 'id DESC']
    (compra_id, item_id, origen) [unique, note: 'partial: WHERE compra_id IS NOT NULL (V12)']
    (pedido_id, tipo_item, item_id, origen) [unique, note: 'partial: WHERE pedido_id IS NOT NULL (V17); an order moves each item once per origin']
  }
}

// ---------- Finance (sensitive: DUENIO only) ----------
// finanzas module (V15, implemented): what the shop pays whether it sells or not. Wages are
// fixed costs in the SUELDOS category (one per person); the employee record is left for later.
Enum frecuencia_costo { SEMANAL QUINCENAL MENSUAL BIMESTRAL ANUAL }

Table costo_fijo {
  id bigint [pk, increment]
  concepto text [not null, note: 'case-insensitive unique: index on lower(concepto)']
  categoria categoria_gasto [not null]
  frecuencia frecuencia_costo [not null, note: 'the amount is entered as it is paid']
  activo boolean [not null, default: true, note: 'inactive ones do not count in the totals']
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

// Immutable rows: changing the amount adds one; the current one is the latest with vigente_desde <= today.
Table costo_fijo_monto {
  id bigint [pk, increment]
  costo_fijo_id bigint [not null, ref: > costo_fijo.id, note: 'ON DELETE CASCADE']
  monto_centavos bigint [not null, note: '> 0']
  vigente_desde date [not null, note: 'never in the future']
  creado_en timestamptz [not null]

  indexes { (costo_fijo_id, vigente_desde) [unique] }
}

// ---------- Operations ----------
// pedidos module (V18–V19, implemented). No foreign keys to other modules' tables (producto,
// combo, usuario), like V9/V10. Money in cents.
Table pedido_numero_dia {
  fecha date [pk, note: 'business day (America/Argentina/Buenos_Aires)']
  ultimo integer [not null, note: '> 0; taken with INSERT … ON CONFLICT DO UPDATE … RETURNING (locks the row until commit)']
}

Table pedido {
  id bigint [pk, increment]
  numero_del_dia integer [not null, note: '> 0; the number people see, back to 1 every day']
  fecha date [not null, note: 'business day on which it was taken']
  canal text [not null, note: 'CHECK: MANUAL (other channels, later)']
  retira_a time [note: 'pickup time, every 5 minutes; null = Mostrador (counter)']
  nombre text [note: 'optional, 1 to 60']
  telefono text [note: 'optional, 1 to 30']
  estado estado_pedido [not null, note: 'text + CHECK']
  pago estado_pago_pedido [not null, note: 'text + CHECK; separate from the status']
  medio_pago medio_pago [note: 'non-null exactly when PAGADO (CHECK, together with cobrado_en)']
  total_centavos bigint [not null, note: 'frozen, with combos applied']
  total_por_unidad_centavos bigint [not null, note: '>= total_centavos; the saving is the difference']
  usar_combos boolean [not null, note: 'false = "Quitar combo" (remove combo)']
  avisos_stock "text[]" [not null, default: '{}', note: 'stock warnings on printing; they never block']
  impreso_en timestamptz [note: 'non-null outside TOMADO and CANCELADO (CHECK)']
  cobrado_en timestamptz
  retirado_en timestamptz [note: 'non-null exactly in RETIRADO']
  cancelado_en timestamptz [note: 'non-null exactly in CANCELADO']
  creado_por bigint [not null, note: 'user, no foreign key']
  version bigint [not null, default: 0]
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]

  indexes {
    (fecha, numero_del_dia) [unique]
    (fecha, estado)
    id [note: 'partial: WHERE estado = TOMADO (the print queue)']
  }
}

// One row per flavor: how many baked and how many fried, with name and price frozen.
Table pedido_linea {
  id bigint [pk, increment]
  pedido_id bigint [not null, note: 'ON DELETE CASCADE']
  producto_id bigint [not null, note: 'no foreign key']
  nombre text [not null]
  nombre_corto text [not null]
  horno integer [not null, note: '>= 0']
  frita integer [not null, note: '>= 0; horno + frita > 0']
  precio_unidad_centavos bigint [not null]

  indexes { (pedido_id, producto_id) [unique] }
}

// The combos charged in the order, frozen.
Table pedido_combo {
  pedido_id bigint [not null, note: 'ON DELETE CASCADE']
  combo_id bigint [not null, note: 'no foreign key']
  nombre text [not null]
  cantidad integer [not null]
  precio_centavos bigint [not null]
  veces integer [not null, note: '> 0']

  indexes { (pedido_id, combo_id) [pk] }
}

// Cash-register close (V19): one per business day. diferencia = contado - esperado (CHECK).
Table cierre_caja {
  id bigint [pk, increment]
  fecha date [not null, unique]
  esperado_mp bigint [not null, note: 'sum of the orders paid with Mercado Pago']
  esperado_efectivo bigint [not null]
  contado_mp bigint [not null]
  contado_efectivo bigint [not null]
  diferencia_mp bigint [not null]
  diferencia_efectivo bigint [not null]
  nota text [note: '1 to 500']
  cerrado_por bigint [not null, note: 'user, no foreign key']
  creado_en timestamptz [not null]
}

// Weekly schedule (V20, S15): zero or more intervals per day; a day without rows is closed.
// No overlap (validated by JornadaSemanal); "days it opens" = days with at least one row.
Table jornada_intervalo {
  dia smallint [not null, note: '1 = Monday … 7 = Sunday']
  desde time [not null, note: '5-minute mark; desde < hasta (CHECK)']
  hasta time [not null]
  indexes { (dia, desde) [pk] }
}

// Planned, NOT implemented: customers by phone number (R3).
Table cliente {
  id bigint [pk, increment]
  telefono text [not null, unique]
  nombre text
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

// Planned, NOT implemented: the full working day (P1). Today the business day is the calendar
// date in Argentina and the opening hours are two configuracion keys.
Table jornada {
  id bigint [pk, increment]
  abierta_en timestamptz [not null]
  cerrada_en timestamptz
  abierta_por bigint [not null]
  cerrada_por bigint
}

// Planned, NOT implemented: append-only history of the order's statuses and payments.
Table pedido_evento {
  id bigint [pk, increment]
  pedido_id bigint [not null]
  tipo tipo_evento_pedido [not null]
  estado_anterior estado_pedido
  estado_nuevo estado_pedido
  usuario_id bigint [note: 'null = system or bot']
  detalle jsonb
  creado_en timestamptz [not null]
}

// Planned, NOT implemented: Mercado Pago payments (prepayment, R3). Today manual payment
// is the pago / medio_pago / cobrado_en columns of the order.
Table pago {
  id bigint [pk, increment]
  pedido_id bigint [not null]
  metodo medio_pago [not null]
  monto_centavos bigint [not null]
  estado estado_pago [not null]
  referencia_externa text [unique]
  registrado_por bigint
  creado_en timestamptz [not null]
  actualizado_en timestamptz [not null]
}

Table resumen_canal_externo {
  id bigint [pk, increment]
  canal_id bigint [not null]
  fecha date [not null]
  cantidad_pedidos integer [not null]
  ventas_brutas_centavos bigint [not null]
  comision_centavos bigint [not null]
  neto_centavos bigint [not null]
  origen origen_registro [not null]
  cargado_por bigint

  indexes { (canal_id, fecha) [unique] }
}

// ---------- Messaging, bots and audit ----------
Table conversacion {
  id bigint [pk, increment]
  cliente_id bigint [not null]
  estado estado_conversacion [not null]
  contexto jsonb [not null, note: 'order draft and flow data']
  intentos_fallidos integer [not null, default: 0]
  ultima_actividad_en timestamptz [not null]
  creado_en timestamptz [not null]
}

Table mensaje {
  id bigint [pk, increment]
  conversacion_id bigint
  numero_origen text [not null]
  direccion direccion_mensaje [not null]
  wa_message_id text [unique, note: 'idempotency key']
  tipo text [not null]
  contenido text
  payload jsonb
  estado estado_proceso [not null, default: 'PENDIENTE']
  intentos integer [not null, default: 0]
  ejecutar_en timestamptz [not null]
  creado_en timestamptz [not null]

  indexes { (estado, ejecutar_en) }
}

Table asistente_accion {
  id bigint [pk, increment]
  usuario_id bigint [not null]
  mensaje_id bigint
  accion jsonb [not null, note: 'proposed action, validated']
  estado estado_accion [not null]
  resultado_ref text [note: 'e.g. compra:123']
  creado_en timestamptz [not null]
  resuelta_en timestamptz
}

Ref: numero_autorizado.usuario_id > usuario.id
Ref: producto_tarifa.tarifa_id > tarifa.id
// producto_tarifa.producto_id -> producto.id: logical cross-module reference, no FK (validated with RecetasProductos)
Ref: combo_tarifa.combo_id > combo.id [delete: cascade]
Ref: combo_tarifa.tarifa_id > tarifa.id
Ref: combo_dia.combo_id > combo.id [delete: cascade]
Ref: receta.producto_id - producto.id
Ref: receta_ingrediente.producto_id > receta.producto_id
// receta_ingrediente.insumo_id -> insumo.id: logical cross-module reference, no FK (validated with CostosInsumos)
Ref: receta_costo_historial.receta_id > receta.producto_id
Ref: receta_costo_historial.compra_id > compra.id
Ref: compra_item.compra_id > compra.id
Ref: compra_item.insumo_id > insumo.id
Ref: compra.registrada_por > usuario.id
Ref: gasto.registrado_por > usuario.id
Ref: movimiento_stock.lote_id > movimiento_stock.id
Ref: movimiento_stock.(tipo_item, item_id) > saldo_stock.(tipo_item, item_id) // V12: no movement without its stock row
Ref: jornada.abierta_por > usuario.id
Ref: jornada.cerrada_por > usuario.id
Ref: pedido_linea.pedido_id > pedido.id [delete: cascade]
Ref: pedido_combo.pedido_id > pedido.id [delete: cascade]
// pedido.creado_por, pedido_linea.producto_id, pedido_combo.combo_id, cierre_caja.cerrado_por: logical cross-module references, no FK
// movimiento_stock.pedido_id -> pedido.id: logical cross-module reference, no FK (V17)
Ref: pedido_evento.pedido_id > pedido.id
Ref: pedido_evento.usuario_id > usuario.id
Ref: pago.pedido_id > pedido.id
Ref: pago.registrado_por > usuario.id
Ref: resumen_canal_externo.canal_id > canal.id
Ref: conversacion.cliente_id > cliente.id
Ref: mensaje.conversacion_id > conversacion.id
Ref: asistente_accion.usuario_id > usuario.id
Ref: asistente_accion.mensaje_id > mensaje.id
```

You can paste the block into dbdiagram.io to see the diagram.

### 8.1 Data decisions
- **Two money scales:** totals and prices in cents (`long`); ingredient unit costs in `numeric(18,6)` and `BigDecimal`. Rounding happens only once, at the end of the calculation.
- **Base unit:** every ingredient is stored in grams, milliliters or units. It is converted on purchase (1 kg = 1,000 g; a pack of 25 pastry discs = 25 units).
- **Last purchase cost** (replacement cost) as the ingredient's current cost, with **history** for averages. With inflation, the current cost is what matters for setting prices. "The latest" is decided by `compra.fecha` (and by `id` on a tie), so an old receipt entered late does not overwrite the cost of a newer purchase; voiding a purchase recalculates the cost from the history. FIFO and weighted average were discarded because they need exact stock; the stock ledger (§6.3.3) depends on what gets entered and counted, so it is not enough for costing.
- **The ingredient cost is a cache:** only `abastecimiento` use cases write it, in the same transaction as the purchase, with `SELECT … FOR UPDATE` on the affected ingredients; `CostoVigente` (a pure function) can always rebuild it from the purchases.
- **Snapshots on the order:** today (V18) the name, the short name and the unit price of each flavor, the combos charged and the totals are frozen. Planned: the channel commission and the product **cost**, so the historical margin does not change if prices or costs change later.
- **Append-only status history** (`pedido_evento`, planned: today the order stores when it was printed, paid, picked up or cancelled) and **assistant action log** (`asistente_accion`). Undo does not delete: it creates a reverse movement.
- **Working day:** a night that crosses midnight should be a single one; "today's sales" is not `fecha = today`. **Not yet:** today the business day is the calendar date in Argentina (the default close is 23:00).
- **Visible number per business day** (implemented): assigned inside the transaction with `pedido_numero_dia`; the unique index `(fecha, numero_del_dia)` is the safety net.
- **Time zone:** store UTC and compute working days and schedules with the `America/Argentina/Buenos_Aires` `ZoneId`.
- **Argentine phone numbers:** the mobile "9" (`549…` vs `54…`) has caused mismatches between the webhook and sending; normalize the phone number in **a single place** and test it early.
- **Sensitive data:** `costo_fijo` and `costo_fijo_monto` (and a future employee record) accessible only to `DUENIO`, and **never** exposed by the WhatsApp assistant.
- **Retention:** `mensaje.payload` grows fast; define how much is kept.

### 8.2 Domain calculations (pure functions with tests)

- **Gross quantity** of an ingredient: `net ÷ (1 − waste)`.
- **Batch cost** = Σ `gross quantity × unit cost`. **Cost per empanada** = batch cost ÷ `rinde_unidades`. **Cost per dozen** = cost per empanada × 12.
- **How many empanadas the stock yields:** the **minimum** across ingredients of `stock ÷ quantity per empanada`; the ingredient that gives the minimum is the **limiting** one.
- **Fixed-cost totals** (`Frecuencia`, `TotalFijo`, in `finanzas`): each amount is converted to exact cents per year (weekly × 52, fortnightly × 24, monthly × 12, bimonthly × 6, yearly × 1); per week = yearly ÷ 52 and per month = yearly ÷ 12, rounded only once at the end (HALF_EVEN), never line by line. Only active costs with their current amount count.
- **Weekly break-even** (`CalculadoraEquilibrio`, in `finanzas`) = fixed costs per week ÷ contribution margin per empanada (from `MargenesProductos`), rounded **up** to whole empanadas. It is shown in dozens per week (÷ 12) and per day (÷ 12 ÷ opening days, derived from the weekly schedule in `pedidos`; with 0 days there is no per-day figure), both from the whole empanadas, with 1 decimal. While there are no sales it is a **range**: the product that leaves the most gives the minimum and the one that leaves the least the maximum (tie: the first by name). Without a price or a complete cost, the product is left out and named; if any leaves ≤ 0, the maximum is "no se cubre" (not covered) and it is named. Without fixed costs, both ends are 0. With sales, it will be computed with the real mix.
- **Margin per channel** = price − cost − channel commission.
- **Price calculator** (`CalculadoraPrecios`, in `catalogo`): everything is an assorted mix. Outside combos, the price is Σ `quantity × unit price` of each product's tariff (Común if it has no other); the dozen is × 12 and the half dozen × 6, with no price of their own. A combo charges its fixed price if the quantity matches and all the empanadas are from tariffs it accepts. Everything in whole cents: there is no rounding.
- **Cheapest price for an order** (`CalculadoraCombos`, in `catalogo`): exact dynamic programming over how many empanadas of each tariff remain (all of one tariff cost the same). Any number of active combos, even repeated, each only with tariffs it accepts, and the rest per unit. Tie: lower total, fewer combos, lower ids. If the order exceeds the work limit (`LIMITE_OPERACIONES`, `MAX_ESTADOS`), it is charged per unit with a notice (`limiteSuperado`).
- **Contribution margin** = price − cost per empanada (without fixed costs), per unit, half dozen and dozen; without a price or with an incomplete cost there is no number. A combo's is a **range**: `price − quantity × cost of the most expensive accepted flavor` to `price − quantity × cost of the cheapest`. The real margin comes from sales.

## 9. Key flows

### 9.1 Customer message (R3)
1. Meta calls the webhook. The `X-Hub-Signature-256` signature is validated: the body is received as `byte[]`, HMAC-SHA256 is computed with the App Secret and compared in constant time with `MessageDigest.isEqual`; only then is the JSON parsed.
2. The raw message is stored with a unique `wa_message_id` (idempotency) and status `PENDIENTE`. The response is `200`.
3. A worker takes pending ones with `SKIP LOCKED` and identifies whether the number is the **owner** (→ `asistente` flow) or a **customer** (→ `conversaciones`).
4. The state machine decides the action. If text needs interpreting, it calls the LLM port.
5. The result is **validated**: existing and available products, reasonable quantities, valid time, no ambiguities.
6. The reply to the customer comes from **templates in the code**, not from the model.
7. On confirmation, the order is created (with price and cost frozen), the event is recorded and `pedido.creado` is published; the board receives it over SSE.

### 9.1b Counter order (R1, implemented)
1. Take order (`/pedidos/nuevo`): Horno and Frita (baked and fried) per flavor, pickup time or Mostrador (counter), optional name and phone. The live price comes from `POST /api/pedidos/cotizacion` (cheapest combo).
2. "Imprimir comanda" (print order ticket) creates the order (`TOMADO`, prices frozen, number of the day): it stays in the **print queue**.
3. The screen prints the two 80 mm copies and marks the order printed: `EN_PREPARACION`, and its empanadas leave the stock (the shortfall is produced without blocking, with a notice). The queue prints on its own whatever remains in `TOMADO` (another tab, a failure, future channels). With the ticket printed, the Tomar pedido (take order) dialog closes and Pedidos (orders) shows "Pedido N° X impreso" (order no. X printed).
4. In Pedidos (a board with one column per status): "Para retirar" (ready for pickup, `PARA_RETIRAR`) and then Retirado (picked up, `RETIRADO`; only from Para retirar). Cobrar (charge: Mercado Pago or cash) is separate, at any time before the cash-register close. Cancelar (cancel, without payment) returns the stock.
5. At the end of the night, the owner does the cash-register close: expected per payment method, counted and difference.

### 9.2 Owner command (R2)
1. Message received from a number on the **allowlist** ("100 tapas 15000 pesos" — 100 pastry discs, 15000 pesos).
2. The interpreter returns a proposed action: type, ingredient, quantity, unit, amount, and whether it is a total or per unit.
3. Validations: the ingredient exists (by alias), the unit price is compared with the **last price** and warns if it strays far (prevents an extra zero).
4. The bot replies with a summary and **buttons** (Confirmar, Corregir, Cancelar — confirm, correct, cancel). `asistente_accion` is saved in status `PROPUESTA`.
5. On confirmation, the purchase is recorded, the ingredient cost is updated and `compra.registrada` is published.
6. **Undo** within a time limit creates the reverse movement.

### 9.3 Purchase → costs → alert (inflation)
> **Status (2026-11-04):** today there are no cost events. `productos` computes each empanada's cost **on read**, asking `abastecimiento` for the current costs in batch (`CostosInsumos.costosDe`), so it is never out of date. The flow below is still the plan for when there is something to **react** to (margin alerts with sale prices); only then do the event and the history appear.

`compra.registrada` → `abastecimiento` updates `costo_unitario_actual` → `insumo.costo_cambiado` → `recetas` recalculates and stores history → `receta.costo_cambiado` → `finanzas` compares with the sale price; if the margin falls below a configurable threshold, it publishes `alerta_margen.generada` → the `asistente` notifies the owner ("la carne subió 8%, tu margen por docena de lomo pasó de $A a $B" — beef went up 8%, your margin per dozen lomo went from $A to $B). Since the owner just wrote, the reply falls within the 24-hour window.

## 10. State machines

### Order (implemented, V18)
```
TOMADO ──impreso──► EN_PREPARACION ──listo──► PARA_RETIRAR ──retirado──► RETIRADO
TOMADO | EN_PREPARACION | PARA_RETIRAR ──cancelar (unpaid)──► CANCELADO

Payment, separate:  SIN_PAGAR ──cobrar (MERCADO_PAGO | EFECTIVO)──► PAGADO ──anular cobro──► SIN_PAGAR
```
- `impreso` (printed) takes the empanadas out of stock; cancelling after printing returns them. A paid order cannot be cancelled (the payment is voided first) and, once the day's cash register is closed, the payment no longer moves.
- `RETIRADO` and `CANCELADO` are terminal. `EN_CAMINO` (on the way) exists for a future delivery and nothing moves to it yet.
- Retirado can only come from `PARA_RETIRAR` ("first Listo, then Retirado", S13): from `EN_PREPARACION` it is 409 "Primero pasá el pedido N° X a Para retirar" (first move order no. X to ready for pickup).
- Para retirar (`/listo`) or Retirado before printing, and repeating a transition, are 409; repeating "impreso" does nothing. Invalid transitions are rejected by the domain (`Pedido`), not the screen.
- Planned: bot orders will have to be confirmed before entering the queue ("the bot will have to ask permission to accept the order ticket") and ask before going over the stock.

### Customer conversation
| Status | Event | Action | Next |
|---|---|---|---|
| (none) | First message | Welcome, privacy notice, interpret | `ARMANDO_PEDIDO` |
| `ARMANDO_PEDIDO` | Missing information or ambiguity | Ask | `ARMANDO_PEDIDO` |
| `ARMANDO_PEDIDO` | Order complete | Summary and total | `CONFIRMANDO` |
| `CONFIRMANDO` | Confirms | Create order | `ESPERANDO_PAGO` or `CERRADA` |
| `CONFIRMANDO` | Corrects | Reinterpret | `ARMANDO_PEDIDO` |
| `CONFIRMANDO` | Cancels | Discard draft | `CERRADA` |
| `ESPERANDO_PAGO` | Payment confirmed | Notify | `CERRADA` |
| any | Asks for a person, unsupported message or repeated failures | Alert on the board | `DERIVADA_A_HUMANO` |
| any | Inactivity | Close | `CERRADA` |

### Assistant action
`PROPUESTA` → `CONFIRMADA` | `RECHAZADA` | `EXPIRADA`; from `CONFIRMADA` → `DESHECHA`.

## 11. AI: interpreters and safety

**Two interpreters, two flows, two sets of capabilities.** The customer flow **has no access** to anything about purchases, costs or configuration; it can only propose an order. The owner flow is only activated for allowlisted numbers.

**Order interpreter output (validated against a schema; the example values are customer text, in Spanish):**
```json
{
  "intencion": "nuevo_pedido | modificar | consulta | confirmar | cancelar | otro",
  "items": [{ "producto_id": 12, "cantidad": 6, "notas": "bien cocidas" }],
  "horario_retiro": "HH:mm | null",
  "ambiguedades": ["no queda claro si 'de pollo' es pollo o pollo y cebolla"]
}
```

**Rules**
- The model **only returns JSON**. Replies to the user come from templates in the code. If the model cannot talk, nobody can use the bot as a free AI chat.
- **Untrusted input:** all customer text (and the owner's too, if they paste third-party messages) goes through the schema and validations before anything is executed. This is the defense against *prompt injection*.
- Prices come from the catalog; the model does not set them.
- **Do not auto-approve based on the "confidence" the model declares.** Use rules: existing and available items, quantities in range, no ambiguities, valid time.
- When in doubt: ask. If the LLM fails or does not respond: hand off to a person.
- **Abuse limits:** messages per hour and per day per phone number, maximum message length, token budget per conversation, fixed off-topic reply and hand-off after several attempts.
- Monthly **spending cap** in the LLM provider's console and an alert for abnormal usage.
- **Evaluation:** two sets of real messages with their expected output (customers and owner), run before changing the prompt or the model.
- Keep the bot scoped to the business: Meta's policy for AI providers targets general-purpose assistants.

## 12. Security

- **Webhooks** (Meta and Mercado Pago): public routes with signature verification, idempotency and CSRF disabled only on those routes.
- **Panel:** local login with email and password. Session in Postgres (Spring Session JDBC) with a `SESSION` cookie that is `httpOnly`, `SameSite=Lax`, 30 days and `Secure` in production; CSRF with `XSRF-TOKEN` (cookie readable by JS, token in memory in the SPA); `DUENIO` and `EMPLEADO` roles applied per route in `SecurityConfig` (`hasRole`); `@PreAuthorize` is kept for per-method rules when needed. Outside the session (`/api/auth`, `/api/me`), `EMPLEADO` only reaches `/api/pedidos/**`, except `/configuracion` and `/cierre`.
- **Passwords:** BCrypt hash with cost 12. The hash is never returned by the API or written to logs.
- **First owner:** created with `BOOTSTRAP_OWNER_EMAIL` / `BOOTSTRAP_OWNER_PASSWORD` only if the `usuario` table is empty; never with data in the repository.
- **Sensitive data** (wages and fixed costs): `DUENIO` only, and out of reach of the WhatsApp assistant.
- **Controlled sign-ups:** only the owner creates, edits, deactivates and reactivates users (§6.3.7). Deactivating, or changing the role or password, closes their sessions and streams; nobody deactivates themselves and the last active owner cannot be deactivated or demoted. Each user changes their own alias and password (with the current one); that closes their other sessions.
- **No session garbage:** `requestCache` is disabled, so an anonymous 401 does not create rows in `spring_session`. `GET /api/me` is kept: it is the standard pattern and the frontend uses it to revalidate the session after an F5.
- **Login rate limit:** `POST /api/auth/login` allows 5 failed attempts per IP every 15 minutes (BCrypt is expensive and the endpoint is public); on IPv6 it counts per /64 prefix, because a client usually has the whole /64 and could rotate addresses. After that it responds 429 with `ProblemDetail` and `Retry-After`, without reaching BCrypt. A successful login does **not** reset the counter (otherwise any valid account, an employee's for example, would give unlimited attempts against the others): failures expire on their own with the window. It lives in memory (`LimiteIntentosLogin`, a single JVM), cleans up expired entries and has a cap on keys.
- **`Cache-Control: no-store`** on every API response (Spring Security headers, explicit in `SecurityConfig`).
- **`prod` profile** (`application-prod.properties`, `SPRING_PROFILES_ACTIVE=prod`): `Secure` `SESSION` cookie; Swagger, OpenAPI and `/webjars` turned off; actuator exposes only `/actuator/health`, without details or components; `server.forward-headers-strategy=native` takes `X-Forwarded-For`/`-Proto` only from internal IPs (the reverse proxy on the Docker network), so the rate limit sees the real IP and the scheme is https. Without a profile, everything stays as in development.
- **Backend without a public port:** in prod it only listens inside the internal Docker network, behind Caddy (see the deploy guide).
- **CORS** limited to the frontend's domain.
- **Secrets** only as environment variables: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `BOOTSTRAP_OWNER_EMAIL`, `BOOTSTRAP_OWNER_PASSWORD`, `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`, `WHATSAPP_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `LLM_API_KEY`, `SENTRY_DSN`.
- **Logs** without full phone numbers or sensitive amounts.
- **Privacy:** store the minimum about customers, notice in the first message, a process to delete data on request (Ley 25.326, Argentina's data protection law; check with a professional whether the database must be registered).
- WhatsApp **permanent token** (system user) stored as a secret and rotatable.

## 13. Infrastructure, deployment and operations

**Services (Docker Compose in production):** `postgres`, `api` (a single JVM, includes the inbox worker) and `caddy` (automatic HTTPS, serves the built frontend and proxies `/api` and `/webhooks`).

**Backend image:** multi-stage build with JDK/JRE 25 (Temurin, for example) or `spring-boot:build-image`. Optional: `-XX:+UseCompactObjectHeaders`, measuring the effect on memory.

**Sizing:** a 2 vCPU, 4 GB VPS is more than enough; the JVM needs more memory than Node, so do not go below 2 GB.

**CI/CD (GitHub Actions)**
1. `backend`: Java 25, Maven with cache, tests with Testcontainers.
2. `frontend`: `npm ci`, lint and build (typecheck included in the build).
3. `deploy`: build the image, push it to a registry and deploy over SSH (`docker compose pull && up -d`).

**Deployment window:** outside the shop's opening hours and never at peak times.

**Operations**
- Nightly `pg_dump` sent **off the VPS** and a **tested** restore.
- `/actuator/health` endpoint, uptime monitor and Sentry.
- Alert if the inbox piles up pending messages.
- Basic hardening: key-based SSH, firewall (22, 80, 443), automatic security updates.
- Short **runbook**: what to do if the API goes down, if the inbox falls behind or if a backup has to be restored.
- **Business plan B:** the phone and paper always keep working.

## 14. Testing

| Level | What it covers | Tool |
|---|---|---|
| Unit | Price, cost and break-even calculators; state machines; phone number normalization | JUnit 5 |
| Module | One isolated module with its events | `@ApplicationModuleTest` |
| Integration | Repositories and transactions with real Postgres | Testcontainers |
| Web | Controllers, permissions and errors | MockMvc |
| Architecture | Boundaries between modules and layers | `ApplicationModules.verify()` + ArchUnit |
| AI | Sets of real messages and expected output | Evaluation script |
| E2E | Simulated webhook → order on the board | MockMvc / HTTP |

Top priority: **costing and pricing**, **state machines** and **permissions**.

## 15. Frontend

- **React 19 + TypeScript 5.9 + Vite 8 + Tailwind 4**, installable as a PWA and designed for tablets (large buttons, sound alert with an "Activar sonido" (enable sound) button, screen always on with Wake Lock).
- **Types generated from OpenAPI** with `openapi-typescript`. The output (`src/api/schema.d.ts`) is committed because CI does not start the backend; it is regenerated with `npm run api:types`. A contract change in Java breaks the frontend build, not a user. TypeScript stays pinned at 5.9 until the generator supports TS 7.
- **Router since R1 (React Router).** `App.tsx` resolves the session (`useSesion`, state machine `cargando | anonimo | autenticado | error`); with a session, `AppRoutes` mounts the routes inside `AppLayout`. `SoloDuenio` hides owner screens: it is UX, real authorization belongs to the backend. In production Caddy has to return `index.html` for any SPA route.
- **TanStack Query since R1** for server state: one `queries.ts` per feature with *query keys* and invalidation after every mutation. Form state stays in `useState`. Paginated lists include filters and page in the *query key* and use `placeholderData: keepPreviousData` so the table does not empty out when changing page; text search waits ~300 ms before requesting.
- **A single `fetch` point:** `src/api/client.ts` handles CSRF, cookies, `ProblemDetail` and 204 responses.
- **UI rule:** screens use `shared/ui` and tokens from `index.css`; they do not write loose colors.
- **SSE:** on reconnect, refetch the state; SSE is not the source of truth.
- **Fast entry screen** as the UX priority: the metric is entering an order while the customer is still talking on the phone. Tomar pedido (`features/pedidos/toma`) copies the paper order ticket.
- **Order-ticket printing** (`features/pedidos/impresion`): `AreaImpresion` is mounted once in `AppRoutes`, hidden on screen; `@media print` in `index.css` hides the app and sets the page to 80 mm. `impresora.ts` prints one ticket at a time and marks the order printed; `useColaImpresion` polls the queue every ~5 s in Tomar pedido and in Comandas (order tickets). See §6.3.5 for the limits (a single PC with the queue, `--kiosk-printing`).
- Currency with `Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 })`, in a single place.
- Organization **by feature**, not by file type.

## 16. Conventions

- Domain in Spanish (`pedido`, `insumo`, `jornada`); technical terms in English.
- Records for DTOs, events and value objects; Lombok only on entities (no `@Data` on JPA entities).
- Entities with explicit `LAZY` on `@ManyToOne` and `@Version` where there is concurrency.
- An `Auditable` class with `@MappedSuperclass` for `creado_en` and `actualizado_en`.
- Environment variables in `UPPER_SNAKE_CASE`, validated at startup.
- An injectable `Clock` instead of `Instant.now()`.
- No Java preview features.

## 17. Decision log (summarized ADR)

| # | Decision | Alternatives | Reason | Revisit when |
|---|---|---|---|---|
| 1 | Modular monolith with Spring Modulith | Microservices | A single maintainer; verifiable boundaries | Much larger team or load |
| 2 | Java 25 + Spring Boot 4.1 | NestJS | Higher productivity with the Java/Spring ecosystem; Modulith provides verifiable modules | — |
| 3 | No Redis; inbox and events in Postgres | Redis + BullMQ | One less piece to operate | Very high volume |
| 4 | Local login with email + password (BCrypt 12) and JDBC session in Postgres | Google OIDC, JWT | Does not depend on an external provider or a Google account; the panel works without internet (LAN only); immediate session revocation by deleting the row | Need for MFA, self-service password recovery or third-party login |
| 5 | SSE for the board | WebSocket/STOMP | There is only server-to-client push | Need for a bidirectional channel |
| 6 | Money in `long` + unit costs in `numeric` | Everything in `decimal` | Exactness with enough precision for cheap ingredients | — |
| 7 | Official WhatsApp Cloud API | Unofficial libraries | Risk of being banned | — |
| 8 | Two separate interpreters (customers and owner) | A single assistant | Smaller attack surface | — |
| 9 | LLM behind a port and only returns JSON | Free-form model replies | Security and costs | Better or cheaper models |
| 10 | Own delivery out of scope; PedidosYa via daily summary | Integration with the partner API | Integration requires being a partner and is a project in itself | PedidosYa's weight in sales |
| 11 | Monorepo | Separate repos | A single maintainer, front/back contract kept in sync | Several clients with their own configuration |
| 12 | Always-on VPS | Free plans that sleep | A lost webhook is a lost order | — |
| 13 | Persistence without ports: services use the Spring Data repositories and the JPA entity is also the domain object (no `CompraEntity` or mappers) | Ports and adapters for the database (level 1); domain and entity separated with mappers (level 2) | Spring Data is already an interface; Testcontainers tests prove what matters (locks, sequences, migrations) and an in-memory *fake* does not; Modulith already prevents another module from touching the repositories; a single maintainer. It is a chosen shortcut, not strict hexagonal. **External services** (WhatsApp, LLM, payments) do always go behind a port | A second data source, a domain whose logic starts to depend on persistence, or service tests that need to run without a database |

## 18. Assumptions and open items

- [ ] Final versions: Spring Modulith compatible with Boot 4.1, Flyway with PostgreSQL 18, Lombok (≥ 1.18.42) and ByteBuddy/Mockito compatible with JDK 25.
- [ ] Names of the Boot 4.1 starters (JDBC session, actuator, security).
- [x] Pricing rules (assorted dozen, lomo, combos, rounding): resolved in the catalog (2026-11-19). Tariffs with only a unit price, everything is an assorted mix, discounts only as combos, whole cents without rounding (see 8.2).
- [ ] Whether the PedidosYa portal allows exporting the sales report.
- [ ] What exactly the owner flow covers in R2 (purchases and expenses first; queries later).
- [ ] Final hosting and domain.
- [ ] Rate limit on `/api/auth/login` and `Cache-Control: no-store` before exposing the backend to the internet.
- [ ] Account model for shared devices (one account per person or per device).
