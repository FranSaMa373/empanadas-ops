# Changelog

A record of every feature or relevant change: what was decided, why, and what was implemented.
Newest entries first.

UI labels, screen names and messages are quoted in Spanish, as the app shows them (the product UI is in Spanish on purpose), with an English gloss where it helps. Owner quotes are translated. The `S#` / `L#` / `D#` / `P#` markers point to specs, log entries, agent defaults and pending items of the local working documents of each feature (not part of the repository).

---

## [0.3.0-alpha.1] - 2026-12-10

Users and accounts, and a repository ready to be shown as a portfolio piece.

### What it brings

- **My account** ("Mi cuenta", for every user): change the alias shown in the app ("Marcelo" with "Dueño" underneath; the email stays the login) and the own password, giving the current one. Changing the password closes the user's other sessions and renews the current one.
- **User management** ("Configuración › Usuarios", owners only): create owners and employees, edit their alias, change their role, deactivate and reactivate them, and set a new password for someone who forgot theirs. Nobody can deactivate themselves and the system never runs out of active owners.
- **Password rule:** at least 10 characters, 3 digits and no spaces, with a message naming what is missing.
- **Access changes take effect at once:** deactivating someone, changing their role or resetting their password closes their sessions and live board streams; every request also rechecks that the user is still active with the same role. Wrong current passwords on "Mi cuenta" are limited to 5 per 15 minutes per account.
- **Migration V24** adds `usuario.version` (default 0, safe on an existing database).

### Repository

- README, docs and changelog in English (the UI stays in Spanish on purpose); `docs/arquitectura.md` is now [architecture.md](architecture.md).
- Design-tool files removed; the product brief and the design system live in [product.md](product.md) and [design-system.md](design-system.md).
- Deploy guide fixed: the Neon URL uses `?sslmode=require` only (`channelBinding=require` broke the Render deploy), and the password steps describe the real screens.
- **Version** `0.3.0-alpha.1` in `pom.xml` and `package.json`.

---

## [0.2.0-alpha.1] - 2026-11-30

Closes R1: the kitchen in real time, offline use and a free deploy for the trial stage.

### Highlights

- **Live board:** the kanban, Comandas and the print queue update on their own when another tab or device changes an order (SSE on `GET /api/pedidos/eventos`, module `tablero`). While the live connection is up, the periodic check drops to every 30 seconds.
- **Sound:** a sound plays when an order taken in another tab or device comes in, and before its pickup time (15 minutes by default, changed per device in Configuración › Pedidos (Settings › Orders); an order taken inside that window does not alert). It can be muted, and it asks for "Activar sonido" (enable sound) until the first tap.
- **Offline:** what was loaded stays visible and you can move between tabs, with the notice "Sin conexión, datos de HH:MM" (offline, data from HH:MM); the app opens even if it is reloaded without internet. The only thing you can do is move orders between states: they show as "N cambios por enviar" (N changes to send) and are sent in order when the connection returns (with the same idempotency key if retried). Moving an order to En preparación (in preparation) for the first time prints the comanda and needs a connection.

### Deploy

- **Free deploy (trial stage):** frontend on Vercel (it forwards `/api` to the backend, so the browser sees a single origin), backend on Render's free tier (Docker, `render.yaml`, JVM tuned to 512 MB) and Postgres on Neon. A cold start takes a few minutes. Guide in [deploy.md](deploy.md); the VPS with Docker Compose and Caddy remains available for later.
- **Version** `0.2.0-alpha.1` in `pom.xml` and `package.json`.

---

## [0.1.0-alpha.1] - 2026-11-26

First alpha release, to start trying it in the shop with the system on the internet. It gathers everything from R1 in the entries below, plus what was needed to publish it.

### Highlights

- **Operations:** supplies with units and conversions, purchases, products with a recipe and cost per empanada, and stock of supplies and empanadas as a ledger of movements.
- **Catalog:** price lists, combos (which can be limited to some days of the week), margins and a quoter that applies the cheapest combo on its own.
- **Finances:** fixed costs with history, break-even point and a daily cash close.
- **Orders:** Tomar pedido (take an order) matching the paper comanda, a printed 80 mm comanda with a print queue, a Comandas kanban board (drag between columns, move one state back) and the week's opening hours in 5-minute slots.
- **Direction B redesign:** a light shell, a single style of row actions and lighter detail and edit dialogs on every screen.

### To publish it

- **`prod` profile** (`SPRING_PROFILES_ACTIVE=prod`): `Secure` cookie, Swagger and OpenAPI off, actuator only `/actuator/health`, `Cache-Control: no-store` on `/api` and the client IP from the proxy's `X-Forwarded-For`. Without a profile, development stays as before.
- **Login limit:** 5 failed attempts per IP every 15 minutes; after that, 429 with `Retry-After`.
- **Deploy on a VPS** with Docker Compose and Caddy (automatic HTTPS, `/api` on the same origin), Postgres without a public port and daily backups with `pg_dump`. Guide in [deploy.md](deploy.md).
- **Version** `0.1.0-alpha.1` in `pom.xml` and `package.json`.

---

## 2026-11-21 — Weekly opening hours with intervals, and a Finanzas section

For the owner: in **Configuración > Negocio** (Settings > Business) the opening hours are now set **per day and in intervals**, for example Tuesday from 12:00 to 14:00 and from 19:00 to 22:00. Each day shows its hours with a "+" to add another and a trash can to remove one; a day without hours is **Cerrado** (closed; orders only at the counter, Mostrador). Below it reads "Abre N días por semana" (open N days a week) and a single **Guardar** (save) saves the whole week. In Tomar pedido, the list of pickup times comes from today's intervals. The "Días que abre" (days it opens) field disappears: **it is computed** from the days that have hours, and Equilibrio (break-even) uses it. **Cierre de caja** (cash close) and **Equilibrio** come together under a new menu entry, **Finanzas**, with two tabs; the old addresses keep working.

### Decisions

- **Hours per day and in intervals** (S15, L17): "you should be able to configure the working day per day and even in intervals, Tuesday from 12 to 14 and from 19 to 22 for example". Replaces the single opening and closing time of P1.
- **Days open, derived** (L17): "Yes, they are computed (Recommended)": the days with at least one interval.
- **Finanzas with tabs** (S14, L17): "break-even on the other hand should be in a tab with the cash close, like finance or something" → "Finanzas entry with tabs (Recommended)".
- **Migration (agent):** the old value `finanzas.dias_abiertos` said how many days but not which, so it is not enough to pick them. V20 loads **all 7 days** with the existing opening and closing (19:00–23:00 if never set): **the owner has to close the days the shop does not open**. Until then Equilibrio divides by 7 (before, 6 by default).
- **Ends included (agent):** you can pick up right at the end of an interval (14:00 in 12:00–14:00), just as before you could at closing time. Two intervals may touch (12:00–14:00 and 14:00–16:00) but not overlap.
- **Dependency between modules (agent):** `finanzas` reads the open days through the public port `DiasDeAtencion` of `pedidos`. `pedidos` does not depend on `finanzas`, so there is no cycle; the hours stay in the module that uses them for the slots.
- Whole week closed: Equilibrio shows only the per-week figure (there are no days to divide by).

### Implemented

- **Backend:** V20 creates `jornada_intervalo (dia 1–7, desde, hasta)` with its CHECKs, migrates the opening/closing and deletes the keys `pedidos.apertura`, `pedidos.cierre` and `finanzas.dias_abiertos` from `configuracion`. Domain `JornadaSemanal` (validates 15 minutes, desde < hasta, overlap, the 7 days once each; today's slots after now; the pickup check: "A esa hora no se toman pedidos: hoy se atiende de 12:00 a 14:00 y de 19:00 a 22:00"). `GET/PUT /api/pedidos/configuracion` become `{dias:[{dia, intervalos:[{desde, hasta}]}], diasQueAbre}` (owner only); `GET /api/pedidos/toma` replaces `apertura`/`cierre` with `jornada` (today's intervals). `GET/PUT /api/finanzas/configuracion` were removed; `EscenarioEquilibrio.docenasDia` can be `null` (0 days).
- **Frontend:** weekly editor in Configuración > Negocio; **Finanzas** entry in Gestión (`/finanzas/cierre`, `/finanzas/equilibrio`; `/finanzas`, `/pedidos/cierre`, `/equilibrio` and `/costos-fijos/equilibrio` redirect keeping the query); Equilibrio shows "Días que abre: N (según la jornada)" with the link to Configuración > Negocio; the pickup-time help groups the intervals. `schema.d.ts` regenerated.
- **Tests:** domain `JornadaSemanalTest` (9), API `JornadaApiTest` (7), break-even with the derived days in `FinanzasApiTest` and `CalculadoraEquilibrioTest`; `PedidosApiTest` and `PedidoHorarioTest` were adapted.

---

## 2026-11-21 — Orders, printed comanda, Comandas and cash close

For the owner: a new menu group, **Atención** (service), for the counter. **Tomar pedido** is the paper comanda on screen: the flavours in two columns with an Horno (oven) counter (circled) and a Frita (fried) counter per flavour, how many of each there are, the pickup time or Mostrador (counter), optional name and phone, the number of the day and the total with the cheapest combo already applied. "Imprimir comanda" prints the two 80 mm copies (local and kitchen) on the thermal printer; once printed, the order moves to En preparación and its empanadas leave stock. **Comandas** shows tonight's orders, the ones to hand over soonest first, with Listo (ready), Retirado (picked up), Cobrar (charge: Mercado Pago or cash), Reimprimir (reprint) and Cancelar (cancel). **Cierre de caja** (owner only) says how much there should be in Mercado Pago and in cash; the counted amounts are entered and the difference is stored. In Productos, each flavour has its **short name** for the comanda, and the **Orden en la comanda** button chooses the order they print in.

### Decisions

From the discovery and the prototype (the pedidos-comanda task notes, and prototype artboards 05 and 06 (removed; in git history)):

