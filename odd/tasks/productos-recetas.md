# Products (empanadas) with recipes and direct cost

New Modulith module `productos`: the empanada is the `Producto`; its optional recipe lists supplies with raw quantities, and the direct cost per empanada is computed on read. Backend is written class by class WITH the user (user proposes first); frontend by the agent, explained at the end. Product truth in `PRODUCT.md`, architecture in `docs/arquitectura.md`, visual system in `DESIGN.md`. Read this file up to `## Log`.

## Specs

- **S1 — Public cost API in `abastecimiento`.** The module exposes (top-level package, not `internal`) a query record of its own, e.g. `CostoInsumo(id, nombre, unidadBase, costoUnitario)` with `costoUnitario` nullable (never bought), and a batch lookup `costosDe(Set<Long> ids)`. Never the `Insumo` entity. No events for now.
- **S2 — `Producto` aggregate.** "para mi la empanada es el producto, lo otro es el packaging,combo o lo que sea". Fields: id, nombre (not blank, unique case-insensitive), activo (soft delete), version, Auditable, optional `Receta`. The product "puede existir sin receta".
- **S3 — Recipe in its own tables, inside the aggregate.** "La receta me parece mejor como tabla aparte". `Receta` (PK = producto_id, `rinde` int > 0, default 1) and `IngredienteReceta` (insumoId as a plain Long, no `@ManyToOne`; `cantidad` numeric(18,4) > 0 in the supply's base unit; UNIQUE producto+insumo). Child entities without their own repository; changed only through `Producto`.
- **S4 — Raw quantities, no shrinkage field.** "es la bruta cruda, agarran una tapa de empanada 100 gramos de queso y una panceta, 5 ciruelas y eso es una empanada. Lo peor que puede pasar es que se queme pero para eso es el movimiento de stock".
- **S5 — Cost on read.** Direct cost per empanada = Σ(cantidad × costoUnitario) / rinde, rounded once at the end to centavos. "una receta se tiene que poder hacer aunque no tenga costo el insumo"; when any ingredient has no cost the result is marked incomplete, never a clean wrong number. No SQL join against `abastecimiento` tables.
- **S6 — List and detail.** "una pantalla donde estan todas las empanadas [...] te deberia salir en una de las filas el costo total (precio de venta no todavia [...])". Paginated list with a summary DTO (no recipe entities loaded: page + lightweight projection of the page's ingredients + one batch cost call). "por cada producto podes ver mas detalles y ahi si que aparezca ademas de la informacion del producto a detalle la receta cantidades etc y te permita modificarla, eliminarla, o agregarla en caso de que noe xista". "respeta lo que mencione antes de hacer lazy load y los dto que muestren lo que necesitan y no carguen todo de una".
- **S7 — Frontend.** "Productos" screen (list with cost or "incompleto"), detail with recipe editor (add / edit / delete recipe), consistent with compras/insumos.
- **S8 — Checks and docs.** `./mvnw -q clean verify`, `npm run lint`, `npm run build` green; CHANGELOG, `docs/arquitectura.md`, DESIGN.md if components change.

Out of scope here: stock of empanadas (separate module and slice: movements INGRESO/EGRESO/AJUSTE with reason), "cantidad previsible" (R4), sale prices (catálogo), sub-recipes.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1 public cost API | inline (agent writes, user reviews at the end — L4) | done | aea3e7b |
| T2 | S2–S4 migration + domain | inline (L4) | done | 0993669 |
| T3 | S5–S6 repository, service, controller, tests | inline (L4); security route in d45e4ae | done | d45e4ae, 0993669 |
| T4 | S7 frontend | worker (data layer, stopped by quota) + parent inline (screens) | done | see L7 |
| T5 | S8 checks and docs | parent | done | see L7 |

## Log

- **L1 (user):** "Retomamos empanadas-ops, revisá la memoria. Arrancamos con el módulo de recetas, backend clase por clase. Sin capturas."
- **L2 (decisions in plan, 2026-11-04):** cost computed on read, so a public query API and no event yet; product = empanada, catalog items get another name; module `productos`; recipe as separate tables inside the `Producto` aggregate; raw quantities, `merma` dropped; stock is another module shown on the same screen ("concuerdo que se vean en al misma pantalla pero sean dos modulos"). Branch `feat/productos` from main 26bcd45.
- **L3 (open):** supply deactivated while used by a recipe — there is a `TODO(recetas)` in `AbastecimientoService` from the supplies slice.
- **L4 (user):** "Avanza mostrandome todas las clases que vas haciendo como recien y de ultima te la discuto, se que quiero aprender y quiero que mantegas esta metodologia (no lo cambies) pero por ahora hace esta excepcion ya que no tengo tanto tiempo y quiero avanzar te parece?" → one-off exception for this backend; the class-by-class method stays the default.
- **L5 (evidence):** `./mvnw -q clean verify` green, 183 tests (25 new). Slice boundary: backend is ~1620 authored lines in 3 commits (aea3e7b API, d45e4ae security, 0993669 productos); suggest delivering as chained PRs (API + security, then productos backend, then frontend).
- **L6 (user):** "SI avanza con el frontend y discutimos el backend al final, en cuanto a la entrega te permito que gestiones el git" → agent manages delivery (chained branches/PRs); merge stays with the user.
- **L7 (evidence):** the worker stopped on quota after the data layer (productosApi.ts, queries.ts, productosVista.ts, schema.d.ts, Insignia `aviso`); the parent wrote the screens. `npm run lint` and `npm run build` green. Text-only Playwright run (backend 8081, vite 5174, no screenshots) at 1440/390: list shows $ 12 / Incompleto / Sin receta, detail with quantities, unit costs and "Sin compra", editor removes an ingredient and recomputes, no-op save sends no request, rinde 0 rejected client-side, new product opens its page, no page errors or 5xx, no horizontal overflow. One FAIL at 390 was test order (the 1440 pass had completed that recipe).
- **L8 (user):** "1) Mantene los popups para ver detalles, la receta es parte de los detalles de la empanada [...] 2) En la receta en vez de que se llame insumo la columna, que se llame Ingrediente, pega mas.3) el costo unitario cuando haces una compra tarda en actualizarse [...] 4) La columna que diga costo, se presupone que es por unidad o pone costo por unidad en vez de costo por empanada (insumos). En total en la pagina lo aclaraste en 3 descripciones, saca las aclaraciones de mas. y esta bien que dejes espacios porque ahi va el control de stock en el futuro." → detail and recipe editor as dialogs over the list; column "Ingrediente"; root cause of 3: 30 s staleTime and purchases never invalidate products, fixed with staleTime 0 on product queries; header "Costo por unidad", one clarification left (page description).
- **L9 (user, new request):** "quiero que en las columnas se pueda reordenar. Tipioc reordanmiento que si toco a la derecha de la columna fecha o costos o etc pueda ordenar de mayor a menor y si lo vuelvo a tocar de menor a mayor." → pending a design decision (server-side sort on paginated lists; cost of products cannot be sorted in the database).
- **L10 (evidence):** L8 fixes verified in Chromium (text only): details dialog over the list, "Ingrediente" column, "Costo por unidad $ 12", editor cancel returns to details, closing returns to the list, a new purchase updates the cost to $ 22 without reload, no page errors or 5xx. lint + build green.
