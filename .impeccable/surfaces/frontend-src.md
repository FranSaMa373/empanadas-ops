---
version: 1
slug: "frontend-src"
primary_target: "frontend/src"
related_targets: []
---

# Surface brief: internal CRM panel (frontend/src)

Scope: the whole authenticated panel (shell, supplies, purchases, login) and every future screen inside it.
Mode: Operate. Users: older non-technical owner (primary), employees. Devices: PC and shop tablet, occasionally phone; built mobile-first.
Jobs now: load a supplier ticket, check today's cost of each supply, edit or void a purchase. Voided purchases are hidden unless asked for; "Editar" (not "Corregir") is the user's word.

## Direction contract

THESIS: The panel is a classic ERP made for one small shop: a navy grouped sidebar, a breadcrumb, KPI panels and tables, with create and edit in popups. It looks like the business tools the owner already trusts and refuses decoration; every figure on screen is real data, and an edited purchase simply looks like the same purchase.

OWN-WORLD: Light grey page, white panels with a 1px border and 6-8px radius, a navy sidebar (Rail) with grouped navigation, navy primary buttons and one accent blue for links, chart and focus. Inter Variable only, base 15px, nothing below 13px, inputs 16px, tabular numerals on money, quantities and dates. Status is a pill with a dot and a word; highlighter yellow marks only a supply cost that changed since the last visit.

STORY: The owner opens the panel, reads this month's spending and costs in KPI panels, opens Compras, filters by supplier or date, expands a row to see its items, presses "Nueva compra" and loads a ticket in a popup, one ítem per supply. Editing a purchase never shows a trace: it keeps its number and nothing earlier appears; a voided one only shows when asked for through Filtros.

FIRST VIEWPORT: Desktop: navy sidebar (product block, grouped links "General" and "Abastecimiento", user block with initials and "Salir" at the foot), a top bar with the breadcrumb, then the page header (title and one-line subtitle at left; "Filtros" and the primary "Nueva compra" / "Nuevo insumo" at right), KPI panels, and the table. Phone and tablet portrait: sticky top bar with the product mark and a "Menú" button opening the same sidebar as a drawer; tables become stacked blocks; popups become full-screen sheets.

FORM: user-pinned reference, seed: none (user-pinned). The user's reference screenshot (spec odd/tasks/rediseno-erp.md, L1/L2) pins the ERP structure; no workshop candidate was drawn. Signature moves: route-driven dialogs (/compras/nueva, /compras/:id/editar, /insumos/nuevo) so back closes them, filters held in the URL query, expandable table rows for items, and KPI panels computed only from loaded data. Stock is not shown until the backend models it.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
