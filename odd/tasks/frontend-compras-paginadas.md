# Frontend: purchases on the paged API

The backend now serves the purchases list paged and filtered (commit 3660ac0); the frontend still expects the old full array, so the purchases screen is broken on branch `refactor/backend-revision`. Adapt it. Product truth in `PRODUCT.md` (read "Capabilities", "Evidence on Hand" and "Accessibility"); visual system in `DESIGN.md`. Read this file up to `## Log`.

## Backend contract (already built, do not change the backend)

- `GET /api/compras?texto=&estado=VIGENTES|ANULADAS|TODAS&desde=YYYY-MM-DD&hasta=YYYY-MM-DD&pagina=0&tamanio=20` → `{ contenido: CompraResumen[], pagina, tamanio, total, totalPaginas }`. All params optional; no `estado` = VIGENTES; `tamanio` max 100; an invalid param is a 400 ProblemDetail. `CompraResumen` = `{ id, codigo, fecha, proveedor?, origen, anulada, totalCentavos, cantidadItems }` (no items).
- `GET /api/compras/{id}` → `CompraDetalle` = `{ id, codigo, fecha, cargadaEn, proveedor?, origen, anulada, totalCentavos, items: [{ insumoId, insumoNombre, unidadBase, cantidad, costoCentavos, costoUnitario }] }`. 404 if unknown.
- `POST /api/compras` and `POST /api/compras/{id}/corregir` now return `CompraDetalle`. `POST /api/compras/{id}/anular` unchanged (204).
- Replaced versions of an edited purchase never come back from the API; `reemplazaA` / `reemplazadaPor` no longer exist. The number shown to people is `codigo` (formatted 000123), never `id`.

## Specs

- **S1 — Types.** Regenerate `src/api/schema.d.ts` from the running backend (`npm run api:types`); update `abastecimientoApi.ts` types (`CompraResumen`, `CompraDetalle`, `Pagina`) and functions (`listarCompras(filtros, pagina)`, `getCompra(id)`).
- **S2 — Server-side filters and paging.** The purchases list asks the API with the filters (texto, estado, desde, hasta) and the page; filter + page state stays in the screen's URL query (existing `useFiltrosUrl`), so reload and back keep them. Changing any filter resets to the first page. The query key includes filters and page; use TanStack Query `placeholderData: keepPreviousData` so the table does not blank out while the next page loads. Remove client-side filtering of purchases and all chain logic (`comprasVista.ts` root-number code). Text search is debounced (~300ms) so it does not fire on every keystroke.
- **S3 — Paginator.** Under the table: "Mostrando 21–40 de 47 compras", "Anterior" / "Siguiente" buttons (disabled at the ends) and "Página 2 de 3". Hidden when everything fits in one page. Keyboard accessible, `aria-label` on the nav ("Paginación de compras").
- **S4 — Table rows.** Columns: N.º (codigo), Fecha, Proveedor, Ítems (`cantidadItems`, e.g. "3 ítems"), Total, Estado, Acciones. Rows no longer expand. Actions: **an eye icon button for "Ver detalles"** (icon only, `aria-label="Ver detalles de la compra N.º 000123"` and a visible tooltip on hover/focus), then "Editar" and "Anular" with words (owner decision in PRODUCT.md). Voided rows: no edit/void, only the eye.
- **S5 — Detail dialog.** Route-driven like the existing dialogs: `/compras/:id` opens a read-only dialog over the list that fetches `GET /api/compras/{id}`: header with N.º, fecha, proveedor, estado, "Cargada el …" (cargadaEn), origen; table of items (insumo, cantidad in kg/l/u via `unidades.ts`, costo del ítem, costo unitario per kg/l/u via `formatCostoUnitario`); total. Footer: "Editar" (only if vigente) and "Cerrar". Loading skeleton, 404 → "Esa compra no existe", error with retry.
- **S6 — Edit loads the detail.** `/compras/:id/editar` fetches `GET /api/compras/{id}` to pre-fill the form (the list no longer carries items). Keep the existing form behaviour (CompraForm, unsaved-changes confirm). After saving, invalidate the purchases list and the supplies.
- **S7 — Example figures (temporary).** The KPI panels on Compras and the whole Inicio dashboard (KPIs, "Gasto por mes" chart, "Últimas compras") show **fixed example figures**, each panel/section visibly labelled **"Datos de ejemplo"** (a quiet badge, readable, not tiny caps). Keep them in one module (e.g. `src/features/inicio/datosDeEjemplo.ts`) so they can be removed in one place when the metrics endpoint exists. "Últimas compras" on Inicio may instead use the real API (`tamanio=5`) — do that, it is real data; then only the KPIs and the chart carry the label.
- **S8 — Unchanged.** Insumos screen and its API stay as they are. Login, shell, other dialogs unchanged except what S1–S7 need.
- **S9 — Checks.** `npm run lint` and `npm run build` green. No horizontal overflow at 390px. Error states for the list (retry), empty state for no results ("Ninguna compra coincide con los filtros") and for no purchases at all.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S9 | worker | done | next commit |
| T2 | browser check 1440/768/390 (filter, page, detail, edit, void), fixes, docs | parent | done | next commit |

## Log

- **L1 (user):** "Quiero que avances con el frontend con lo planeado tambien" — plan: regenerate types; filters and paginator against the API; "Ver detalles" as a popup with GET /{id}; edit loads GET /{id}; KPIs and dashboard hardcoded as examples with a visible "Datos de ejemplo" label; insumos unchanged; check in a real browser; docs.
- **L2 (user):** "Quiero que algunas cosas hagas que visualmente sean mas llamativas como un boton de un ojo en vez de un 'ver detalles' etc"
- **L3 (user):** metrics → "Ejemplo con marca visible".
