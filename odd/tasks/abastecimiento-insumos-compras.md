# Abastecimiento: insumos y compras (R1, slice 1)

First R1 slice: register supplies (insumos) and purchases (compras), and derive each supply's current unit cost from the latest purchase.
Backend module `abastecimiento`; frontend screens come in T2. Read this whole file up to `## Log` before working.

## Specs

- **S1 — Supply (insumo).** Fields: `nombre` (unique, case-insensitive), `unidad_base` enum `GRAMO | MILILITRO | UNIDAD`, `costo_unitario numeric(18,6)` (centavos per base unit, nullable until the first purchase), `costo_actualizado_en timestamptz`, `activo boolean`, `version` (optimistic locking), Auditable timestamps. **No stock/quantity field** (stock is R4). A supply is never deleted.
- **S2 — Purchase = header + items.** `compra`: `fecha date` (when it was bought, distinct from `creado_en` = when it was loaded), `proveedor` (optional text), `origen` enum `MANUAL | ASISTENTE`, `anulada boolean`, `registrada_por bigint` (user id, no FK object across modules), Auditable timestamps. `compra_item`: `compra_id`, `insumo_id`, `cantidad numeric(18,4)` already in base unit, `costo_centavos bigint` = total cost of that line. Purchases are immutable facts: they are voided (`anulada`), never edited or deleted.
- **S3 — Unit conversion lives in the domain.** Purchase input unit enum `KILOGRAMO | GRAMO | LITRO | MILILITRO | UNIDAD`. KILOGRAMO→GRAMO ×1000, LITRO→MILILITRO ×1000, same unit ×1. An input unit incompatible with the supply's base unit (e.g. LITRO for a GRAMO supply) is rejected. Example from the user: "1kg de queso por 10000 pesos" → 1000 g, unit cost $10/g (= 1000.000000 centavos/g); "15 unidades de tapas por 15k" → 15 u, $1000/u (= 100000.000000 centavos/u).
- **S4 — Cost policy: replacement cost (last purchase price).** A supply's `costo_unitario` = `costo_centavos / cantidad` of its most recent **non-voided** purchase item, ordered by `compra.fecha` desc, then `compra.id` desc. Division with scale 6, `RoundingMode.HALF_EVEN`. It is computed by a pure domain function over the purchase history (no Spring, no DB) so it can always be rebuilt.
- **S5 — Loading an old ticket does not overwrite a newer cost.** Registering a purchase whose `fecha` is older than the supply's latest valid purchase leaves `costo_unitario` unchanged.
- **S6 — Voiding recomputes.** Voiding the purchase that set the current cost reverts `costo_unitario` to the previous valid purchase; if none remains, `costo_unitario` and `costo_actualizado_en` become null. Voiding an already-voided purchase → 409.
- **S7 — Single writer of the cached cost.** Only the application use cases (register / void) update `costo_unitario`, in the same transaction as the purchase change. `costo_actualizado_en` is set from the injected `Clock` only when the value changes.
- **S8 — Validation (400 ProblemDetail, nothing persisted).** Purchase must have ≥1 item; `cantidad > 0`; `costo_centavos > 0`; `fecha` not in the future (per `Clock`, zone `America/Argentina/Buenos_Aires`); supply must exist and be active; the same supply cannot appear twice in one purchase; incompatible unit (S3). Supply name blank → 400; duplicate name → 409.
- **S9 — API (all `DUENIO` only; anonymous 401, `EMPLEADO` 403).**
  - `GET /api/insumos` → active supplies with current cost.
  - `POST /api/insumos` `{nombre, unidadBase}` → 201 with the supply.
  - `GET /api/compras` → purchases, newest `fecha` first, with items.
  - `POST /api/compras` `{fecha, proveedor?, items:[{insumoId, cantidad, unidad, costoCentavos}]}` → 201 with the purchase; `origen = MANUAL`, `registrada_por` = current user.
  - `POST /api/compras/{id}/anular` → 204; unknown id → 404; already voided → 409.
  - Response DTOs are records with `@NotNull` on required fields (same pattern as `MeResponse`) so the generated TypeScript types are strict.