- **The system prints the comanda**, so nothing is written twice: "if they want to keep using written comandas it would mean typing on the page and then writing the comanda by hand".
- **The screen and the comanda copy the paper one** ("the idea is to keep what they already know"): two columns of flavours with H and F columns; the same flavour can go to the oven and fried in one order ("if they order one chicken fried and one chicken baked"); **the circle is oven** ("ah no, then it's fine, the circle is oven, I got confused"). No "Surtida sugerida" (suggested assortment) ("I don't see the point").
- **Automatic combos** ("Automatic (Recommended)"): "if a customer buys 2 dozen without lomo and there is an offer that covers it, you should take it". It can be removed.
- **Optional name and order number:** "if they call or at the counter we leave it optional but with an order number generated in case there are problems". Paid at pickup.
- **Configurable flavours:** "it should be configurable, if you have more products, there are more products on the comanda" (order and short name).
- **Configurable hours, partly:** "the user has to be able to configure the working hours. But leave it as pending." The minimum was done: opening and closing, 19:00–23:00 while nothing is set.
- **Screen validated:** "It doesn't matter, I think more accessible than this is impossible, let's move on to the implementation". The current time in view and only future times in the list: "an earlier time is not even an option".

From the implementation (the pedidos task notes):

- **Stock: subtract and allow going over:** "if they went ahead anyway it's because either the stock was outdated or they make it on the spot, so technically stock goes up". The shortfall is recorded as production that uses supplies, "but it is not blocking"; going over "is only in manual mode, the bot in the future will have to ask".
- **States:** "Taken, in preparation (the natural state when the comanda is printed), on the way (not useful yet), ready for pickup (ready at the counter), picked up. And a separate state is paid, unpaid." Payment is Mercado Pago or cash.
- **Comandas screen:** "all of tonight's comandas showing first the most recent to pick up. I doubt there's a double screen for now."
- **Printing from the browser, ready to print on its own:** "with the bot the comanda would be built in the system and would have to print directly, so the kitchen people know an order was made because the comanda comes out"; "The idea is that it prints on its own". That is why it is a print queue.
- **Simple cash close** ("Yes, simple (Recommended)").
- **Agent defaults, to confirm in the review:**
  - D1: the order number goes back to 1 every business day (America/Argentina/Buenos_Aires). A night that runs past midnight is not handled yet.
  - D2: Cancelado exists for mistakes (owner and employees); cancelling an already printed order returns its empanadas to stock (the automatic production of the shortfall is not undone).
  - D3: prices, combos and totals are frozen on the order when it is created.
  - D4: the search for the cheapest combo is a pure function of `catalogo`, exposed through a public port; "Quitar combo" (remove combo) saves the order by unit.
  - D5: employees take orders, use Comandas and charge; only the owner sees the cash close and changes the hours.
  - D6: the short name has up to 12 characters (it has to fit in the 80 mm grid).
  - From the backend (L6): Retirado is accepted from En preparación or Para retirar (**corrected by the owner, L16:** "No: first Listo, then Retirado"; Retirado only comes from Para retirar); Listo or Retirado before printing is 409; repeating a transition is 409, except "mark printed" (does nothing and returns the stored warnings); a charged order is not cancelled ("primero anulá el cobro", void the charge first, with the new Anular cobro); once a day's cash is closed, its charges do not move (409); earlier days can be closed and a future day is 400; orders carry no `version` (each transition locks the row); 0/0 lines are ignored and the same product repeated is summed; pickup times are every 15 minutes, strictly after now and up to closing (corrected by the owner, L12: not before opening either); order of the night: active ones by due time (the pickup time, or the time taken for Mostrador), then picked-up ones and finally cancelled ones; the print queue is today's Tomado orders with the full grid; `GET /api/pedidos/toma` gives employees the products, the server time, the slots and the stock of each flavour (`/api/productos` and `/api/stock` stay owner-only).

### Implemented

