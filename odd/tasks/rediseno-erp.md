# Redesign v2: ERP-style panel (user reference)

Second visual pass on the internal panel. Replaces the "comanda carbon pad" look with the user's reference: a classic ERP dashboard. Product truth in `PRODUCT.md`. Read this file up to `## Log`, and LOOK at the reference image `/home/yuren373/Imágenes/Capturas de pantalla/Captura desde 2026-11-03 08-42-11.png` before writing anything.

## Specs

- **S1 — Look like the reference.** Dark navy sidebar (product block with name + subtitle at top, grouped navigation with small group labels, active item filled, user block with initials avatar + name + role and "Salir" at the foot). White/very light grey content area. Top bar with a breadcrumb (e.g. "Abastecimiento / Compras"). Page header: title + one-line subtitle on the left; on the right a secondary "Filtros" button and a primary navy "+ Nueva compra" / "+ Nuevo insumo" button. Soft white panels with a subtle 1px border, small radius (6–8px), tables with uppercase small column headers like the reference. Do not add controls that do nothing (no global search box, no notification bell, no links to sections that do not exist yet).
- **S2 — Type.** Replace Archivo with Inter Variable (`@fontsource-variable/inter`), remove the Archivo dependency and the condensed `cifra` style. Sizes like the reference: body/table 14–15px (base 15px), secondary text 13–14px (never below 13px), page title ~24px, KPI figures ~28–30px semibold, form inputs 16px (avoids iOS zoom). Tabular numerals on all money and quantities. Keep contrast ≥4.5:1 and targets ≥40px on touch (≥44px for primary actions).
- **S3 — Wording.** No "renglón"/"renglones del ticket" anywhere. Use "Ítems" ("Ítems de la compra", "Agregar ítem", "Costo total del ítem"). Keep "Editar" and "Anular".
- **S4 — Create/edit in popups.** "Nueva compra", "Editar compra" and "Nuevo insumo" open in a modal dialog (`<dialog>` or an accessible equivalent: focus trapped, Esc and a "Cancelar" button close it, focus returns to the trigger, scrolls inside on small screens, full-screen sheet on phones). Route-driven so the browser back button closes it: `/compras/nueva` and `/compras/:id/editar` render the purchases list with the dialog open; `/insumos/nuevo` likewise. The inline "Nuevo insumo" side form is removed. Unsaved changes: ask before closing if the form is dirty.
- **S5 — Edits are invisible.** An edited purchase must look like the SAME purchase to the user: it keeps the number of the first version of its chain (follow `reemplazaA` back to the root; the number shown is the root's id), no "Editada" badge, no earlier versions shown anywhere, no carbon copies. Replaced versions never appear in any list or count.
- **S6 — Voided purchases.** Hidden by default. Shown only via the filters (Estado: Vigentes / Anuladas / Todas). Voided rows look clearly voided (muted, "Anulada" status) and have no actions.
- **S7 — Filters (client-side, state in the URL query).** Compras: text search (supplier or supply name), date from/to, estado. Insumos: text search, unidad (g / ml / u), "Con costo / Sin costo". The "Filtros" button shows/hides the filter bar; active filters show a count on the button and a "Limpiar filtros" action. Empty filtered result has its own empty state ("Ninguna compra coincide con los filtros").
- **S8 — Tables.** Compras as a table: N.º, Fecha, Proveedor, Ítems (count + first names), Total, Estado, Acciones (Editar, Anular). A row expands (button, `aria-expanded`) to show its items with quantity and line cost. Insumos as a table: Insumo, Unidad, Costo actual (per kg/l/u, with per-g/ml detail), Actualizado. Keep the "cost changed since last visit" highlight. On phones (<640px) rows become stacked blocks, no horizontal scroll. The insumos table is built so a "Stock" column can be added later; do NOT show stock numbers now (the backend has none).
- **S9 — KPI panels with real data only.** Compras: "Gastado este mes" (with change vs last month when there is data), "Compras este mes", "Proveedores este mes", "Última compra" (date). Insumos: "Insumos activos", "Sin costo cargado", "Costos actualizados en los últimos 7 días". All computed from the API data already loaded; nothing invented.
- **S10 — Inicio as a dashboard for the owner.** KPIs (gasto del mes, compras del mes, insumos sin costo), a bar chart "Gasto por mes" (last 6 months, real data, SVG, accessible table fallback / aria label), and "Últimas compras" (5 rows). Employees keep a simple welcome with nothing owner-only.
- **S11 — Shell is mobile-first.** Sidebar fixed from 1024px; below, a top bar with the name and a "Menú" button opening the same sidebar as a drawer (keep the existing focus trap, Esc, backdrop, close on navigation).
- **S12 — No regressions.** Login/logout, create supply, register purchase, edit, void with confirmation, owner-only sections, cache cleared on logout, highlight of changed costs. `npm run lint` and `npm run build` green. Login and loading/error screens restyled in the same look.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S12 | worker | in progress | — |
| T2 | screenshots 1440/768/390, critique, fixes, docs (DESIGN.md, surface brief, changelog) | parent | pending | — |

## Log

- **L1 (user, 2026-11-03):** "Quiero que el diseño se asemeje mas a esto [reference screenshot]. No me gusta el tamañano ni la fuente de las letras. Tampoco que se llame renglon de ticket en vez de item o insumo o algo asi. Por otro lado como se ven los insumos tampoco es de mi agrado prefiero que sean popups la forma de agregar cosas. Un boton, popup, formulario. En compras y en insumos. Y se que todavia esta en proceso el backend, pero algo para filtrar y tener en cuenta que la idea es que se controle el stock tambien. Por otro lado lo de ver anuladas no funciona pero igual lo que quiero cuando se edite una compra es que directamente no salga en el ui y parezca incluso la misma compra para el usuario."
- **L2 (decision):** the user's reference overrides the previous direction contract; PRODUCT.md's 16px body floor is relaxed to 15px base / 13px minimum at the user's request (inputs stay 16px).
- **L4 (user):** "Saca de las task el control de stock por ahora, enfocate solo en tener una buena base con el diseño del frontend."
- **L3 (decision):** stock is shown nowhere until the backend models it (T3); filters are client-side for now.
