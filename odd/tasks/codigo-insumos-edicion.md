# Purchase code format, editable supplies, no-op edits

Three backend changes plus their frontend. Product truth in `PRODUCT.md`, architecture in `docs/arquitectura.md` (layers, ADR 13, conventions: technical verbs in English, domain words in Spanish; invariants in the entity, context rules in the service; services return query records, never entities), visual system in `DESIGN.md`. Read this file up to `## Log`.

## Specs

- **S1 — Purchase code format `CO-12`.** A value object `CodigoCompra` in `abastecimiento/internal/domain` owns the format: number 12 ⇄ text "CO-12" (prefix `CO-`, no zero padding). `CodigoCompra.de(long)` / `formato()`; `CodigoCompra.parse(String)` accepts "CO-12", "co-12", " CO-12 " and also the bare number "12"; anything else (e.g. "CO-", "CO-x", "-3", "CO-0") is not a code (return `Optional.empty()`, no exception). The DB column `compra.codigo` stays `bigint` (ordering, sequence). Unit tests for both directions and the invalid cases.
- **S2 — API exposes the text.** `CompraResumen` and `CompraDetalle` gain `@NotNull String codigoVisible` ("CO-12") next to the numeric `codigo`. The list keeps sorting by the number.
- **S3 — Search by code.** In `GET /api/compras?texto=…`, when the whole text parses as a code (S1), the search matches that purchase's code exactly (current version, replaced versions still hidden, other filters still apply) instead of the LIKE search. Otherwise the existing supplier/supply LIKE search runs unchanged. Test through HTTP: "CO-3" and "3" find code 3; "Diarco" still works.
- **S4 — Rename a supply.** `PUT /api/insumos/{id}` `{ nombre }` (DUENIO only). Entity method `Insumo.rename(String)` enforces the invariant (not blank, stripped). Service enforces uniqueness case-insensitive excluding itself (409 "Ya existe un insumo llamado '…'", race → 409 like create). Concurrent edit → 409 via `@Version` (client sends `version`; mismatch → 409). Past purchases show the new name (they reference the supply by id) — expected. 404 unknown id.
- **S5 — Change unit only without purchases.** Same `PUT` accepts optional `unidadBase`. Allowed only if the supply has no purchase items at all (any purchase, voided or not); otherwise 409 "No se puede cambiar la unidad de un insumo que ya tiene compras. Creá un insumo nuevo y desactivá este." Same unit = no-op.
- **S6 — Deactivate / reactivate (soft delete).** `POST /api/insumos/{id}/desactivar` and `/reactivar` (204; DUENIO). Entity methods `deactivate()` / `activate()`; deactivating an inactive one or reactivating an active one → 409. Inactive supplies: not offered in the purchase form, rejected by `addItem` (already), shown in the supplies list only with a filter (`GET /api/insumos?estado=ACTIVOS|INACTIVOS|TODOS`, default ACTIVOS; invalid → 400). `InsumoResponse` gains `@NotNull Boolean activo` and `@NotNull Long version`. Leave a `// TODO(recetas)` in the service where "cannot deactivate if an active recipe uses it" will go.
- **S7 — No-op purchase edit (backend).** `corregirCompra`: if the command has the same content as the current purchase — fecha, proveedor (normalised as the entity does), and the same set of items (insumo, quantity converted to base unit compared with `compareTo`, costoCentavos) regardless of order — nothing is voided or created: return the current purchase's detail unchanged (same id). The comparison is an entity method (e.g. `compra.tieneMismoContenido(...)`), not service code. Tests: identical edit keeps id and does not add a version (count of rows for that code stays 1); reordered items = same; one changed cost = new version.
- **S8 — Frontend.** (a) "Guardar cambios" in the edit-purchase dialog with no changes (form not dirty) sends no request and simply closes the dialog. (b) The purchases table/list/detail/edit title/Inicio "Últimas compras" show `codigoVisible`; the column header reads "Código" (not "N.º"); aria-labels/tooltips/confirm texts use "compra CO-12". (c) Supplies: per-row actions as icon buttons with tooltips like purchases — edit (pencil) opens a route-driven dialog `/insumos/:id/editar` (name, unit select disabled with an explanation when it has purchases — the 409 message is fine as the explanation if you cannot know in advance), deactivate (ban icon, confirm) / reactivate (for inactive rows); an "Estado" filter (Activos / Inactivos / Todos) in the existing filters; inactive rows visibly muted with an "Inactivo" badge. (d) Regenerate `src/api/schema.d.ts` from the running backend (`npm run api:types`, backend via `./mvnw spring-boot:test-run`, stop it after).
- **S9 — Checks.** `./mvnw -q clean verify` green (all existing tests + new). `npm run lint` and `npm run build` green. Docs: CHANGELOG entry, `docs/arquitectura.md` (CodigoCompra as the business identifier format; insumo edit rules), DESIGN.md if components change.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S3, S7 backend (compras) | worker | in progress | — |
| T2 | S4–S6 backend (insumos) | worker | in progress | — |
| T3 | S8 frontend + S9 docs | worker | in progress | — |
| T4 | browser check, review, commit | parent | pending | — |

## Log

- **L1 (user):** "En vez de columna N° me gustaria que diga codigo, en vez de 00001 me gustaria que diga algo como CO-000001 o si los unos se pueden evitar entonces CO-1" → backend owns the format, no padding (CO-1).
- **L2 (user):** "el insumo no se puede editar ni anular [...] Si me equivoque en el nombre? o en la unidad [...] Queso Muzarella Benavidez y Queso muzarella Mimito y quiero cambiar de nombre para identificar al primero." → rename always; unit only without purchases ("lo de la unidad tenes razon"); "me refiero a un soft delete".
- **L3 (user):** no-op edit currently creates a new version; "estos cambios hacelos vos, lo que si del frontend que cuando pongas guardar cambios sin cambios directamente no haga nada".
- **L4 (user rule):** never push; the user pushes.