- **V16 (products):** `nombre_corto` (1 to 12 characters; null = the comanda uses the name) and `orden_comanda` (from 1; existing ones by name, active ones first; new ones go last). Create and edit accept the short name; `GET` / `PUT /api/productos/orden-comanda` (every active product once, or 400 and nothing changes). New public port `RecetasProductos.productosDeComanda()` (`ProductoDeComanda`).
- **Cheapest price (catalogo):** `CalculadoraCombos`, a pure function doing exact dynamic programming over how many empanadas of each price list remain: any number of active combos (the same one can repeat), respecting the price lists each admits, plus the rest by unit. Tie-break: lowest total, fewest combos, lowest ids. An order too large for the search is charged by unit and says so (`limiteSuperado`). Public port `PreciosPedidos.precioDe(cantidades, usarCombos)` (`PrecioOptimo`, `ComboAplicado`). `POST /api/catalogo/cotizacion` without a chosen combo now applies the cheapest (`combos`, `limiteSuperado`) and the Cotizar tab shows the combo and the saving.
- **V17 (stock for orders):** `pedido_id` in `movimiento_stock` and three origins: `PEDIDO` (outflow of the empanadas on printing, reason "Pedido N° 37"), `PRODUCCION_PEDIDO` (inflow of the shortfall, which uses the recipe's supplies like "Usar insumos actuales" (use current supplies) but never blocks: the supply stays at 0 with a warning; a flavour without a recipe comes in without supplies, also with a warning) and `CANCELACION_PEDIDO` (returns what the order took). Idempotent per order: the unique index `(pedido_id, tipo_item, item_id, origen)` prevents moving twice. Public port `StockDePedidos` (`descontarPedido`, `devolverPedido`, `saldosDeProductos`); `stock` is no longer a module nobody depends on. Movimientos names the origins "Pedido", "Producción por pedido" and "Cancelación de pedido".
- **V18 / V19 (`pedidos` module):** `pedido_numero_dia` (the number of the day, taken with `INSERT … ON CONFLICT DO UPDATE … RETURNING`: two simultaneous orders never share a number), `pedido` (state, payment and method, pickup or Mostrador, optional name and phone, frozen totals, stock warnings), `pedido_linea` (oven and fried per product, with frozen name, short name and price), `pedido_combo` and `cierre_caja` (expected, counted and difference per method; one close per day). `allowedDependencies = {"shared", "usuarios", "productos", "catalogo", "stock"}`.
- **States:** Tomado → En preparación (when marked printed: stock goes out) → Para retirar → Retirado; Cancelado (returns the stock if it had gone out). En camino (on the way) exists in the model but is not offered. Payment is separate: Sin pagar / Pagado (unpaid / paid), with Mercado Pago or cash, and the charge can be voided.
- **Hours:** opening and closing in the `configuracion` table (`pedidos.apertura`, `pedidos.cierre`, in 15-minute steps; without rows, 19:00–23:00).
- **API `/api/pedidos`:** `GET /toma`, `POST /cotizacion` (does not save), `POST` (creates in Tomado), `GET` (the night), `GET /{id}`, `GET /cola-impresion`, `GET /{id}/comanda`, `POST /{id}/impreso`, `/listo`, `/retirado`, `/cobrar`, `/anular-cobro` and `/cancelar`; owner only: `GET` / `PUT /configuracion` and `GET` / `POST /cierre` (`fecha` optional, today by default). The `POST`s that change something carry `Idempotency-Key`.
- **Tests:** `PedidoTest`, `PedidoHorarioTest` and `CierreCajaTest` (domain), `PedidosApiTest` and `CierreCajaApiTest` (HTTP, with a test clock), `CalculadoraCombosTest`, `StockDePedidosTest` and new cases in `ProductosApiTest`, `ProductoTest`, `CatalogoApiTest` and `StockTest`.
- **Frontend:** group **Atención** before Gestión, with **Tomar pedido** (`/pedidos/nuevo`, artboard 05: 48–56 px buttons, informative stock per flavour, "Cantidad empanadas: N", "Hora:" from the server, Mostrador or the list of slots, the applied combo with "Quitar combo"; it does not print without a time or Mostrador, nor without at least one empanada), **Comandas** (`/pedidos`, cards that refresh every 10 s) and **Cierre de caja** (`/pedidos/cierre`, owner only, with a date picker). In Productos, the field "Nombre corto (comanda)" and the dialog "Orden en la comanda". `schema.d.ts` regenerated.
- **Printed comanda:** two 80 mm copies (local and kitchen, each on its own page so the thermal printer cuts between them) printed with `window.print()` from an area that only exists while printing. With Chrome started with `--kiosk-printing` it goes straight to the default printer, without a dialog.
- **Print queue:** while Tomar pedido or Comandas is open, every ~5 s today's Tomado orders print on their own and are marked printed, one at a time. An order does not print twice in the same session; if the paper came out but the server did not confirm, the mark is retried without reprinting.

### Fixes after the independent review

- **Print queue:** marking printed is retried only when the network or the server (5xx) fails. If the order was no longer printable (409 or 404, for example it was cancelled), retrying stops and a single notice appears: "La comanda N° X salió impresa, pero el pedido ya no estaba para imprimir: …". It never reprints.
- **Cash close:** "Cerrar caja" opens a confirmation (the close is final) with the unpaid orders and expected versus counted; a test pins the current rule (once the cash is closed, an order of that day can be cancelled but not charged). No double period in "La cerró … p. m.".
- **Working hours:** an owner dialog in Comandas (opening and closing every 15 minutes; backend errors are shown as they come).
- **Printed comanda:** a flavour without a short name no longer spills into the H cell (two lines at most, with "…", and smaller type). Tomar pedido warns when the order is too large to search for combos.
- **Files under 300 lines (refactor with no behaviour or API change):** `PedidosService` is split into `ConsultaPedidos` (reading), `ColaImpresionService` (queue, comanda and mark printed) and `PedidosVistas`; `Pedido` into `ValidacionPedido`; `CatalogoService` into `PreciosCatalogoService` (margins, quote and optimal price) and `TarifasDeProductos`; `CalculadoraCombos` into `BusquedaCombos` (the dynamic programming).

### Pending

- **Two counter PCs with the queue open would print the same comanda:** the backend has no "claim" on a queued order. For now, a single PC with Tomar pedido or Comandas open.
- `window.print()` cannot tell whether the dialog was cancelled: without `--kiosk-printing`, cancelling the print still marks the order printed (reprint from Comandas).
- A night that runs past midnight (D1): today the number and tonight's orders belong to the calendar day.
- The bot and orders arriving through WhatsApp will have to ask before going over stock (and, at first, ask for permission to accept the comanda).
- The full design of the working day (P1). For now only opening and closing, from Comandas → "Horario de la jornada" (owner).
- After the close, that day's orders cannot be charged: decide whether to allow reopening the cash or charging outside the close.
- En camino is not used: it is kept for when there is delivery.
- From this delivery: the full browser check (take → print → comandas → ready → charge → picked up → close) and the independent review.

### Owner corrections (L9, L10)

- **Configuración** at the foot of the side menu (owner only, also in the phone menu), with two tabs: **Negocio** (the days the shop opens per week, formerly in Equilibrio, and the working hours, formerly a dialog in Comandas, each with its own Guardar button) and **Costos fijos** (fixed costs; the whole list, now at `/configuracion/costos-fijos`). **Equilibrio** stays in Gestión as its own entry (`/equilibrio`) and shows the days without editing them, with "Cambiar en Configuración". The old addresses `/costos-fijos…` redirect to the new ones.
- **Pedidos** replaces Comandas (same screen, same actions and print queue) and "Tomar pedido" leaves the menu: the **Tomar pedido** button of Pedidos opens the comanda in a large dialog, almost full screen, laid out like artboard 05 ("The space: the side menu squeezes it"); it fits 1366×768 without scrolling with 12 flavours. After printing it stays open and empty for the next one; closing it with something written asks for confirmation.

### Owner corrections (L12, L13, L14)

- **Tomar pedido in two steps** ("so there is less information on screen and it is clearer"): **Paso 1 de 2 · Gustos** (step 1 of 2 · flavours) has the grid (Horno circled and Frita per row, how many there are of each flavour), "Cantidad empanadas: N" with baked and fried, the live total with the combo ("Se aplicó … ahorra $ X", "Por unidad saldría $ Y", "Quitar combo") and **Siguiente** (next), which waits for at least one empanada. **Paso 2 de 2 · Retiro y cliente** (step 2 of 2 · pickup and customer) has "Hora:" from the server, "¿A qué hora retira?" (Mostrador / ahora or the list, required), Nombre and Teléfono (optional), a summary of step 1 (count, total and combo), **Volver** (back; nothing is lost) and **Imprimir comanda**, which waits for the time or Mostrador. After printing it goes back to step 1, empty. Ctrl+P prints only from step 2 and when it can.
- **Flavours no longer run over what is below** ("with 9 flavours they already get out of place"): the grid, in two columns of half the rows each, takes the height left and scrolls on its own when it does not fit, with the Horno / Frita titles pinned on top; the total, the combo and Siguiente stay always visible. Checked at 1366×768 with 4, 9, 12, 16 and 24 flavours.
- **Pickup slots start at opening** ("If it's 12 they show from 12, instead of from opening time"): the first one is the later of the next 15-minute mark and opening (at 12:00 with opening 19:00, the first is 19:00). The backend also refuses a time before opening: 400 "La hora de retiro tiene que ser desde la apertura (19:00)". Mostrador is always valid.
- **Universal symbols without a word beside them** ("when there are universal symbols like the X to close, the settings gear etc. there is no need to write next to them"; "the same goes for logout"): Tomar pedido closes only with the X (no "Cerrar" text button; with something written it still asks); the **Configuración** gear and **Salir** (log out) are icons alone, with an accessible name and tooltip, on the same line as the profile at the foot of the menu ("Dueño ……… ⚙ ⇥"; the gear only for the owner), also in the phone menu. There is no longer a "Configuración" text entry. The phone menu button (☰) is also icon only.

### Owner corrections (L15–L18)

- **Tomar pedido closes on printing** ("after pressing print the tab should close, if it stays open it looks like something failed"): with the comanda printed, the dialog closes and goes back to Pedidos (with the same address parameters), where the notice "Pedido N° X impreso para María (local y cocina)." appears, with the stock warnings if any, until it is dismissed with the X (icon only). If saving or printing fails, the dialog stays open with the error ("Se guardó el pedido N° X, pero no se pudo imprimir: … La comanda sale sola en unos segundos." when it had already been saved).
- **Pedidos is a board** ("the comandas in the orders tab should be more compact"; L18): four columns from left to right, **Tomado** (waiting for the printer), **En preparación**, **Para retirar** and **Retirado**, each with its dot, its name and how many it has; inside, the cards top to bottom by the time they leave. Each column scrolls on its own and the page does not grow: at 1366×768 the four fit side by side; on narrower screens the board scrolls sideways (also with the mouse wheel) and on the phone they stack. Cancelled ones are shown with the **Cancelados** toggle in the header (replaces "Ocultar retirados y cancelados"). On top, three indicators computed from tonight's list: **Abiertos** (open: neither picked up nor cancelled), **Vendido hoy** (sold today: total of those not cancelled) and **Por cobrar** (to charge: the unpaid ones not cancelled).
- **Compact cards:** the pickup time (or MOSTRADOR) large with "#41", name and phone, short lines "3× Carne · horno" (the oven number circled, fried without), the total, the payment pill ("Pagado · MP", "Pagado · Efectivo" or "Por cobrar") and, if stock ran short on printing, a warning icon with the warnings in its tooltip. **A single primary action** that moves it to the next column ("Imprimir" in Tomado, "Para retirar" in En preparación, "Retirado" in Para retirar) and, as icons with an accessible name and tooltip, Cobrar (or Anular cobro), Reimprimir and Cancelar. Every button is at least 44 px.
- **First Para retirar, then Retirado** (L16, L17): the button that moves to Para retirar is called **"Para retirar"** (the word "Listo" no longer appears on screen) and a card in preparation does not offer Retirado. The backend refuses Retirado from En preparación with 409 "Primero pasá el pedido N° X a Para retirar" (before it was accepted, decision L6 #1). `PedidoTest`, `PedidosApiTest` and `CierreCajaApiTest` now go through Para retirar before Retirado.

---

## 2026-11-20 — Fixed costs and break-even point

For the owner: a **Costos fijos** (fixed costs) section in Gestión gathers what the shop pays whether it sells or not (electricity, gas, rent, salaries…). Each expense is entered as it comes (weekly, fortnightly, monthly, bimonthly or yearly) and the system converts it to per week and per month, with totals per category. When an amount changes, the previous one stays in the history with its date. The **Equilibrio** tab says how many dozens must be sold per day and per week not to lose money, as a range from the flavour that leaves the most to the one that leaves the least, depending on the days the shop opens.

### Decisions

- **Each expense with its frequency** ("Each expense with its frequency"): "You enter the amount as it comes (weekly, fortnightly, monthly, bimonthly) and the system converts it to week and month."
- **Salaries as one fixed cost per employee** ("One fixed cost per employee"): category Sueldos (salaries), one line per person with their amount and frequency. The full employee record is left for later.
- **Current amount + history:** "When you change it, the previous one stays with its date: later you can see how each expense went up."
- **Break-even together with the fixed costs:** "Fixed costs + catalog margin → how many empanadas per week and per day not to lose."
- **Break-even as a range, like the combos:** "Between 1,800 and 2,100 per week": from the flavour that leaves the most to the one that leaves the least. With sales it will be computed with the real mix.
- **Configurable open days, in dozens per day:** "Configurable but rather than empanadas per day, dozens per day." Dozens per week and per day are shown (÷ open days).
- **Agent defaults, to confirm in the review:**
  - D1: frequencies SEMANAL, QUINCENAL, MENSUAL, BIMESTRAL and ANUAL, normalised with 52 weeks and 12 months per year. QUINCENAL is 24 payments per year. Totals are carried as exact cents per year: weekly = yearly ÷ 52, monthly = yearly ÷ 12, rounded once (HALF_EVEN).
  - D2: categories SERVICIOS, ALQUILER, SUELDOS, MANTENIMIENTO, PUBLICIDAD, IMPUESTOS and OTROS; concept unique case-insensitively; soft delete (`activo`), inactive ones do not count.
  - D3: the history is immutable rows (amount, valid from). Changing the amount adds a row, dated today by default (another date can be chosen, never a future one); the current amount is the latest with a date ≤ today. A date already entered is 409; a mistake is corrected by adding another row. A date earlier than the current amount's is allowed (late correction): it stays in the history but does not replace the current one.
  - D4: weekly break-even = fixed costs per week ÷ contribution margin per empanada, rounded up to whole empanadas. The product that leaves the most gives the minimum and the one that leaves the least the maximum (tie: the first by name). Dozens per week and per day come from the whole empanadas (one rounding, 1 decimal). Without a complete cost or without a price, the product is left out and named; with a margin ≤ 0 the maximum is "no se cubre" (not covered) and it is named. Without fixed costs, both ends are 0. It uses the catalog margins through a new public port.
  - D5: open days are stored in the `configuracion` table (key `finanzas.dias_abiertos`, from 1 to 7; 6 if not set).

### Implemented

- V15: `costo_fijo` (concept unique by `lower(concepto)`, category, frequency, `activo`, `version`) and `costo_fijo_monto` (amount in cents > 0, `vigente_desde`, unique per cost and date).
- Module `finanzas` (`allowedDependencies = {"shared", "catalogo"}`; owner only, never exposed to the WhatsApp assistant): `Frecuencia`, `TotalFijo`, `CostoFijo` / `CostoFijoMonto`, `CalculadoraEquilibrio` (pure function), `FinanzasService` and `FinanzasController`.
- Public API of `catalogo`: `MargenesProductos.margenesPorUnidad()` with `MargenUnidad` (price, cost and margin of one empanada of each active product; the same numbers as the margins screen).
- API: `GET` / `POST /api/finanzas/costos-fijos` (`estado=ACTIVOS` by default), `GET` / `PUT /api/finanzas/costos-fijos/{id}` (with `version`), `POST /api/finanzas/costos-fijos/{id}/montos`, `POST /api/finanzas/costos-fijos/{id}/desactivar` and `/reactivar`, `GET /api/finanzas/resumen` (per week and per month, in total and per category), `GET` / `PUT /api/finanzas/configuracion` (`diasAbiertos`) and `GET /api/finanzas/equilibrio` (`semanalFijos`, `diasAbiertos`, optional `minimo` and `maximo`, `sinMargen`, `noCubren`; each end with product, margin per unit, empanadas and dozens per week and per day).
- Tests: `FrecuenciaTest`, `CostoFijoTest` and `CalculadoraEquilibrioTest` (domain) and `FinanzasApiTest` (10 cases over HTTP). The full suite: 335 tests green.
- Frontend: **Costos fijos** in the Gestión group (between Catálogo and Insumos), with sub-tabs **Costos fijos** (`/costos-fijos`: totals per week, per month and per category; create, edit, change of amount with date, history, deactivate and reactivate; the form previews the amount per week and per month) and **Equilibrio** (`/costos-fijos/equilibrio`: the range in dozens per day and per week, the selector of days the shop opens and the flavours that are left out or do not cover). `schema.d.ts` regenerated.

### Pending

- The real break-even, with the mix of what sells, comes with orders.
- The employee record: for now each salary is a fixed cost in the Sueldos category.
- The form's per-week and per-month preview can differ by ~1 peso from the total the backend computes (it rounds differently).
- Margin per channel and the dashboard come next.

---

## 2026-11-19 — Catalog with prices (price lists, combos and margins)

For the owner: a **Catálogo** section in Gestión says what each empanada sells for and how much it leaves over its cost. Each empanada has a price list, a "tarifa" (Común unless another one is assigned, for example Lomo); the tarifa sets the unit price, and the dozen and half dozen follow. Offers are built as combos ("2 and a half dozen with lomo for so much"). A **Cotizar** (quote) tab lets you try how much an order costs, by unit or with a combo, without saving anything.

### Decisions

- **Tarifas, with Común by default** ("let's go with price lists"). "The only ones with a different price are the lomo ones", and a category exclusive to lomo "would be weird": there is a **Común** (regular) tarifa for most empanadas and custom tarifas with their own price. Común is created with the database (V14) **without a price**, because real prices do not go into the repository; the owner sets it from the screen. It cannot be deactivated or renamed. Every product uses Común unless another is assigned, when creating it or later.
- **A single price per tarifa: the unit.** "The basic dozen will be the unit price times 12, the same with the half dozen": the dozen (× 12) and the half dozen (× 6) are shown computed. Changing the price of the dozen or the half was discarded: a cheaper dozen is a combo ("Always a combo").
- **Everything is an assortment.** "Internally they are all assortments (the maths)": outside combos, any set of empanadas costs Σ quantity × unit price of each product's tarifa (3 lomo + 9 regular = 3 × Lomo + 9 × Común). Discounts exist only as combos.
- **Combos the owner builds:** name, number of empanadas, fixed price and the tarifas it admits (at least one): "with lomo" = Común + Lomo, "without lomo" = Común. A combo can be deactivated and reactivated.
- **Contribution margin, not net profit.** The margin is price − the empanada's supply cost; fixed costs are spread according to what sells, so the real profit comes from sales and fixed costs (next features). Per product: unit, half dozen and dozen; "Incompleto" (incomplete) or "Sin receta" (no recipe) when the cost cannot be stated, never a number over a partial cost. Per combo, before knowing the flavours: **a range from the worst to the best case** (all admitted flavours the most expensive to make → all the cheapest); "Incompleto" if any admitted product has no complete cost.
- **Out of scope:** products that are not empanadas ("not in scope for now"), availability and sold out ("Leave it for orders"), menu categories, aliases, price history and orders. The `presentacion` that `docs/architecture.md` sketched (and the "presentation" of the products entry) was not used: price lists and combos replace it.
- **Agent defaults, to confirm in the review:**
  - D1: prices in cents (`bigint`, > 0); names of tarifas and combos unique case-insensitively; the catalog is owner-only (`/api/catalogo/**`); commands use the existing idempotency (`Idempotency-Key`) and optimistic locking (`version`).
  - D2: the product → tarifa assignment lives in `catalogo` (no row = Común) and `productos` knows nothing about prices. A tarifa in use (by a product or an active combo) cannot be deactivated: 409 saying how many use it.
  - D5: the Cotizar tab, to try the rules before orders exist.

### Implemented

- V14: `tarifa` (unit price null only on Común; at most one Común and always active), `producto_tarifa` (only products that do not use Común; no foreign key to `producto`, as between modules), `combo` and `combo_tarifa`.
- Module `catalogo` (`allowedDependencies = {"shared", "productos"}`; nobody depends on it): `Tarifa`, `AsignacionTarifa`, `Combo`, `CalculadoraPrecios` (pure function), `MargenFormatos`, `RangoMargen`, `CatalogoService` and `CatalogoController`.
- Public API of `productos` extended: `RecetasProductos.costosDe(ids)` and `activosConCosto()` with `CostoProducto`; `EstadoCosto` moves to the public package.
- API: `GET` / `POST /api/catalogo/tarifas`, `PUT /api/catalogo/tarifas/{id}` (name, unit price, `version`), `POST /api/catalogo/tarifas/{id}/desactivar` and `/reactivar`; `GET` / `PUT /api/catalogo/productos/{id}/tarifa`; `GET` / `POST /api/catalogo/combos`, `PUT /api/catalogo/combos/{id}` (with `version`), `POST /api/catalogo/combos/{id}/desactivar` and `/reactivar`; `GET /api/catalogo/margenes`; `POST /api/catalogo/cotizacion` (optional combo and product-quantity lines → total, total without combo and the per-line detail). With a combo, the quantity has to match and each empanada has to belong to a tarifa the combo admits (400 saying which).
- Tests: `TarifaTest` and `CalculadoraPreciosTest` (domain) and `CatalogoApiTest` over HTTP.
- Frontend: **Catálogo** in the Gestión group, with sub-tabs **Márgenes** (`/catalogo`, with the shortcut to change each empanada's tarifa and the notice when Común has no price yet), **Tarifas**, **Combos** and **Cotizar**. Tarifa selector when creating and editing a product (Común by default). `schema.d.ts` regenerated.

### Pending

- Deactivating a tarifa at the same time it is assigned to a product is not blocked: the two operations can cross and leave a product with an inactive tarifa.
- The real margin from sales comes with orders ("there will be a sales record with the quantity per product").
- Fixed costs and the break-even point come next.

---

## 2026-11-05 — Stock of supplies and empanadas (ledger of movements)

For the owner: each supply and each empanada shows how much there is. Purchases add stock on their own; from the list you record an outflow ("I used X of cheese") and, by editing the supply or the product, you correct the counted number. When loading empanadas made, the "Usar insumos actuales" (use current supplies) checkbox subtracts what the recipe uses. Insumos and Productos gain a **Movimientos** (movements) sub-tab with every inflow, outflow and adjustment, its origin and who made it.

### Decisions

- **A single ledger for supplies and empanadas.** On screen they look separate, but inside they work the same: a `stock` module with a generic ledger (item type `INSUMO` / `PRODUCTO`). Every change is an immutable movement (`INGRESO`, `EGRESO`, `AJUSTE`, with signed quantity, resulting balance, origin, reason, date and user); the balance is a cache rebuilt by summing the movements. Movements are never edited or deleted: a mistake is fixed with another movement.
- **Purchases move stock with synchronous events, in the same transaction.** `abastecimiento` publishes `CompraRegistrada`, `CompraAnulada` and `CompraCorregida`, and `stock` listens with a plain `@EventListener` (not `@ApplicationModuleListener`): if stock fails, the purchase rolls back. A purchase without its stock inflow would be a lying ledger. Registering is one `INGRESO` per line (origin `CO-n`); voiding, the reverse movements. Editing a purchase without changes publishes nothing.
- **Correcting a purchase is ONE net movement per supply** (new quantity − previous), not "undo and load again". The owner's case: "if they correct a purchase and say that instead of 5 they bought 7, exactly two are added". With the floor at zero, undo-and-redo loses what was already used: with 1 g in stock, −5 → 0 and +7 leaves 7 instead of 3.
- **Floor at zero only when voiding or correcting a purchase.** What was bought may already have been used; assuming it was not "is very irresponsible" (owner), so what is there is subtracted and the balance does not go below 0. The movement stores what was really subtracted and what was asked (`solicitada`), so the sum of the movements still gives the balance.
- **The manual outflow and the checkbox block instead of cutting at zero.** If stock is not enough, a warning says so (what is missing, how much there is and how much was asked) and nothing is saved. With the checkbox, a single warning lists every missing supply and suggests unchecking "Usar insumos actuales": if the owner wants to load them anyway, they uncheck it and the empanadas come in without touching supplies.
- **An adjustment is made by editing the number.** Edit → change the stock → the system computes the difference and records it as `AJUSTE` (it can go up or down). The form also sends the balance the user saw; if it changed while editing, 409 with the current value, instead of overwriting a movement they did not see.
- **Without a recipe, no stock is added to a product** (neither inflow nor upward adjustment): 409 "No se puede agregar stock a un producto sin receta". In the list, "Ingresar stock" stays disabled and explains why.
- **A supply's unit does not change once it has stock movements** (decided by the owner): stock is stored in the base unit, so 5000 g would become 5000 u without anyone noticing. 409 "No se puede cambiar la unidad de un insumo que ya tiene movimientos de stock. Creá un insumo nuevo y desactivá este." Abastecimiento asks through its own port (`MovimientosDeInsumos`), implemented by stock, so as not to create a cycle between modules.
- **Empanadas are counted whole:** a quantity with decimals is 400. With the checkbox, each supply goes down by `recipe quantity × N / yield` (4 decimals), and each outflow is linked to the empanadas' inflow (`lote_id`, reason "N × product").
- **Everything starts at 0 and the first count is an adjustment.** The system is not in production and has no purchases: there is no data migration.
- **`/api/stock/**` is owner-only**, like supplies, purchases and products.
- **Out of scope:** availability for sale, "cantidad previsible" (expected quantity), voiding an empanada inflow, and prices.
- **Note on earlier entries:** "No stock at this stage" (R1, supplies and purchases) and "Stock is not shown until the backend models it" (redesign v2) no longer describe the system: stock exists since this entry, as a ledger of movements and before R4. Those entries are left as they were, because they record what was decided at the time.

### Implemented

- V10 (`saldo_stock`, `movimiento_stock`), without foreign keys to tables of other modules and with `CHECK (saldo >= 0)` as the last net. Module `stock` (depends on `shared`, `usuarios`, `abastecimiento` and `productos`; nobody depends on it): `Saldo`, `Movimiento`, `StockService`, `ComprasEnStock` (the listener) and `StockController`. Balance locking with `PESSIMISTIC_WRITE`, always products before supplies and by ascending id.
- New public APIs: `CantidadInsumo` and the three purchase events in `abastecimiento` (`anularCompra` now receives who voids), `RecetasProductos` / `ProductoConReceta` in `productos` and `NombresUsuarios` in `usuarios`.
- API: `GET /api/stock/saldos`, `GET /api/stock/movimientos` (paged, newest first), `POST /api/stock/insumos/{id}/egresos`, `PUT /api/stock/insumos/{id}`, `POST /api/stock/productos/{id}/ingresos`, `POST /api/stock/productos/{id}/egresos`, `PUT /api/stock/productos/{id}`.
- Tests: `SaldoTest` (domain, today `StockTest`) and `StockApiTest` over HTTP.
- Frontend: stock column in Insumos and Productos; actions Egresar (outflow; supplies and products) and Ingresar stock (inflow; products, with the checkbox); the stock field in the edit dialogs makes the adjustment; "Movimientos" sub-tabs (`/insumos/movimientos`, `/productos/movimientos`) with `SubPestanias` and the shared table `MovimientosStock`. New icons for inflow and outflow. `schema.d.ts` regenerated.
- **Tooltip overflowing on the phone:** it used `whitespace-nowrap`, so a long hint (the incomplete-cost notice) pushed the page sideways at 390 px even while invisible. It now has a maximum width and wraps over several lines. Found by the browser check.

### Fixes after the owner's first review

- **An adjustment is an origin, not a type** (owner: "what is its role in the type? confusing?"). The type says what happened to the stock (`INGRESO` / `EGRESO`) and the origin why: an upward adjustment is an inflow with origin Ajuste, a downward one an outflow. V11 converts existing adjustments by their sign and leaves the `CHECK` at `INGRESO` / `EGRESO` (V10 stays the same).
- **Unsigned quantities in the movements table:** "it says it was an outflow and the quantity says −200". The type already gives the direction; so does the trace of the zero floor ("se pidió 5 kg", 5 kg were asked). Inside, the quantity keeps its sign, so the sum gives the balance.
- **Shorter origins:** "Manual" for inflows and outflows by hand, "Producción" (production) also for the supplies a batch used (with "N × product" below).
- **Sort arrows in Movimientos:** Origen, Cantidad, Saldo, Fecha and Tipo sort in the database (`orden=<field>,<asc|desc>`, allow-list; unknown = 400; tie-break by id). Quantity sorts by size, because it is shown without a sign, and origin by what the table says. Ítem and Usuario do not sort: they are names from other modules. New **Origen** filter (`origen=`).
- **Insumos without a Unidad column:** the stock already says "58 kg"; the unit moves to **Ver detalles** (`/insumos/:id`), with the stock, the cost and its last update, and the status.
- **"Costo unitario"** instead of "Costo por unidad" (both mean unit cost; list and detail of products).
- **"Nuevo movimiento" (new movement) in each Movimientos sub-tab**, with several items at once in a single transaction ("in case you don't want to go one by one"): one operation for the whole list (Ingreso / Egreso / Ajuste, decided by the owner), and per line the item, the quantity (in an adjustment, what was counted), the reason and, for empanadas coming in, "Usar insumos actuales". API `POST /api/stock/insumos/movimientos` and `POST /api/stock/productos/movimientos` (1 to 100 lines, each with its `operacion`): all or nothing, every balance is locked before applying (products and then supplies, by id), the lines apply in order (a line sees what the previous one left: two batches with the checkbox share supplies), the same item twice is 400 and the error names the line ("Línea 2: …"). The per-row actions remain.
- **Manual inflow of supplies** (`POST /api/stock/insumos/{id}/ingresos`, origin Manual, optional reason) and **optional reason on the empanada inflow**, stored in the empanadas' movement with or without the checkbox (the supplies used still say "N × product").

### Class-by-class review (backend)

Proposals approved one by one by the owner. Nothing changes on screen for the owner, except that asking for the stock of several items always returns one per item.

- **V12, the database also guards the ledger** (V10 and V11 stay the same): foreign key `movimiento_stock (tipo_item, item_id)` → `saldo_stock`, a sign `CHECK` (`INGRESO` positive, `EGRESO` negative or 0 when the floor cut), a `CHECK` of valid origins, a partial unique index `(compra_id, item_id, origen)` so a purchase does not count twice, and the balance's `version` column.
- **Stock builds its own movements:** `Saldo` is renamed `Stock` (the table is still `saldo_stock`) and is the aggregate: `ingresar` / `egresar` / `egresarHastaCero` / `ajustar` receive a context (origin, sealed reference `DeCompra` / `DeLote` / `Ninguna`, reason, user, instant) and return the `Movimiento`; the type comes from the sign. The 11-parameter `@Builder` is gone. `egresar` throws `StockInsuficiente` (item, available, asked) instead of `alcanza()` + `egresar()`. More than 4 decimals is refused. `Movimiento` embeds `ItemStock`. `@Version` on the stock.
- **`StockService` (561 lines) split** following the owner's rule ("the maximum is normally 200/300"): `ComandosStock`, `Produccion`, `ComprasEnStock`, `ConsultasStock`, `BloqueoDeStock` (owner of the locking order) and `MensajesStock` (every text, built from the exceptions' data). Locks, order and all-or-nothing unchanged.
- **"Línea N:" is decided by the web layer:** the index of the failed line travels in `ErrorEnLinea`; the list endpoints show it and the single-item ones do not. The `boolean numeradas` disappears. The texts do not change.
- **`@CantidadStock`** (`shared/validation`): `@NotNull` + `@PositiveOrZero` + `@Digits(14, 4)` with the same messages, overridable per field; the fields stay required in the OpenAPI contract.
- **`GET /api/stock/saldos?ids=`** returns exactly one element per id asked (0 if it has no row); without `ids`, same as before.
- **Purchases keep moving stock synchronously, on purpose;** `docs/architecture.md` (§6.3.3) writes down when to switch to `@ApplicationModuleListener` (a second consumer, such as finances, or the owner's bot).
- Tests: `StockTest` replaces `SaldoTest` (returned movements, `StockInsuficiente`, scale, adjustment without change); `StockApiTest` checks after every scenario that the sum of each item's movements equals its balance.

### Idempotent commands

"If a person presses the save-purchase button 15 times, a single purchase should still be sent" (owner). Nothing changes on screen for the owner: pressing Guardar several times, or retrying after an outage, saves once.

- **`Idempotency-Key` required** (UUID) on everything that creates or moves something: registering, correcting and voiding purchases; creating, deactivating and reactivating supplies and products; every `POST` of `/api/stock` (single item and list) and the adjustments `PUT /api/stock/insumos/{id}` and `PUT /api/stock/productos/{id}`. Without the header or with something that is not a UUID: 400.
- **One mechanism for all** (`shared/idempotencia`): `@Idempotente` on the controller; the key is stored in the same transaction as the operation (V13, table `idempotencia`). Same key = same response (the same 201 with the same JSON, or the same 204) without running again, also when both arrive at once; an error does not store the key and the retry runs; the same key for another request is 422 "La clave de idempotencia ya se usó para otro pedido". Keys last 24 h and a daily task deletes the expired ones.
- **Frontend:** each submission carries its key, which is reused if the same submission repeats unchanged and renewed when the form changes or after saving. The OpenAPI contract declares the header and `schema.d.ts` was regenerated.
- Tests: `IdempotenciaApiTest` (repeated, simultaneous, other body or other endpoint, no key, other key, error and retry, void, stock list, adjustment, 24 h, cleanup, contract); existing tests send a new key per request.

### A supply's unit, greyed out when it can no longer change

"Can't you make it so that if it already has movements the frontend greys it out, like it can't be changed?" (owner).

- **`unidadEditable` in `GET /api/insumos` and in the response of `PUT /api/insumos/{id}`:** `true` only if the supply has no purchase (valid or voided) and no stock movement, that is, when the backend would accept changing the unit. It is computed for the whole list with two queries (`CompraRepository.insumosConItems` and `MovimientosDeInsumos.conMovimientos`, implemented by stock), with no query per supply. The rule that decides is still the one in `updateInsumo` (with the supply locked); this is only the hint for the screen.
- **"Editar insumo":** it used to guess with `costoActualizadoEn` and did not see voided purchases or adjustments. Now, without `unidadEditable`, "Se mide en" (measured in) is disabled (grey) and below it says "No se puede cambiar: este insumo ya tiene compras o movimientos de stock. Si la unidad está mal, creá un insumo nuevo y desactivá este."
- **Unit and stock together:** if the unit can still change and both change, the supply is saved first (name and unit) and then the adjustment, counted in the new unit; the other way round, the adjustment would give the supply a movement and the backend would refuse the unit. The notice "Para cambiar la unidad, dejá el stock como está…" disappears. Without a unit change, the adjustment still goes first.
- **`InsumosPage` (470 lines) and `ProductosPage` (444) split** following the owner's rule: the page, the desktop table, the phone list, the per-row actions, the shared cells and (in supplies) the filter panel, each file under 300 lines. Nothing changes on screen.

---

## 2026-11-04 — Sorting by column (purchases, products, supplies)

### Decisions

- **One click on the header sorts:** the first from highest to lowest, the next from lowest to highest, and so on. One column at a time. The order lives in the URL like the filters (`?orden=fecha-desc`) and goes back to page 1.
- **Purchases and products sort in the database** (they are paged): `orden=<field>,<asc|desc>` against an allow-list; an unknown field or direction is 400. Without `orden`, the usual order. Stable tie-break (purchases by code and id, products by id); purchases without a supplier go last in both directions.
- **Products sort only by name:** the cost is computed when each page is read, so the whole list cannot be sorted by it (`orden=costo,…` is 400); nor by the number of ingredients.
- **Supplies sort in the browser:** the list is not paged on purpose and is already whole in the client. Supplies without cost or without purchases go last in both directions.
- **On the phone** there are no headers: the Filtros panel offers the same orders in "Ordenar por" (sort by).

### Implemented

- Backend: `OrdenCompra` and `OrdenProducto` (in `application/query`) parse the parameter and build the `Sort`; the `search` queries no longer carry a fixed `order by`. `GET /api/compras?orden=` and `GET /api/productos?orden=` documented in OpenAPI.
- HTTP tests: each purchases field in both directions, tie-break, combined with a filter and with page 2, invalid order 400; products by name in both directions, `costo` 400.
- Frontend: `CabeceraOrdenable` (a button inside the header, `aria-sort`, arrow on the active column, double chevron on the others), `OrdenarPor` (the phone select), `useOrdenUrl` and `shared/lib/orden.ts`; used in Compras, Productos and Insumos. New icon `IconoOrdenable`. `schema.d.ts` regenerated.

---

## 2026-11-04 — Menu: the Gestión group

- **Icons at the requested size:** the base component applied `size-6` (24 px) on top of the size passed in, and `cn()` does not replace classes, so CSS order decided and 24 px won. Now the default size is only used when no other is asked for. Checked on Inicio, Insumos, Compras and Productos: 43 icons at their size (14, 16, 18 and 28 px).
- In right-aligned columns, the sort arrow always goes to the right of the title, hanging in the gap between columns: that way the title ends where the values end. Compras shows only the number of items (the column already says "Ítems"). Productos no longer shows the number of ingredients.
- **Columns ordered the same way in every table:** code and name on the left; the rest packed to the right and right-aligned, from the edge inwards: actions, status, dates, amounts and other data. Compras becomes Código · Proveedor · Ítems · Total · Fecha · Estado · Acciones; a purchase's detail shows the unit cost before the item cost, like the recipe. In supplies, "Costo actual" becomes "Costo" and "Actualizado" becomes "Última actualización".
- The "CE" square is replaced by the favicon drawing (component `Logo`), as a placeholder until the real logo exists. The subtitle "Gestión del local" was removed from the sidebar: it repeated the group below.
- "Abastecimiento" (supply) and "Cocina" (kitchen) merge into **Gestión** (management: Productos, Insumos, Compras): for the owner it is one task, knowing how much what they make costs. Menu groups follow how the user thinks, not the backend modules (`abastecimiento` and `productos` do not change). Orders, comandas and WhatsApp will have their own group.

---

## 2026-11-04 — Products (empanadas) with recipe and direct cost

### Decisions

- **The product is the empanada.** The unit, the dozen or the promo are ways of selling it and go in the catalog under another name (presentation or combo). The mixed dozen mixes products and is modelled separately.
- **Module `productos`** (not `recetas`): the recipe is part of the `Producto` aggregate, in its own tables (`receta` one-to-one with a shared PK, `receta_ingrediente`). A product can have no recipe.
- **Gross quantities, no waste factor:** you enter what comes out of the bag (one wrapper, 100 g of cheese, five prunes); the waste is already inside. What gets burnt is a stock outflow (another module, later).
- **Cost at read time, never stored:** Σ(quantity × current unit cost) / yield, rounded once to cents. If any supply was never bought, the cost is **incomplete** and no lying number is shown. It is the cost of direct supplies (fat, electricity and gas are indirect expenses, separate).
- **Public API of `abastecimiento`** (`CostosInsumos`, `CostoInsumo`, `UnidadBase` moved to the root package), with a batch query. No events yet: they appear when there is something to react to.
- **Deactivated supply:** a recipe cannot include it (409); if it is deactivated later, the detail flags it. Whether deactivating a supply used by a recipe should be prevented was left pending.

### Implemented

- V9 (`producto`, `receta`, `receta_ingrediente`). `Producto`, `Receta`, `IngredienteReceta`, `CostoReceta` (pure function), `ProductosService`, `ProductoController`.
- API: `GET /api/productos` (paged, `texto`, `estado`), `GET /{id}`, `POST`, `PUT /{id}` (rename), `POST /{id}/desactivar|reactivar`, `PUT /{id}/receta` (creates or replaces), `DELETE /{id}/receta?version=`. Owner only.
- Tests: `CostoRecetaTest`, `ProductoTest` and `ProductosApiTest` over HTTP.
- Frontend: **Productos** entry (Cocina group) with a paged list (search and status in the URL), a "Costo por unidad" column (amount, "Incompleto" with the reason, or "Sin receta"), actions with icons (view, edit name, deactivate/reactivate). Product details as a dialog over the list (`/productos/:id`): the recipe (ingredient, quantity, unit cost, subtotal, inactive ingredient flagged) and the cost per unit; from there the recipe editor opens (`/productos/:id/receta`): yield, ingredients in the supply's base unit, no repeated supplies; saving without changes sends nothing. Creating a product opens its details to load its recipe. Product queries do not use the 30 s cache: the cost depends on purchases registered on another screen.
- `Insignia` gains the `aviso` tone; new icon `IconoProductos`.

---

## 2026-11-04 — Redesign v3: bordo and pastel, more compact and truly mobile-first

### Decisions

- **Bordo and pastel palette**, at the user's request: sidebar and primary buttons in bordo (`#541203` and derivatives), background in a light tone of `#F0D2A8`, cream panels. It is the sober version of the red and yellow of "La Casa de las Empanadas". Every text pair computed at contrast ≥ 4.5:1.
- **More compact**: 14px text from 640px, rows of ~45px, 36px buttons. On the phone controls stay at 44px (the minimum for a finger) and what shrinks is the margins. Form fields stay at 16px at every width so the tablet does not zoom.
- **Editar and Anular as icons**, like the eye, with an accessible name and tooltip; Anular keeps its danger colour and its confirmation. In dialogs buttons keep their words.
- **Truly mobile-first**: on the phone each purchase is a two-line row (No. and date with the total on the right; supplier, items and status below) instead of a stack of "label: value". The same in supplies.
- **"I can't add or remove items"**: it was reproduced and adding/removing worked; the buttons were disabled on purpose (every supply already used, or a single item left) without saying why. Now they explain it.
- **The shop's name** appears in the sidebar, the login, the tab title and the favicon.

### Implemented

- New tokens in `index.css`; buttons, fields, tables, dialogs, KPIs, paginator and tooltip adjusted to the new density; `ListaMovil` for the phone rows; a row-actions icon; hints in the items form.
- The design system and product docs (today [design-system.md](design-system.md) and [product.md](product.md)) and the design tool's token file (since removed) updated.
- Check in Chromium at 1440, 768 and 390 px: the eye opens the detail, Anular asks for confirmation, the phone menu opens, no horizontal overflow and no API errors.

---

## 2026-11-03 — Purchases paged in the database, separate detail and example metrics

### Decisions

- **The database does the paging.** Filter, order and page go into the SQL; only the 20 rows of the page reach Java. The list does not load items: the total is stored and the item count comes from a `COUNT`.
- **Two read DTOs:** `CompraResumen` (list) and `CompraDetalle` ("Ver detalles" popup, with items and the unit cost of that purchase). Items are requested only when the detail opens.
- **"Anuladas" (voided) are only those voided on purpose**: the old versions of an edit never show (`NOT EXISTS`).
- **Page cap: 20 by default and 100 at most.** A URL anyone can type must not be able to ask for a million rows.
- **Fail fast:** an unknown status or a badly written date gives 400, instead of being ignored and showing wrong data without anyone noticing.
- **Search escapes wildcards:** searching "50%" finds "50%" and not "500".
- **Example metrics with a visible label.** The cards and the chart need a metrics endpoint that does not exist yet; meanwhile they show fixed figures with the mark "Datos de ejemplo" (example data). "Últimas compras" (latest purchases) and "Insumos sin costo" (supplies without cost) already use real data.
- **The eye for "Ver detalles"**, at the owner's request: an icon with an accessible name and tooltip. Editar and Anular keep their words.
- **Strict contract at the source:** `@NotNull` was added to the read records instead of patching the optional types in the frontend.

### Implemented

- Backend: `CompraRepository.search`, `PatronBusqueda`, `Pagina<T>`, `FiltrosCompra`/`EstadoCompra`, `listCompras`/`getCompra`, paged `GET /api/compras` and `GET /api/compras/{id}`; create and edit return `CompraDetalle`. `CompraResponse` and the full listing were deleted. 94 tests green.
- Frontend: filters and page sent to the API and kept in the URL, paginator, detail popup by route (`/compras/:id`), edit loads the detail, eye button with tooltip, `datosDeEjemplo.ts` as the only place for example figures.
- Check in Chromium at 1440, 768 and 390 px with 24 purchases: the eye opens the detail, Esc goes back to the list, "Siguiente" goes to page 2 ("Mostrando 21–24 de 24"), no horizontal overflow and no API errors. Fixed while looking: the duplicated number in the detail and the total under the buttons on the phone.

---

## 2026-11-03 — Review of the supply backend (class by class)

### Decisions

- **Naming:** technical verbs in English and domain concepts in Spanish (`updateCosto`, `addItem`, `nextCodigo`; `anular`, `reemplazoDe`).
- **Invariants in the entity, rules with context in the service.** "The name cannot be left empty" and "the total is the sum of the items" are guaranteed by the object; "there is no other supply with that name" or "it is not deactivated if a recipe uses it" are decided by the service.
- **A purchase's total is stored** (`total_centavos`) instead of recomputed on every read: the purchase is immutable, so it cannot go out of sync, and lists no longer need to load items. `addItem` maintains it, so nobody has to remember to compute it.
- **Business code separate from the id.** People see `codigo`; the `id` is technical. An edit creates a new record that **inherits the code**, so for the user it is the same purchase. It comes from its own sequence and is unique only among current ones (partial unique index). It was also a requirement for paging: the frontend can no longer rebuild the chain of edits if the old version is not in the page.
- **List and detail separate.** `CompraResumen` for the paged list (no items) and `CompraDetalle` for "Ver detalles". Services return read records, not entities.
- **Packages `application/command` and `application/query`**, grouped by role instead of a `dto/` folder.
- **Persistence without ports (ADR 13):** ports and the domain/entity split were evaluated; for the database they do not pay for themselves in this project. External services do go behind ports.

### Implemented

- `V7__compra_total.sql` (`bigint` column, backfill from the items, `NOT NULL` and `CHECK`) and `V8__compra_codigo.sql` (sequence, backfill of edit chains with a recursive CTE, `NOT NULL`, partial unique index). V8 was tested by hand against Postgres 18 with chains of several edits.
- `Compra.nueva(...)` and `Compra.reemplazoDe(...)` instead of the constructor plus `reemplazarA()`; `CompraRepository.nextCodigo()`; the API exposes `codigo` and the frontend shows it instead of the id.
- `CompraTest` (domain) and HTTP tests for consecutive codes and that editing keeps the code and does not use up a number. 70 tests green.
- Lesson: when renaming or deleting a migration you must run `mvn clean`; otherwise the old copy in `target/` makes Flyway find two with the same version.

---

## 2026-11-03 — Redesign v2: ERP-style panel

### Decisions

- **The panel follows the user's visual reference (a classic ERP)** instead of the "comanda pad": a grouped dark-blue sidebar, breadcrumbs, indicator cards, tables and the Inter font. The reference the user chooses overrides the previous direction.
- **Smaller type, at the user's request:** a 15px base, nothing below 13px and 16px in form fields (so the phone does not zoom). Before, the minimum was 16px with the owner in mind; it has to be validated with the owner.
- **Create and edit in popups**, opened by route (`/compras/nueva`, `/compras/:id/editar`, `/insumos/nuevo`), so the browser's back button closes them and a link goes straight to the form.
- **Editing is invisible to the user:** the edited purchase keeps the number of its first version (`reemplazaA` is followed to the root) and replaced versions do not appear in any list, indicator or chart. The full history stays in the database.
- **Voided purchases are only seen by filtering by status.**
- **Client-side filters, kept in the URL.** Enough for the current volume; if it grows, they move to the backend.
- **Indicators and chart only with real data**, computed from what the API already returns. Stock is not shown until the backend models it.
- **"Ítems" instead of "renglones del ticket"** (ticket lines).

### Implemented

- New shared components: `Dialog` (native `<dialog>`, trapped focus, Esc and confirmation if there are unsaved changes), `Filtros` + `useFiltrosUrl`, `Tabla` (rows stacked on the phone), `Kpi`, `Insignia`.
- Compras: table with expandable rows, month indicators, filters by text, dates and status. Insumos: table, indicators and filters by text, unit and cost. Inicio: dashboard with spend per month (SVG with an accessible table) and latest purchases.
- The design system doc (today [design-system.md](design-system.md)) and the design tool's files (token file and surface brief, since removed) rewritten for this style; the product doc (today [product.md](product.md)) updated with the new sizes.
- Check: real screenshots at 1440, 768 and 390 px in two rounds (fixed the stacked cards on the phone, the cost label split over two lines and the duplicated "Limpiar filtros"); no horizontal overflow; lint and build green.
- Pending: the browser's back button closes the popup without asking if there are unsaved changes (requires migrating to `createBrowserRouter`).

---

## 2026-11-04 — Code CO-12, editable supplies and edits without changes

### Decisions

- **A purchase's code shows as `CO-12`**, without leading zeros (the owner asked: "CO-1" instead of "000001"). The format belongs to the backend: the value object `CodigoCompra` turns the number into text and the text into a number. The column `compra.codigo` is still `bigint` (order and sequence); the API sends both, `codigo` (number) and `codigoVisible` (text).
- **Search by code:** if everything typed in "Buscar" (search) is a code (`CO-12`, `co-12`, `12`, also `CO-000012`), that exact purchase is searched (its current version, with the other filters). Any other text still searches by supplier or supply.
- **A supply can always be renamed.** Past purchases show the new name because they point to the supply by id: it is the same supply. The name is still unique regardless of case.
- **The unit only changes if the supply has no purchase at all** (not even voided): the stored quantities are in that unit. If it has one, the way out is to create a new one and deactivate this one.
- **Deactivating is a soft delete.** The supply keeps its history and its cost, but it is not offered when loading purchases and the backend refuses it. It is seen and reactivated from the "Estado" filter. When recipes exist, a supply used by an active recipe will not be deactivatable (a `TODO(recetas)` remains).
- **Concurrent editing of a supply:** the client sends the `version` it read; if it does not match, 409 "Otra persona modificó estos datos…". Registering or voiding a purchase recomputes the supply's cost and also changes its version.
- **Editing a purchase without changes does not create a version.** If the date, the supplier (normalised) and the items (supply, quantity in base unit compared with `compareTo`, cost; in any order) are equal, nothing is voided or registered and the same purchase is returned. The comparison is `Compra.isSameAs`, against a transient purchase that is never saved nor uses up a code. On screen, "Guardar cambios" without touching anything just closes the dialog, without a request.

### Implemented

- Backend: `CodigoCompra`, `codigoVisible` in `CompraResumen` and `CompraDetalle`, the `codigo` filter in `CompraRepository.search`; `PUT /api/insumos/{id}`, `POST /api/insumos/{id}/desactivar` and `/reactivar`, `GET /api/insumos?estado=ACTIVOS|INACTIVOS|TODOS`; `activo` and `version` in `InsumoResponse`; `Insumo.rename/changeUnidadBase/deactivate/activate`; `Compra.isSameAs`. No new migration.
- Tests: unit tests for `CodigoCompra`, `Insumo` and `Compra.isSameAs`; API tests for each new endpoint (401, 403, happy path, each error with its status and checking by GET that nothing changed), search by code and edit without changes (adds no rows and does not consume the sequence).
- Frontend: "Código" column with `CO-12` in the table, phone list, detail, edit title and Inicio; supply actions with icons (edit, deactivate with confirmation, reactivate), dialog `/insumos/:id/editar`, "Estado" filter (Activos / Inactivos / Todos), inactive rows dimmed with the "Inactivo" badge; `schema.d.ts` regenerated.

---

## 2026-11-03 — Panel redesign: "comanda pad"

### Decisions

- **The panel is a pad of comandas turned into software.** Each purchase is a numbered stub (red serial, ruled lines), and an edited purchase keeps its earlier versions as folded carbon copies underneath. Chosen among four directions; the generic grey CRM was discarded because any business would look the same.
- **Mobile-first with a sidebar:** fixed sidebar from 1024px; below that, a top bar with a "Menú" button (icon and word) that opens the same bar as a drawer. Real use is the shop's PC and tablet, with the phone now and then.
- **Designed for an older, non-technical owner:** 17px minimum body text, controls of 44px or more, labels with words (no lone icons), AA contrast and confirmation before voiding.
- **"Editar" instead of "Corregir"** (edit instead of correct), because it is the word people use. Underneath it is still void and replace.
- **Voided purchases are not shown** unless "Ver anuladas" (show voided) is turned on. Undoing a void remains a pending backend feature.
- **A single typeface (Archivo)**, condensed for serials and figures, with tabular numerals on all money. The shop's real brand had not arrived yet: the design system doc explained how to fit it into the colour roles.

### Implemented

- New shell (`AppLayout`) with an accessible drawer (trapped focus, Esc, scrim and "Saltar al contenido" (skip to content)); login, loading and session error redesigned.
- `TalonCompra` (stub and carbon copies), "Ver anuladas" toggle, route `/compras/:id/editar`; supplies with the cost per kg/l/u up front and new costs highlighted until seen.
- Own SVG icons, skeletons, empty and error states with "Reintentar" (retry).
- The product doc (product truth; today [product.md](product.md)) and the design system doc (today [design-system.md](design-system.md)) plus the design tool's token file (since removed), so future screens inherit them.
- Check: screenshots in a real browser at 1440, 768 and 390 px; two rounds of critique and fixes (stub width, cost field on the phone, empty login, duplicated role); no horizontal overflow; pattern detector without findings; lint and build green. **No final independent reviewer:** the agent the skill asks for is not available in this environment.

---

## 2026-11-03 — Correcting a purchase

### Decisions

- **Purchases can be "edited", but underneath they are not overwritten.** Correcting voids the original and registers the replacement **in a single transaction**, and the replacement stores `reemplaza_a`. For the user it is an edit with the form already filled; in the data the full history remains, like a credit note with its new invoice. Editing in place with a time limit was discarded: it erases the "before" (needed by inflation alerts and the chatbot's "undo") and the limit is arbitrary.
- **No time limit.** Correcting loses nothing, so it is always safe.
- **Chain of versions.** You can correct as many times as needed (1 → 2 → 3). Each row is replaced only once (`UNIQUE` on `reemplaza_a`), so the chain has a single valid end. The cost already uses only non-voided purchases, so "the last one counts" comes for free.
- **If the replacement is invalid, nothing changes:** the transaction rolls back and the original stays current.
- **The cost of the supplies of both versions is recomputed.** A supply removed in the correction goes back to its previous cost.

### Implemented

- `V6__compra_reemplazo.sql`; `Compra.reemplazarA`; `AbastecimientoService.corregirCompra` (lock of the original and of the supplies of both versions, in order); `POST /api/compras/{id}/corregir`; `CompraResponse` with `reemplazaA` and `reemplazadaPor`.
- 7 new tests (63 in total, green).
- Frontend: a "Corregir" button on each current purchase, screen `/compras/:id/corregir` with the form prefilled (whole quantities in kg or l come back as kg or l), and the labels "Corregida" and "corrección de una versión anterior". The entry form moved to `CompraForm`, shared between entering and correcting.
- Lint and build green. **Not tested in a browser.**

---

## 2026-11-03 — R1: supply and purchase screens (frontend)

### Decisions

- **React Router + TanStack Query come in now**, with the first feature that has more than one screen. Router: each screen has its URL (you can reload, go back, open a direct link). TanStack Query: caches what comes from the server, handles loading/error and fetches again when data changes.
- **Invalidation instead of updating the cache by hand.** After registering or voiding a purchase, purchases **and** supplies are marked stale, because the backend recomputes the cost. The frontend does not repeat that logic: it asks again.
- **The frontend does not compute costs.** It only formats what the API returns. The purchase total shown while entering is a preview; the one that counts is the backend's.
- **Pesos on screen, cents in the API.** You type "10.000" or "10000,50" and it is converted to cents in a single place (`shared/lib/dinero.ts`). The unit cost is shown the way the owner thinks ($/kg, $/l, $/u), with $/g as detail.
- **Business dates do not go through `Date`.** `new Date("2026-11-02")` is midnight UTC, which in Argentina is still 1/11.
- **Form validation only to guide.** The form flags the obvious errors (line without a supply, quantity with 5 decimals) and hides supplies already used. The real rule is still applied by the backend, and its messages are shown as they come.
- **Employees do not see Insumos or Compras.** It is a user-experience decision; security is still the backend's 403.

### Implemented

- `main.tsx` with `QueryClientProvider` and `BrowserRouter`; `app/queryClient.ts` (no retries for 4xx); `app/AppRoutes.tsx`, `app/AppLayout.tsx` (navigation) and `app/SoloDuenio.tsx`. Logging out clears the cache.
- `features/abastecimiento/`: `abastecimientoApi.ts` (types generated from OpenAPI), `queries.ts`, `unidades.ts`, `InsumosPage` (list with current cost and create), `ComprasPage` (tickets, total, void with confirmation), `NuevaCompraPage` (date, supplier, dynamic lines, live total).
- `shared/`: `lib/dinero.ts`, `lib/fechas.ts`, `lib/errores.ts`; `ui/Select`, `ui/PageHeader`, `ui/EmptyState`. Inicio with shortcuts for the owner.
- `schema.d.ts` regenerated with the supply endpoints.
- Check: lint and build green; smoke test through the Vite proxy (login, creating supplies, a two-line purchase, recomputed cost, 400 error with its message, direct link to `/compras/nueva`); format helpers tested with the real examples. **Not tested in a browser:** it still needs a look on the tablet.

---

## 2026-11-03 — Supply: declarative validation, a tidy `shared` and review findings

### Decisions

- **Validation at three levels, depending on what the rule needs.** The web DTO validates only the shape (`@NotNull`), because it also defines the TypeScript types. Single-field rules (positive quantity, up to 4 decimals, date not in the future, positive cost, non-empty list) are annotations on the `RegistrarCompra` command, validated with `@Validated` on the service: that way the owner's chatbot (R2) gets the same rules as the screen. What needs the database or the loaded supply (that it exists, is active, is not repeated, that the unit is compatible) stays in code: an annotation that queries the database validates something that will be loaded anyway, and the answer can change between validation and use.
- **`@PastOrPresent` with our clock.** Hibernate Validator accepts a `ClockProvider`; it is wired to the system `Clock` with the Argentina zone, so "today" is the business's and tests control it.
- **`@Digits(integer = 14, fraction = 4)` copies the shape of `numeric(18,4)`.** Without it, `0.00001` was rounded to 0 and a huge number overflowed the column, and both ended in a 500. The kg → g conversion multiplies by 1000, so the domain also checks the converted value.
- **`shared` in subpackages** (`exception`, `persistence`, `config`). Since `shared` is an `OPEN` module, Modulith also exposes its subpackages; a closed module would need `@NamedInterface`.
- **Lombok where it removes boilerplate, not where it defines intent.** `@StandardException` for exceptions; entity constructors stay hand-written because they protect invariants (an `@AllArgsConstructor` would allow making up the cost or the version).
- **Concurrency errors with their real status.** Voiding locks the purchase before checking whether it was already voided (two simultaneous voids give 204 and 409, not 204 twice). A duplicate supply name from a race gives 409 (the unique index stops it). A concurrent edit (`@Version`) gives 409.
- **The old cookie in the Git history stays.** It was a localhost session with no value; it does not justify rewriting history, even if the repo goes public.

### Implemented

- `RegistrarCompra` with Bean Validation; `AbastecimientoService` with `@Validated`, without the field `if`s; `Compra.agregarItem` only with context rules and the limit on the converted quantity.
- `ApiExceptionHandler`: `ConstraintViolationException` → 400 and `ObjectOptimisticLockingFailureException` → 409. `ValidationConfig` with the `ClockProvider`.
- `CompraRepository.bloquear(id)` (`SELECT … FOR UPDATE`) for voiding.
- New tests: negative cost, empty body, quantity with 5 decimals, quantity that does not fit the column and quantity that overflows when converted to the base unit.
- **Test bug fixed:** `SecurityMockMvcRequestPostProcessors.csrf()` permanently replaces the CSRF repository of the Spring context shared between test classes, and `AuthFlowTest` failed if it ran after `AbastecimientoApiTest`. Those tests now use real CSRF (cookie + header). The suite was checked in two different orders.
- External review (risk, resilience and reliability) approved; its observations are the ones resolved in this entry.

---

## 2026-11-03 — R1: supplies and purchases (backend)

The first piece of costing: knowing how much each supply costs today, to later compute the cost of each empanada.

### Decisions

- **R1 order: costing first.** Supplies and purchases → recipes → catalog; orders and comanda after. Accepted trade-off: costing gives visibility, but it does not take paper out of the shop.
- **A purchase is a fact; the cost per unit is derived data.** What happened is stored ("1 kg of cheese for $10.000") and the cost per gram is derived. Purchases are not edited or deleted: they are voided.
- **Purchase = header + detail.** A wholesaler's ticket brings several supplies: it is voided whole and keeps supplier and date.
- **`fecha` ≠ `creado_en`.** When it was bought is not when it was entered. The latest price is decided by `fecha`, so an old ticket entered late does not overwrite the cost of a newer purchase.
- **Replacement cost (latest price), not the highest, nor FIFO, nor average.** FIFO and the weighted average need to know the exact stock, which is not reliable (waste, data-entry errors). "The highest" gets stuck after a sale or an expensive emergency purchase.
- **No stock at this stage.** Supply outflows and stock are left for R4; availability for sale will be solved in operations (produced per day − sold + a sold-out button), pending confirmation of how the kitchen produces.
- **Purchases and expenses are different tables.** Unify by behaviour, not by appearance: a supply purchase changes recipe costs, electricity does not. The view of "all the money going out" is built in `finanzas` by reading both. Fixed costs are configuration, not automatically generated rows.
- **The cost stored on the supply is a cache (denormalisation).** Not for performance (at these volumes it does not matter), but for module boundaries (`recetas` should not have to know how purchases work) and because detecting "the cost changed" needs a previous value. Risk: going out of sync; mitigated with a single writer, a pure function that rebuilds it, and tests.
- **Designed for the owner's chatbot (R2) without building it.** Unit conversion and validations in the domain, a single use case for every channel, and the `origen` field (`MANUAL` / `ASISTENTE`). Supply aliases and "100 lucas" (slang for 100,000 pesos) are left for the R2 interpreter.
- **Only the owner** sees and enters supplies and purchases (costs reveal the margin). It can be opened to employees by changing one rule.

### Implemented

- Migration `V5__abastecimiento.sql`: `insumo` (name unique case-insensitively, `costo_unitario numeric(18,6)`, `version`), `compra` and `compra_item`, with `CHECK`s as a safety net.
- Module `abastecimiento` (Modulith, depends only on `shared` and `usuarios`):
  - Domain: `UnidadCompra` (kg→g, l→ml, refuses incompatible units), `CostoVigente` (pure function, scale 6, `HALF_EVEN`), `Compra.agregarItem` with the validations, `Insumo.actualizarCosto`.
  - Application: `AbastecimientoService` registers and voids purchases and recomputes the cost with `SELECT … FOR UPDATE` on the affected supplies.
  - API (`DUENIO`): `GET/POST /api/insumos`, `GET/POST /api/compras`, `POST /api/compras/{id}/anular`.
- `shared`: `DatoInvalidoException` (400), `NoEncontradoException` (404), `ConflictoException` (409) and `ClockConfig.ZONA_NEGOCIO`.
- Tests: pure domain (conversion and cost, with the real examples: 1 kg of cheese at $10.000 → $10/g; 15 wrappers at $15.000 → $1.000/u) and 23 HTTP tests (permissions, old ticket, voiding, validations without side effects).
- Pending: frontend screens (next step, class by class).

---

## 2026-11-02 — Cleanup after R0

### Decisions

- **The code rules over the planning documents.** The documents written before development (Google login, a `Dinero` module, etc.) were out of date; `docs/architecture.md` and the `README.md` are aligned with what exists today and mark as *(planned)* or *pending* what does not exist yet.
- **A cookie file is not versioned.** `backend/cookies.txt` (a `SESSION` cookie generated with curl during manual tests) was removed from the Git index and is ignored. It was a development session against `localhost`, so there is no need to rewrite history, but the pattern is dangerous: the same command against production would leak a valid session.
- **No code change on a suspicion.** It was suspected that `@ExceptionHandler(Exception.class)` in `ApiExceptionHandler` turned Spring MVC's own exceptions (`ResponseStatusException`, validation, malformed JSON, method not allowed) into 500. A test showed it does not: Spring Boot registers its `ProblemDetailsExceptionHandler` with `@Order(0)`, so it is consulted before our `@RestControllerAdvice` (which has the lowest priority by default) and resolves those exceptions with their correct status. Our own handler only catches the truly unexpected. The test stays as protection in case someone changes that order.
- **No dead dependencies or classes.** `spring-boot-starter-security-oauth2-client` (and its test starter), left over from when login was with Google, was removed, along with the empty `UsuarioService` interface and its implementation. Less surface, less auto-configuration nobody uses.

### Implemented

- `ErrorHandlingTest` + `testsupport/ErrorTestController`: pins that `ResponseStatusException` → its status (409), invalid body → 400, malformed JSON → 400, wrong method → 405 and unexpected exception → generic 500 without leaking internal details. The test controller lives outside the base package so the *component scan* does not pick it up in other tests.
- `.gitignore`: ignores `cookies.txt` and `*.cookies`.
- `pom.xml`: without the OAuth2 starters.
- `docs/architecture.md`: role `DUENIO` (as in the code), `bigint` identity keys (as in the migrations), which tables exist today, roles per route in `SecurityConfig`, and planned files/tools marked as such (production deploy, MapStruct, explicit ArchUnit, Sentry, virtual threads).
- `README.md`: structure of `deploy/` and the tests row aligned with the real state.
