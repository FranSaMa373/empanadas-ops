# Redesign v3: bordo + pastel, denser, more professional

Visual refinement of the whole panel. Keep the ERP structure (sidebar, breadcrumb, tables, route-driven dialogs, filters, paginator) and every behaviour; change palette, density and details. Product truth: `PRODUCT.md`; current system: `DESIGN.md`. Read this file up to `## Log`.

## Specs

- **S1 — Palette.** The navy family (sidebar/rail, primary buttons, active nav item, focus/accent where it reads as "brand") becomes a **bordo** family built around `#541203` (sidebar ground; derive darker/lighter steps for hover, active item, lines). Primary buttons: a bordo that keeps white text ≥4.5:1. The page ground becomes a **warm pastel** derived from `#F0D2A8`: use a light tint of it for the page (e.g. around `#FBF3E8`–`#F7EBDB`) and keep panels/tables/dialogs a lighter cream or white so surfaces still separate by a tone step; `#F0D2A8` itself for washes (table header, selected/hover rows, badges) where it fits. Text ink becomes a warm near-black (brown-tinted), secondary text a warm grey; both ≥4.5:1 on their grounds. Links/accent: a warm red/brick that harmonises with the bordo (the shop's brand is yellow + red, PRODUCT.md), not blue. State colours stay semantic (green ok, red danger) but tuned warm so they do not clash; danger must stay distinguishable from the bordo brand (e.g. a brighter red for danger, or always paired with its icon + word). Chart: bordo for the current month, a muted tan/brick for previous months. Every token lives in `src/index.css` `@theme`; no hex in components.
- **S2 — Density ("todo está demasiado grande").** Desktop/tablet (≥640px): body 14px, table cells 14px with ~44px rows, secondary 12–13px (never below 12px), page title 22px, KPI figure 24px, panel padding 16px, gaps tighter, buttons 36px tall (icon buttons 36×36), inputs 36–38px tall but **16px font on phones** (iOS zoom). Phones (<640px): keep touch targets ≥44px and inputs 16px; reduce paddings and margins instead. Sidebar 240px with 36px nav items.
- **S3 — Icon-only row actions.** In the purchases table, "Editar" and "Anular" become icon buttons like the eye (pencil, ban/void icon), each with `aria-label` naming the purchase ("Editar compra N.º 000123", "Anular compra N.º 000123") and the existing Tooltip on hover/focus. Anular keeps the danger colour on its icon and keeps the confirmation step. The detail dialog footer keeps words. Update PRODUCT.md's accessibility line accordingly (owner decision, L1).
- **S4 — Real mobile-first lists.** Below 640px the purchases table must not render as a stack of label/value cards. Each purchase is one compact row-card: first line N.º + fecha on the left, total on the right (prominent); second line proveedor · "3 ítems" and the status badge; actions as a row of the three icon buttons (44px touch). Same idea for insumos: name + cost per kg/l/u on one line, unidad + "actualizado" on the second. KPI grid on phones: 2 columns, compact.
- **S5 — Purchase form items.** When "Agregar ítem" is disabled because every supply is already used, show a short helper next to it: "Ya usaste todos los insumos cargados. Creá uno nuevo en Insumos." (link). When only one item is left, the remove control is disabled with a tooltip/title "Una compra necesita al menos un ítem". Item rows denser: on ≥640px one line per item (insumo, cantidad, unidad, costo, remove icon button).
- **S6 — Professional feel.** Consistent 8px radius on panels/dialogs, 6px on controls; subtle shadows only on dialogs/popovers; hover states on rows; focus ring in the accent; tabular numerals for money; table header in uppercase 11–12px tracking (allowed in this app per DESIGN.md) on the pastel wash; sidebar active item with a lighter bordo fill and a left accent; login screen in the new palette (bordo panel with the shop name "La Casa de las Empanadas" as the visible title and "Empanadas Ops" as the small product name).
- **S7 — Shop name.** The sidebar product block shows "La Casa de las Empanadas" (with initials badge "CE") and subtitle "Gestión del local"; document title "La Casa de las Empanadas · Gestión".
- **S8 — No regressions.** All flows work (login/logout, insumos create, compras list/filters/paginator/detail/new/edit/void, owner-only gating, example-data badges). `npm run lint` and `npm run build` green. No horizontal overflow at 390px. Contrast ≥4.5:1 for text, ≥3:1 for UI borders that carry meaning.
- **S9 — Docs.** Update DESIGN.md tokens/colours/density/components and `.impeccable/design.json` to match what is built.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S9 | worker | done | next commit |
| T2 | browser check 1440/768/390, fixes, changelog | parent | done (favicon fixed) | next commit |

## Log

- **L1 (user):** "No puedo agregar ni quitar item de la compra, ademas si vas a hacer los botones editar y anular no hace falta escribirlo. Por otro lado siento que todo esta demasiado grande, ademas estan teniendo en cuenta que sea mobile first?"
- **L2 (parent):** add/remove items reproduced as WORKING in the current code (1→2→1 new, 3→4→3 edit); the controls are disabled by design (all supplies used / last item) with no explanation → S5.
- **L3 (user):** "quiero que gastes lo que queda de tokens de sesion en mejorar visualmente el proyecto, hacerlo mas profesional, con un feel mejor. Ademas quiero que pruebes poner para la barra horizontal que actualmente es azul y similares este bordo o similar #541203 y para el fondo y etc un pastel parecido a este F0D2A8."