- **S10 — Module boundaries.** Package `com.sanmartin.empanadas_backend.abastecimiento` with `internal/{domain,application,infrastructure/persistence,web}`, same shape as `usuarios`. `package-info` with `allowedDependencies = {"shared", "usuarios"}` (uses the public `UsuarioActualProvider`). `ApplicationModules.verify()` must pass.
- **S12 — Correcting a purchase (option B, L17).** "Corregir" = void the original and register its replacement in ONE transaction; the replacement stores `reemplaza_a` (the original's id). The UI opens the purchase form pre-filled with the original. No time limit. Correcting an already-voided purchase → 409; unknown id → 404; the replacement goes through the same validation as a new purchase (if it is invalid, nothing changes: the original stays valid). Costs are recomputed for every supply of the original and of the replacement.
- **S11 — Out of scope for this slice:** stock and consumption, supply aliases, the WhatsApp assistant, `insumo.costo_cambiado` event (added with `recetas`, when it has a consumer), expenses (`gasto`) and fixed costs (`finanzas`).

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S10 backend: migration V5, domain + pure calculators, use cases, persistence, REST, security rules, tests | inline (worker failed without writing) | implemented, 50/50 tests green; independent verify (risk item 2) unavailable (subagent failed) | 71c2998 (model), 390568c (API + security) |
| T2 | S9 frontend: router, TanStack Query, supply list/create, purchase form and list, void; regenerate `schema.d.ts` | inline, agent-led, explained at the end (L16) | done: lint+build green, proxy smoke test passed, not checked in a real browser | see next commit |
| T4 | S12 backend: V6 `reemplaza_a`, use case `corregirCompra`, endpoint, tests | inline; the user asked to have it done and shown (late session) | done, 63/63 green | 6c1e827 |
| T5 | S12 frontend: "Corregir" button, pre-filled purchase form, show the link between original and replacement | inline, agent-led | done: lint+build green, not checked in a browser | next commit |
| T3 | Close backend part: CHANGELOG entry, docs/arquitectura.md update | inline | done | see Log L12 |

## Log

- **L1 (user, 2026-11-02):** "yo empezaria por las recetas. Cuanto cuesta hacer una empanada, para eso vamos a necesitar tambien los insumos, para lo que vamos a necesitar los ingresos y egresos de insumos, cantidades y precios. Transformandolos en la unidad minima, si por ejemplo entra 1kg de queso por 10000 pesos (lo guarda como un ingreso),pero ademas lo pasaria a 1 gr por 10 pesos para cuando hagamos las recetas sea mas facil calcular el costo. Otro ejemplo compra 15 unidades de tapas por 15k pesos entonces tambien se guarda que 1 unidad cuesta 1000 pesos."
- **L2 (decision):** order insumos+compras → recetas + cost calculator → catalog. "Egresos"/stock deferred to R4.
- **L3 (decision):** cost policy = last purchase price by `fecha` (replacement cost), not "highest" and not FIFO/weighted average, because those depend on unreliable stock.
- **L4 (user):** future owner chatbot registering purchases ("1 kg de queso 100 lucas") → same use case as the REST controller; `origen` field; void instead of delete.
- **L5 (decision):** purchases and expenses stay separate tables (unify by behavior, not appearance); fixed costs are configuration, not auto-generated expense rows. Both belong to `finanzas`, later.
- **L6 (user):** model proposed by the user corrected: no `cantidad` (stock) on insumo; purchase is header + items; `fecha` ≠ `creado_en`.
- **L7 (decision):** `costo_unitario` is stored as a derived cache (denormalization) because of module boundaries and change detection; single writer + pure recompute function + tests mitigate desync.
- **L8 (assumption, reversible):** supply and purchase endpoints are `DUENIO`-only until the owner decides employees may load purchases.
- **L10 (evidence):** native review assess marked 390568c high (security hot path); inspect stopped with `managed_assets_outdated` (requires `gentle-ai sync --agent pi`, outside the repo; pending user decision).
- **L11 (user, 2026-11-03):** "Por las dudas esto ahora terminalo pero para la proxima quiero que vayamos modulo a modulo, clase a clase trabajandola juntos. No que hagas todo todo y despues me lo expliques."
- **L12 (evidence):** added test for EMPLEADO 403 on POST /api/compras and /anular (5876c4c). After the user ran `gentle-ai sync --agent pi` (PATH binary 4.3.1), native inspect still stops with `managed_assets_outdated`; it names the pinned binary `~/.pi/gentle-ai/main/gentle-ai/88ed7a3…/gentle-ai sync --agent pi`. Native review not run; independent verifier unavailable.
- **L13 (evidence, 2026-11-03):** native review `review-55d4db4591d7449f` (risk, resilience, reliability) APPROVED and acknowledged (authority burned). Non-blocking findings for later work: unmapped DataIntegrity/optimistic-lock errors → 500 (R3-unmapped-concurrency-errors, R4-crear-insumo-race, R4-db-check-bypass); `anularCompra` reads the purchase before taking the insumo lock (R3-anular-lock-after-load, R4-anular-stale-read); cantidad/costo precision overflow vs numeric(18,4) (R1-numeric-overflow, R3-cantidad-precision-overflow); null-field NPE paths (R3-null-cantidad-fecha-npe); missing tests for negative cost / null body; cookies still in git history (R1-cookies-history).
- **L14 (user/decision):** validation split agreed (user proposed 1,4,6,7; corrected to annotations 1,2,3,6,7 on the command, code for 4,5,8,9); `shared` in subpackages; @StandardException; changelog in docs/; keep the old cookie in git history.
- **L15 (evidence):** review findings fixed + pre-existing test-order bug (spring-security-test csrf() mutates the shared context) fixed; 56/56 green in filesystem and reverse-alphabetical order.
- **L16 (user, 2026-11-03):** "en cuanto al frontend, en este caso ir clase por clase no me sirve porque yo no se nada de frontend [...] prefiero que lo hagas vos y que me expliques al final cada cosa de forma mas general [...] Backend clase a clase, paso a paso (puedo participar mucho mas)." Standby: re-validating cantidad/costo inside Compra.
- **L17 (user, 2026-11-03):** "para mi las compras se tienen que poder editar por si te confundiste en una boludez y no queres rehacer todo de 0 [...] tal vez dar un tiempo limite para modificarlo". Options discussed: A in-place edit with time limit vs B void+replace atomically with `reemplaza_a`. User: "Genial la idea b es buena."
- **L9 (user):** "Prefiero que vos las escribas para ahorrar tiempo pero que me muestres y expliques para no quedarme atras en entendimiento de codigo. Las cosas obvias o que se dan por entendidas no hace falta explicarlas excepto que te lo pida explicitamente."
