# Sortable columns (compras, productos, insumos)

Click a column header control to sort; paginated lists sort in the database, small unpaginated ones in the browser. Branch `feat/orden-columnas`, stacked on `feat/productos` (PR 4 of the productos chain). Product truth in `PRODUCT.md`, architecture in `docs/arquitectura.md`, visual system in `DESIGN.md`. Read this file up to `## Log`.

## Specs

- **S1 — Interaction.** "quiero que en las columnas se pueda reordenar. Tipioc reordanmiento que si toco a la derecha de la columna fecha o costos o etc pueda ordenar de mayor a menor y si lo vuelvo a tocar de menor a mayor." A control at the right of the header label: first click = descending ("de mayor a menor"), next click = ascending, and it keeps toggling. Only one column sorts at a time. The order lives in the URL like the filters (`orden=fecha-desc`), survives reload/back, and resets the page to 1. Accessible: a real button inside the header, `aria-sort` on the header cell, a visible arrow for the active column and a neutral icon for sortable inactive ones.
- **S2 — Compras (server-side, paginated).** `GET /api/compras?orden=<campo>,<asc|desc>` with campo in {fecha, codigo, proveedor, total}. Default when absent = the current order (do not change it). Unknown campo or direction = 400 (ProblemDetail), never silently ignored. Whitelist mapped through an enum to entity paths: no client string reaches the query. Stable tie-breaker by id; purchases without supplier go last in both directions. Existing filters, code search and pagination keep working. Tests through HTTP: each field asc and desc, invalid campo/direction 400, combined with a filter and with page 2.
- **S3 — Productos.** Sortable by nombre only, server-side (`orden=nombre,asc|desc`; default unchanged: nombre asc). "lo de los costos lo podemos evitar unicamente en productos que hace el calculo": the cost column is NOT sortable (computed on read), nor the ingredient count. `orden=costo,...` = 400. HTTP tests.
- **S4 — Insumos (client-side).** Not paginated on purpose (bounded set; the purchase form and recipe editor need all). Sort in the browser by nombre, costo actual, actualizado; supplies without cost/without purchases go last in both directions.
- **S5 — Mobile.** Below 640px the tables are replaced by lists without headers: offer the same orders through an "Ordenar por" select in the Filtros panel (same URL param).
- **S6 — Checks and docs.** `./mvnw -q clean verify`, `npm run lint`, `npm run build` green; regenerate `src/api/schema.d.ts` (backend on 8081 via `spring-boot:test-run`, never 8080/5173). CHANGELOG entry, `docs/arquitectura.md` 6.3.1 (sorting: whitelist enum, default, tie-breaker, why insumos sorts client-side), DESIGN.md (sortable header). No screenshots.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S6 | gentle-ai-worker (context backstop); agent shows the classes to the user at the end | done | see L4 |

## Log

- **L1 (user):** "Y algo que no comente antes pero si no lo aviso ahora despues se puede complicar, quiero que en las columnas se pueda reordenar. Tipioc reordanmiento que si toco a la derecha de la columna fecha o costos o etc pueda ordenar de mayor a menor y si lo vuelvo a tocar de menor a mayor."
- **L2 (user):** "lo de los costos lo podemos evitar unicamente en productos que hace el calculo" → product cost not sortable.
- **L3 (user):** "Si segui" → agent writes the backend too (exception like productos), shows it at the end. Insumos stays unpaginated (agent recommendation; user asked whether to paginate it).
- **L4 (evidence):** RED 9 HTTP tests failing before the change; GREEN `./mvnw -q clean verify` 193 tests (10 new), `npm run lint` and `npm run build` green; schema regenerated. Accepted deviations: compras ties break by codigo then id (keeps the default order exactly, an edited purchase keeps its code); insumos cost sorts by the displayed figure.
