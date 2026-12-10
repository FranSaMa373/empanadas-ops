---
name: La Casa de las Empanadas · Gestión
description: A classic ERP panel in the shop's warm palette. Light cream sidebar, warm pastel page, cream bordered panels, tables, bordo only for the primary action and the current page, one brick accent. Dense with a mouse, touch-sized on touch screens.
colors:
  page: "#faf0e2"
  panel: "#fffcf7"
  wash: "#f6e3c8"
  pastel: "#f0d2a8"
  ink: "#2b1910"
  soft: "#6a5244"
  bordo: "#7a1c08"
  bordo-strong: "#541203"
  accent: "#9a3412"
  accent-wash: "#f9e3d8"
  rail: "#541203"
  rail-ink: "#fbefe2"
  rail-soft: "#e6c3ab"
  rail-line: "#7d3220"
  rail-active: "#74230f"
  line: "#ebdcc6"
  line-strong: "#9c8170"
  ok: "#2e6a2c"
  ok-wash: "#e5efda"
  danger: "#c8241c"
  danger-wash: "#fde7e2"
  tan: "#b07f5b"
  mark: "#ffe48a"
  focus: "#9a3412"
typography:
  display:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.5rem"
    fontWeight: 600
    lineHeight: 1.25
    letterSpacing: "-0.025em"
    fontFeature: "tnum"
  headline:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.375rem"
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: "-0.025em"
  title:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1rem"
    fontWeight: 600
    lineHeight: 1.4
  body:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.875rem"
    fontWeight: 400
    lineHeight: 1.5
  secondary:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.8125rem"
    fontWeight: 400
    lineHeight: 1.45
  label:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.75rem"
    fontWeight: 600
    lineHeight: 1.4
    letterSpacing: "0.05em"
  input:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.875rem (1rem on touch screens)"
    fontWeight: 400
    lineHeight: 1.4
rounded:
  control: "0.375rem"
  panel: "0.5rem"
  full: "9999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
components:
  button-primary:
    backgroundColor: "{colors.bordo}"
    textColor: "#ffffff"
    rounded: "{rounded.control}"
    padding: "4px 12px"
    height: "36px (44px on touch screens)"
  button-primary-hover:
    backgroundColor: "{colors.bordo-strong}"
  button-secondary:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "4px 12px"
    height: "36px (44px on touch screens)"
  button-secondary-hover:
    backgroundColor: "{colors.wash}"
  button-icon:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    size: "36px × 36px (44px × 44px on touch screens)"
  button-danger:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.danger}"
    rounded: "{rounded.control}"
    padding: "4px 12px"
    height: "36px (44px on touch screens)"
  button-danger-hover:
    backgroundColor: "{colors.danger-wash}"
  button-danger-quiet:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.danger}"
    borderColor: "{colors.line-strong}"
    rounded: "{rounded.control}"
  button-rail:
    textColor: "{colors.rail-ink}"
    rounded: "{rounded.control}"
    padding: "4px 12px"
    height: "36px (44px on touch screens)"
  input:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    typography: "{typography.input}"
    rounded: "{rounded.control}"
    padding: "0 10px (0 12px on touch screens)"
    height: "36px (44px on touch screens)"
  nav-link:
    textColor: "{colors.soft}"
    rounded: "{rounded.control}"
    padding: "0 10px"
    height: "44px"
  nav-link-active:
    backgroundColor: "{colors.wash}"
    textColor: "{colors.bordo}"
  panel:
    backgroundColor: "{colors.panel}"
    rounded: "{rounded.panel}"
    padding: "16px (12px below 640px)"
  kpi:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
    padding: "16px (12px below 640px)"
  table-header:
    backgroundColor: "{colors.pastel}"
    textColor: "{colors.soft}"
    typography: "{typography.label}"
    padding: "8px 12px"
  table-cell:
    typography: "{typography.body}"
    padding: "12px"
    height: "~45px"
  badge-ok:
    backgroundColor: "{colors.ok-wash}"
    textColor: "{colors.ok}"
    rounded: "{rounded.full}"
    padding: "2px 8px"
  badge-voided:
    backgroundColor: "{colors.wash}"
    textColor: "{colors.soft}"
    rounded: "{rounded.full}"
    padding: "2px 8px"
  badge-example:
    backgroundColor: "{colors.pastel}"
    textColor: "{colors.bordo}"
    rounded: "{rounded.full}"
    padding: "2px 8px"
  dialog:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
  tooltip:
    backgroundColor: "{colors.ink}"
    textColor: "#ffffff"
    rounded: "{rounded.control}"
    padding: "4px 8px"
  changed-mark:
    backgroundColor: "{colors.mark}"
    textColor: "{colors.ink}"
    rounded: "0.125rem"
    padding: "0 6px"
  alert:
    backgroundColor: "{colors.danger-wash}"
    textColor: "{colors.danger}"
    rounded: "{rounded.control}"
    padding: "10px 12px"
---

# Design System: La Casa de las Empanadas · Gestión

This records what is built in `frontend/src` (tokens in `frontend/src/index.css`, components in `frontend/src/shared/ui`, shell in `frontend/src/app/AppLayout.tsx`). The frontmatter is normative (machine-readable design tokens). The product context it serves is in [product.md](product.md). The shop is **"La Casa de las Empanadas"** and that is the name the screens show; "Empanadas Ops" is the working name of the system and appears only as the small product name on the connection-error screen. Redesign v3 replaced the navy/blue palette with bordo and a warm pastel, and made the panel denser; the direction B redesign then made the shell light (cream sidebar and top bars) and kept bordo for the one primary action and the current page.

## Overview

**Creative North Star: "The Back-Office Ledger"**

A classic ERP panel: a light cream sidebar with grouped navigation, a warm pastel page, and cream panels with a 1px border and a small radius. Everything is a table, a KPI panel or a dialog. It is plain on purpose: the owner already knows how an ERP reads, so the screen should look like the tools they expect, with Inter at ordinary business sizes. The warm palette evokes the shop's yellow-and-red brand without using it literally.

**Density.** Mobile-first. From 640px the panel is compact: body and table cells 14px, secondary text 12–13px (never below 12px), page title 22px, KPI figure 24px, panel padding 16px. Control size follows the pointer, not the width: with a mouse, buttons, icon buttons, fields and sub-tabs are 36px and field text is 14px; on touch screens (coarse pointer: phones and tablets) they are 44px and field text is 16px, so iOS never zooms. Below 640px body text is 15px and space is saved on paddings and margins instead.

Statuses are a pill with a dot and a word, never colour alone.

Product rules that shape the UI: only real data is shown (no invented numbers, no controls that do nothing; stock is the backend's ledger balance, an item that never moved shows 0); an edited purchase looks like the same purchase (it keeps the code of its first version, "CO-12", shows no "Editada" badge and no earlier versions); an edit saved without changes sends nothing and just closes; voided purchases are hidden until the Estado filter asks for them.

**Key Characteristics:**
- A light cream sidebar (foldable to its icons on desktop) with group labels, the current page as a Wash-filled bordo link, the profile at the foot (the alias with the role under it, a link to Mi cuenta; then the owner's Configuración gear and the Salir icon); a breadcrumb top bar on desktop; a light top bar with the ☰ below 1024px.
- Warm pastel page, cream bordered panels, 1px lines, no shadow on panels.
- Inter Variable only; tabular numerals on money, quantities and dates.
- KPI panels, tables with uppercase column headers on the pastel wash, icon-only row actions, a paginator under paged tables, and a read-only detail dialog.
- **Column order, the same in every table:** identity on the left, at most the code and the name; the name column takes all free width, so every other column packs to the right edge and is right-aligned. From the right edge inwards: actions, status, dates, money, then other data (unit, ingredients, items). Headers are short and assume the obvious: "Costo", not "Costo actual"; "Actualización" for the date of the last change. Every date reads "06/11/2026" (two-digit day and month, four-digit year; with the time: "06/11/2026, 3:05 p. m."). Dates in tables show the day only; the time lives in the record's details (the supply detail dialog) or, in the stock ledger, in a hover/focus hint on the date. In code: `lado="identidad" | "principal"` on `Cabecera`/`Celda`, everything else defaults to the right. A sortable header always shows its arrow after the label; in right-aligned columns the arrow hangs into the gap between columns so the label still lines up with the values; a cell never repeats its header ("2", not "2 ítems").
- Real phone lists: below 640px each record is one compact row-card, not a label/value stack.
- Create and edit happen in route-driven dialogs; filters live in the URL.
- Highlighter yellow only for a cost that changed since the last visit.

## Colors

A warm palette: bordo, one brick accent, cream and pastel neutrals with a brown cast, warm green and a brighter red for status, yellow for "changed". Contrast ratios below are computed WCAG 2 ratios.

### Primary
- **Bordo** (#7a1c08, white on it 10.5:1): primary buttons, the current sidebar link's text and icon, the count badge on Filtros, the current month's bar in the chart, the "Datos de ejemplo" text, caret and native control accent. **Bordo Strong** (#541203, white 14.3:1) is its hover/active state and the same hue as the rail.
- **Brick Accent** (#9a3412; 7.1:1 on panel, 6.5:1 on page, 5.0:1 on pastel): links ("Ver todas", "Creá uno nuevo en Insumos."), KPI and empty-state icons, the focus ring and the focused field border. **Accent Wash** (#f9e3d8) is reserved for light accent fills.

### Secondary
- **Status Green** (#2e6a2c) on **Green Wash** (#e5efda), 5.5:1: the "Vigente" and "Ingreso" pills only.
- **Danger Red** (#c8241c; 5.5:1 on panel, 4.8:1 on Danger Wash #fde7e2): errors, Anular, alerts. It is a brighter, cooler red than the bordo, and it always comes with its icon and a word or an accessible name, so danger never reads as brand.

### Tertiary
- **Highlighter** (#ffe48a, ink on it 13.4:1): a supply cost not yet seen by the user, and text selection. Always under dark ink, always with a text cue ("Cambió desde tu última visita").
- **Tan** (#b07f5b, 3.4:1 on panel as a non-text mark): previous months in the chart.

### Neutral
- **Page** (#faf0e2): content ground, a light tint of #f0d2a8. **Panel** (#fffcf7): panels, tables, dialogs, inputs (a tone step lighter than the page). **Wash** (#f6e3c8): hover fills (row hover at 45%), disabled fields, skeletons, the voided pill. **Pastel** (#f0d2a8): table header, the "Datos de ejemplo" badge and the round initials avatar in the sidebar's foot.
- **Ink** (#2b1910; 14.9:1 on page, 16.4:1 on panel, 11.6:1 on pastel): body text. **Soft Ink** (#6a5244; 6.4:1 on page, 7.1:1 on panel, 5.8:1 on wash, 5.0:1 on pastel): secondary text, column headers, captions.
- **Line** (#ebdcc6): panel borders and row dividers (decorative). **Line Strong** (#9c8170; 3.6:1 on panel, 3.2:1 on page): control borders, dashed empty-state border, scrollbar thumb.
- **Rail** (#541203), **Rail Ink** (#fbefe2, 12.7:1), **Rail Soft** (#e6c3ab, 8.7:1 on rail, 6.4:1 on Rail Active), **Rail Line** (#7d3220), **Rail Active** (#74230f, Rail Ink 9.3:1 and white 10.6:1 on it): the dark surface family. Since the shell became light they are used only by the connection-error screen's header and the `Logo` ring; the `rail` button variant is kept for a bordo surface.

### Named Rules
**The Highlighter Rule.** Yellow means "this cost changed since you last looked" and nothing else.
**The One Accent Rule.** Bordo acts, Brick links and marks; there is no third brand colour. Green and red are status only, and red is never used without its icon and word.
**The Contrast Floor Rule.** Text is at least 4.5:1; control borders use Line Strong (≥3:1), not Line.

## Typography

**Font:** Inter Variable (fallback `ui-sans-serif, system-ui, sans-serif`), from `@fontsource-variable/inter/wght.css`. The only face; no condensed width.

**Character:** neutral business sans. Hierarchy comes from size and weight (400 body, 600 for everything that leads), not from a second face.

### Hierarchy
- **Display / KPI figure** (600, 24px from `sm`, 18px on phones, tracking -0.025em, tabular). The dialog total is 24px too.
- **Headline / page title** (600, 22px from `sm`, 18px on phones, tracking -0.025em): the page `h1`; the dialog title is 18px (`text-xl`, 600).
- **Title** (600, 16px): panel titles ("Gasto por mes", "Últimas compras", "Ítems de la compra"), empty-state titles.
- **Body** (400, 14px from `sm`, 15px on phones, 1.5): running text, table cells, buttons (600), nav links (500), alerts.
- **Secondary** (400, 13px): descriptions, field labels (600), hints, errors, the breadcrumb, paginator and results summary.
- **Label** (600, 12px, uppercase, tracking 0.05em): table column headers, KPI labels, sidebar group labels. 12px is the smallest size in the system; pills, tooltips and captions use it in sentence case.
- **Input** (400, 14px with a mouse, 16px on touch screens): every field, select and date input.

Scale tokens: xs 0.75rem, sm 0.8125rem, base 0.875rem, lg 1rem, xl 1.125rem, 2xl 1.375rem, 3xl 1.5rem, input 1rem. Chart axis and value text is 12px.

### Named Rules
**The Tabular Money Rule.** Every peso amount, quantity, count and date uses `font-variant-numeric: tabular-nums` (utility `dinero`).
**The 12px Floor Rule.** No text is smaller than 0.75rem; on touch screens inputs are never smaller than 1rem.

## Layout

Mobile-first: phones are styled first, then `sm` (640px), `lg` (1024px) and `xl` (1280px). From 1024px a fixed 192px sidebar on the left (64px when folded to its icons) and a sticky 48px top bar (breadcrumb) over the content; the content column is centred at `max-width: 80rem` with padding 12px (phones), 24px (`sm`), 32px (`lg`), offset by the sidebar's width. Below 1024px the sidebar becomes a drawer opened from a sticky light top bar that carries an icon-only Menú (☰) button and the shop block. Spacing is Tailwind's 4px base; KPI and panel grids use 8px gaps on phones and 12px from `sm`; KPI rows have a 16–20px bottom margin, the page header 16–20px.

Page rhythm: breadcrumb (desktop), then a page header (title and one-line subtitle at left; on the right a secondary "Filtros" button and the primary "+ Nueva compra" / "+ Nuevo insumo"; stacked on phones), then KPI panels, then the filter bar when open, then the results summary when filters are active, then the list. Inicio (owner) is KPIs, then a two-column grid at `xl` (chart 3fr, last purchases 2fr). KPI grids are 2 columns from phones (compact: 12px padding, 18px figure, no icon), 4 (or 3) at `xl`.

Lists are real tables from 640px. Below 640px Compras and Insumos render a phone list instead (`ListaMovil`, one compact row-card per record, no horizontal scroll); other tables (the items of a purchase detail) stack each row as label/value blocks. Dialogs are a centred panel (max 32rem, or 48rem for purchase dialogs) from 640px and a full-screen sheet below.

## Elevation & Depth

Flat. Borders do the work; depth is a 1px Line border on cream over the warm page. Only floating surfaces cast a shadow.

### Shadow Vocabulary
- **Popover** (`box-shadow: 0 4px 12px -2px rgb(43 25 16 / 0.22)`): tooltips.
- **Dialog** (`box-shadow: 0 24px 48px -12px rgb(43 25 16 / 0.4)`): the modal dialog, over a backdrop of Ink at 50%.
- The mobile drawer scrim is Ink at 50% (`bg-ink/50`).

### Named Rules
**The Flat Panel Rule.** A panel is cream, 1px Line, 8px radius, no shadow. Never nest a panel inside a panel; inside a panel use dividers or a Page-tinted block (the detail dialog's data grid).

## Shapes

Small and plain: panels, tables and dialogs 8px (`--radius-panel`); buttons, fields, nav links, tooltips and the avatar/initials tiles 6px (`--radius-control`); pills and the filter count badge fully round; chart bars 3px; the highlighter mark 2px. Empty states use a 1px dashed Line Strong border.

## Components

### Buttons
- **Shape:** 6px radius, padding 4px 12px, 14px semibold, icon (16px) plus word with 6px gap. Every variant is at least 36px tall with a mouse and 44px on touch screens. **Icon buttons** (`icono` prop) are square: 36×36 with a mouse, 44×44 on touch screens, with an 18px icon and a required `aria-label`.
- **Primary:** Bordo fill, white text. **Secondary:** cream with Line Strong border. **Ghost:** transparent, ink. **Danger:** cream with Danger border and text. **Danger quiet:** Line Strong border with a Danger icon, for the Anular row action. **Rail:** transparent with Rail Line border, for the bordo surfaces.
- **States:** hover and active go to Bordo Strong (primary), Wash (secondary, ghost), Danger Wash plus Danger border (danger, danger quiet), 10% white (rail), over 150ms. Disabled and `aria-disabled`: 50% opacity, `not-allowed`. Pending buttons change their label ("Guardando…", "Anulando…") and disable. Links styled as buttons (`ButtonLink`) share the classes.

### Fields
- **Style:** `Input` and `Select`: 36px high with 10px side padding and 14px text with a mouse; 44px, 12px and 16px on touch screens. Cream, 1px Line Strong border (Soft on hover), 6px radius. Label above, 13px semibold; hint or error below, 13px.
- **Focus:** border becomes Brick plus the global 2px focus ring (Brick, 2px offset; Rail Ink on bordo surfaces).
- **Error / Disabled:** `aria-invalid` gives a Danger border and a Danger message linked by `aria-describedby`; disabled is Wash fill with Soft text.

### Navigation (shell)
- **Sidebar:** fixed 192px from 1024px, Panel background with a 1px Line right border. On desktop it folds to a 64px icon rail with a quiet icon-only control in the brand row ("Plegar menú" / "Desplegar menú"); the choice is kept in this browser, and folded links show their name as a tooltip. Shop block at top (28px mark, a placeholder that reuses the favicon drawing, and "La Casa de las Empanadas" semibold 13px Ink, may wrap to two lines; folded, only the mark), then grouped nav: a group label (12px medium Soft, shown only for groups with more than one link; folded, a divider) over its links ("General": Inicio; "Atención", the counter, for staff and owner: Pedidos (Reloj icon); "Gestión": Productos, Catálogo (Moneda icon), Insumos, Compras, Finanzas (Balanza icon; S14: one entry for the money, with the sub-tabs Cierre de caja and Equilibrio), owner-only (menu groups follow how the owner thinks about the work, not the backend modules); groups with no visible links disappear, so an employee sees General and Atención). Groups, the Configuración destination and breadcrumbs live in `app/navegacion.tsx`; a link can bring its own `activa` rule (Pedidos, `/pedidos`, stays lit on its dialog `/pedidos/nuevo`; Finanzas, `/finanzas`, on both its tabs). Links: 44px rows, 10px padding, 18px icon plus 14px label; default medium Soft, hover Page fill and Ink; **active is a Wash fill with semibold Bordo text**. **At the foot, the profile** (S11, L13; S5 of the users feature), above a 1px Line divider: the profile is the link to **Mi cuenta** (`/cuenta`): a 32px round Pastel avatar with Bordo initials, the alias (semibold 13px) and the role "Dueño" / "Empleado" below it (12px Soft) when different; Wash fill while there. Under it, the **Configuración gear** (owner-only, a link to `/configuracion`, Wash and Bordo while there) and the **Salir** icon (logout). Both are icon-only (44px, 18px icon, Soft, hover Wash): their names are the `aria-label` and a tooltip, never a visible word. Salir is disabled offline ("Salir (sin conexión, esperá a que vuelva)") and asks before discarding board moves not sent yet. There is no separate "Configuración" text entry. The same foot is in the phone drawer.
- **Breadcrumb:** desktop 48px top bar on Page, `ol` with "/" separators, e.g. "Gestión / Compras" ("Gestión / Insumos / Movimientos" on a sub-tab, "Atención / Pedidos / Tomar pedido", "Gestión / Finanzas / Equilibrio", "Configuración / Usuarios", "Mi cuenta"); the last item is 14px semibold Ink with `aria-current="page"`, earlier ones 13px Soft. Derived from the URL. At the bar's right: the offline notice, the sound control and **"Ir a…"** (Ctrl/⌘ K), a small combobox that only jumps between the screens the user can open (it searches nothing on the server).
- **Offline notice and sound control** (in both top bars): offline, an `aviso` pill "Sin conexión, datos de 20:41" (when the newest data arrived), plus "N cambios por enviar" (12px semibold Soft) while board moves made offline wait to be sent. The sound control is an icon-only mute toggle ("Silenciar avisos" / "Quitar silencio"); while the browser still blocks audio, an Accent Wash "Activar sonido" button sits beside it.
- **Sub-tabs** (`SubPestanias`): a section with more than one screen ("Insumos | Movimientos", "Productos | Movimientos", "Márgenes | Tarifas | Combos | Cotizar" under Catálogo, "Cierre de caja | Equilibrio" under Finanzas, "Negocio | Pedidos | Costos fijos | Usuarios" under Configuración) shows them under the page header. Each tab is a route, so they are links in a `<nav>` with an accessible name ("Secciones de Insumos"), not an ARIA tablist; the current one has `aria-current="page"`, Ink text and a 2px Bordo underline, the others Soft with a Line Strong underline on hover. 36px tall with a mouse and 44px on touch screens, 14px semibold, over a 1px Line rule. A tab can claim the routes of its dialogs (`/insumos/nuevo` keeps "Insumos" current). Filters are not carried between tabs: each keeps its own URL query.
- **Below 1024px:** sticky light top bar (Panel, 1px Line bottom border) with an icon-only Menú (☰) button (`aria-label="Menú"`), the shop block, the offline notice and the sound control; the button opens the same sidebar as a drawer (256px, max 85vw, 200ms slide, with its own icon-only "Cerrar menú" X). While open it is a modal dialog: focus moves in and is trapped, Esc and scrim click close it, it closes on navigation, body scroll is locked, focus returns to Menú; closed, it is `inert`. `theme-color` is still the rail bordo (#541203).
- A "Saltar al contenido" skip link (Bordo) appears on focus.
- **Document title:** "La Casa de las Empanadas · Gestión".

### Login
One centred column on Page (max 24rem): the `Logo` (44px), the title `h1` **"La Casa de las Empanadas"** (18px phones, 22px `sm`) and the Soft line "Ingresá con tu cuenta del local."; then a cream panel with the form (Email, Contraseña and the full-width primary "Ingresar"); and a 12px Soft footer line "Gestión del local: compras, insumos y costos.". The connection-error screen ("No se pudo conectar" with "Reintentar") is a cream panel with a Rail header carrying the shop name and "Empanadas Ops".

### Page header and filters
- `PageHeader`: `h1` 18/22px, one-line subtitle in Soft 13px, actions at right (stacked under the title on phones).
- **Filtros button** (secondary, `aria-expanded`): shows or hides the filter bar; with active filters it shows a round Bordo count badge (with screen-reader text "activo/activos"). The bar is a Panel (12/16px padding) with a 1–2–4 column grid of fields.
- **State lives in the URL query** (Compras: `q`, `desde`, `hasta`, `estado`, `orden`, `pagina` (1-based in the URL); Insumos: `q`, `unidad`, `costo`, `estado`, `orden`; Productos: `q`, `estado`, `orden`, `pagina`; Movimientos: `item`, `movimiento`, `origen`, `orden`, `pagina`). `orden` is not a filter: it is not counted on the Filtros badge and "Limpiar filtros" keeps it; Compras filters and the page are sent to the API (server-side); Insumos still filters client-side. The bar starts open when the URL already carries filters.
- **Results summary** (only with active filters): "Mostrando N de M compras" and a ghost "Limpiar filtros".
- **Filtered-empty state:** "Ninguna compra coincide con los filtros" / "Ningún insumo coincide…" with a "Limpiar filtros" button.

### KPI panels
`Kpi`: Panel (12px padding on phones, 16px from `sm`) with a 12px uppercase Soft label, a Brick icon at top right (18px, decorative, hidden on phones), an 18/24px semibold tabular figure, and one 12/13px Soft line of real context. Only values computed from the loaded API data are shown; a comparison appears only when there is data to compare ("Sin gasto el mes anterior para comparar" otherwise). Compras: gastado este mes (with % vs previous month, arrow icon plus signed number), compras este mes, proveedores este mes, última compra (date, total and supplier). Insumos: activos, sin costo cargado, costos actualizados (last 7 days). Inicio: gasto del mes, compras del mes, insumos sin costo.

### Tables
- **Panel wrapper:** cream, 1px Line, 8px radius, no shadow, `overflow-x: auto`: when the columns do not fit, the table scrolls inside its panel instead of cutting the right-hand columns. A sortable right-aligned last column gets extra right padding (header and cells) so its hanging arrow fits. `soloEscritorio` hides it below 640px when the screen renders its own phone list.
- **Sortable header** (`CabeceraOrdenable`): the label and a 14px arrow at its right are one real `<button>` inside the header cell (4px vertical padding instead of 8px, Wash hover, Ink text while it sorts). The column that sorts the list shows ↓ (descending, "de mayor a menor") or ↑; the other sortable columns a neutral double chevron at 60%. The first click on a column sorts it descending, the next one ascending, and it keeps toggling; one column at a time. The cell carries `aria-sort` (`descending` / `ascending` / `none`). The order lives in the URL (`?orden=fecha-desc`, nothing when it is the list's default) and a new order goes back to page 1. Sortable: Compras Código, Fecha, Proveedor, Total (server-side; purchases without supplier last); Productos Producto only (the cost is computed on read, so neither it nor the ingredient count sorts); Insumos Insumo, Costo actual (by the figure shown, per kg/l/u), Actualizado (client-side; supplies without cost or purchases last); Movimientos Origen (by the words shown, A to Z), Cantidad (by size, since it shows no sign), Saldo, Fecha (default: newest first), Tipo (server-side, id as tiebreak). The item and user columns of the ledger do not sort: they are names from other modules, added after the page is read. Stock columns of the lists do not sort. Below 640px there are no headers: the Filtros panel offers the same orders in an **"Ordenar por"** select ("Fecha: más nuevas primero", "Total: de mayor a menor"…), hidden from 640px up.
- **Header cells:** Pastel fill, 12px uppercase semibold Soft, tracking 0.05em, 8px 12px padding, no wrap. Cells: 14px, 12px padding (rows about 45px), vertically centred, row dividers 1px Line; one `tbody` per record; rows get a Wash 45% hover.
- **Compras columns:** Código (the purchase code as the API sends it, `codigoVisible`: "CO-12", prefix and no zero padding; never the id), Fecha, Proveedor, Ítems (count only, Soft: "3 ítems"), Total (right), Estado, Acciones (right). Rows do not expand. The Buscar field also takes a code ("CO-12" or "12"). **Actions are three icon buttons**: eye "Ver detalles", pencil "Editar" and ban "Anular" (Danger quiet, Danger icon). Each has an `aria-label` naming the purchase ("Ver detalles de la compra CO-123", "Editar compra CO-123", "Anular compra CO-123") and a dark tooltip on hover and focus ("Ver detalles", "Editar", "Anular"; "Anulando…" while pending). Anular keeps its confirmation. Voided rows only get the eye. The actions cell has 4px vertical padding so the 36px buttons keep the row at about 45px.
- **Compras below 640px:** a `ListaMovil` panel; each purchase is one row-card: "CO-123 · 02/11/2026" on the left and the total (16px semibold) on the right; then "Proveedor · 3 ítems" (Soft 13px, truncated) and the status pill; then the three 44px icon actions in a row, aligned left so their tooltips stay inside the screen.
- **Paginator:** under the list, "Mostrando 21–40 de 47 compras" (`aria-live`), "Anterior" / "Siguiente" (`aria-disabled` at the ends so focus is kept) and "Página 2 de 3". Hidden when everything fits in one page. While the next page loads, the previous one stays on screen dimmed to 60% (`aria-busy`).
- **Detail dialog** (`/compras/:id`, route-driven like the other dialogs): read-only; title "Compra CO-123" with date and supplier; a definition grid on a Page-tinted block (Fecha, Proveedor, Estado, Cargada el, Origen); the items table (insumo, cantidad in kg/l/u, costo del ítem, costo unitario per kg/l/u with the per-g detail), stacked label/value below 640px; footer with the total first, then "Editar" with its word (only if vigente) and "Cerrar".
- **"Datos de ejemplo" badge:** a quiet pill (12px semibold, sentence case, Bordo on Pastel, 7.3:1) on every KPI panel or chart that shows fixed example figures. Required while the metrics endpoint does not exist ([product.md](product.md), Evidence on Hand); remove the badge and the figures together.
- **Insumos columns:** Insumo, Stock (right, tabular, in kg/l/u like the ticket: "1,5 kg", "250 g"; "—" while it loads), Costo actual (right; main figure plus per-g/ml detail in Soft 12px), Actualizado, Acciones (right). No Unidad column: the stock already carries the unit, and a "Gramos" column next to "58 kg" read as a contradiction; the base unit is in the detail dialog. Stock comes from one batch call for every supply; a supply that never moved has 0. **Actions are icon buttons** like Productos: eye "Ver detalles" (opens `/insumos/:id`), pencil "Editar" (opens `/insumos/:id/editar`), tray-out "Egresar" (opens `/insumos/:id/egresar`; `aria-disabled` with the tooltip "Sin stock para egresar" at 0) and, for an active supply, ban "Desactivar" (Danger quiet, with a confirmation that explains nothing is deleted); for an inactive one, an undo arrow "Reactivar" (secondary, no confirmation). Accessible names name the supply ("Ver detalles de Queso", "Editar insumo Queso", "Desactivar insumo Queso", "Reactivar insumo Queso"); tooltips "Editar", "Desactivar", "Reactivar" ("Desactivando…" / "Reactivando…" while pending). Inactive supplies are hidden until the Estado filter (Activos / Inactivos / Todos) asks for them; then the row is muted like a voided purchase (Page ground, Soft text) with an "Inactivo" pill after the name. KPIs count active supplies only. When every supply is inactive the default view shows "No hay insumos activos" pointing to the Estado filter. A supply with an unseen cost change has the figure on Highlighter and the line "Cambió desde tu última visita".
- **Productos columns:** Producto, Stock (right, "60 u"; one batch call for the page's products), Costo unitario, Acciones. The create and edit dialogs carry "Nombre corto (comanda)" (optional, up to 12 characters; empty prints the name). A secondary "Orden en la comanda" page action opens a dialog listing the active products in their comanda order, to move up and down and save at once. Actions: eye "Ver detalles", pencil "Editar" (name, tarifa and stock count), tray-in "Ingresar stock" (`aria-disabled` without a recipe, tooltip "Cargale una receta para ingresar stock"), tray-out "Egresar" (disabled at 0 like supplies), then Desactivar / Reactivar. Phone row-cards add "Stock 60 u" as their second line.
- **Catálogo columns** (four sub-tabs, all with the title "Catálogo"). **Márgenes** (`/catalogo`): Producto, Tarifa, Precio, Costo, Margen, Margen docena, Acciones (pencil "Cambiar tarifa", opens `/catalogo/productos/:id/tarifa`); active products only. A margin is never a number over a missing price or a partial cost: it says "Sin precio", "Sin receta" or an "Incompleto" `aviso` pill with a tooltip; a negative margin is Danger. While Común has no price, a card above the table says so with "Ponerle precio". Phone row-cards: name and margin, then tarifa and price. **Tarifas**: Tarifa (Común carries "(por defecto)" in Soft), Unidad, Media docena, Docena (both computed), Acciones (pencil Editar; Desactivar / Reactivar, never on Común); inactive ones behind "Ver inactivas (n)". **Combos**: Combo, Empanadas, Tarifas, Precio, Margen (a range "X a Y", "Sin productos" or the "Incompleto" pill), Acciones (Editar, Desactivar / Reactivar); inactive ones behind "Ver inactivos (n)". **Cotizar**: a form (Combo select, "Sin combo: por unidad" by default; one line per product with its quantity; "N de M empanadas") and, after "Calcular", a table Producto (with its tarifa in Soft), Cantidad, Precio, Subtotal and a total card ("Total con <combo>" and, with a combo, "Por unidad saldría …: el combo ahorra …"). Nothing is saved. The product create and edit dialogs carry a **Tarifa** select (Común first, each option with its unit price or "sin precio").
- **Costos fijos columns** (Configuración > Costos fijos, `/configuracion/costos-fijos`, title "Configuración"; the old `/costos-fijos…` URLs redirect keeping the query): summary cards Por semana and Por mes and the per-category totals above the table; Concepto, Categoría, Frecuencia, Monto (the amount as paid, "desde <fecha>" in Soft below), Por semana, Por mes (semibold), Acciones (eye Ver historial, pencil Editar, Moneda "Cambiar monto", ban Desactivar in danger-quiet; Reactivar on inactive rows); Concepto, Monto, Por semana and Por mes sort by header arrow (default Concepto A–Z) and the Filtros panel (Buscar concepto, Categoría, Frecuencia, Estado Activos/Inactivos/Todos, Ordenar por on phones) filters in the browser with state in the URL, while the cards keep the totals of all active costs and a "Filtrado: $X por semana · $Y por mes" line adds the filtered active ones. The amount field previews "Son unos $X por semana y $Y por mes". Phone row-cards: concept and amount per month, then category, frequency and the amount as paid. **Equilibrio** (Finanzas > Equilibrio, `/finanzas/equilibrio`, title "Finanzas"; `/equilibrio` and `/costos-fijos/equilibrio` redirect keeping the query): read-only cards "Fijos por semana" (link "Ver en Configuración") and "Días por semana" reading "Días que abre: N (según la jornada)" (derived from the week's opening hours, link "Cambiar en Configuración › Negocio"), then the range in dozens per day and per week (only per week, with a note and the same link, when no day opens), each end naming its product, and notes for products that never cover the costs or have no price or cost.
- **Movements ledger** (`/insumos/movimientos`, `/productos/movimientos`, `MovimientosStock`): paginated (20 per page, the Paginador), sortable by its headers (see Sortable header), filtered by item, type ("Ingresos", "Egresos") and origin through the Filtros bar. The header carries **"Nuevo movimiento"** (primary, plus icon) next to Filtros; rows have no actions (movements are immutable). Columns: Insumo/Producto (left), Origen, Usuario, Cantidad, Saldo, Fecha, Tipo (right). Cantidad has **no sign** ("2 kg", "250 g"): the type already says the direction, and "Egreso −200 g" read as a double negative. When the zero floor cut a purchase's undo, a Soft 12px line under it keeps the trace "(se pidió 5 kg; el resto ya se había consumido)". Origen reads "Compra CO-12", "Anulación de CO-12", "Corrección de CO-12" (the code is a Brick link to the purchase detail dialog), "Ajuste", "Producción" (empanadas made, and the supplies they used) or "Manual" (an ingress or egress typed by hand: the type already says which), with the reason (a motivo, or "60 × Carne") on a Soft line below. The Origen filter lists only the tab's origins and names the two manual ones "Manuales (ingresos)" / "Manuales (egresos)", because there they sit side by side. Tipo is a pill: "Ingreso" `ok`, "Egreso" `apagada`; an adjustment is one or the other (origin "Ajuste"). Phone row-cards: item and quantity, then pill, date and "Saldo …", then origin and user.
- **Insumos below 640px:** one row-card per supply: name (semibold, plus the "Inactivo" pill when it applies) on the left and the cost per kg/l/u on the right (with its detail and the changed cue); second line "Gramos (g) · Actualizado 02/11/26 10:30" (or "Sin compras") in Soft 13px; then the 44px icon actions.
- **Voided row:** Page ground, Soft text, struck-through total, "Anulada" pill, only the eye.
- **Status pill** (`Insignia`): fully round, 12px semibold, a 6px dot plus a word. "Vigente" and "Ingreso" are Green on Green Wash; "Anulada", "Inactivo" and "Egreso" are Soft on Wash. "Incompleto" (a cost that cannot be stated yet) and "Insumo inactivo" inside a recipe use the `aviso` tone: Brick on Accent Wash (5.9:1). A cost is never shown as a number unless it is complete.

### Dialogs (create / edit)
- Native `<dialog>` with `showModal()`: focus trapped, the page behind inert, body scroll locked. Opened by routes (`/compras/nueva`, `/compras/:id/editar`, `/insumos/nuevo`, `/insumos/:id/editar`, `/insumos/:id/egresar`, `/productos/:id/ingresar`, `/productos/:id/egresar`…) rendered over the list via `Outlet`, so browser back closes it. Focus goes to the first `[data-autofocus]` control and returns to the trigger.
- **Structure:** header (title 18px semibold, optional Soft 13px description, ghost icon-only X close button, `aria-label="Cerrar"` and a native tooltip, never a visible word), scrollable body (16px padding, 20px side padding from `sm`), fixed footer with actions (stacked, primary last on phones; side by side from `sm`). Panel 8px radius, Dialog shadow, Ink 50% backdrop, 200ms fade-and-drop (`aparecer`). Full-screen sheet on phones (`h-dvh`).
- **Saving an edit without changes** ("Guardar cambios" while the form is not dirty) sends no request and just closes.
- **Supply edit form** (`/insumos/:id/editar`, "Editar insumo Queso"): Nombre and "Se mide en". When the API says `unidadEditable: false` (the supply has a purchase, valid or voided, or a stock movement) the unit select is disabled (greyed) and the sentence under it says why: "No se puede cambiar: este insumo ya tiene compras o movimientos de stock. Si la unidad está mal, creá un insumo nuevo y desactivá este." If the backend still refuses (something changed meanwhile), its message appears in the Alert.
- **Stock count field** (supply and product edit forms): "Stock (g)" / "Stock (empanadas)", prefilled with the current balance, hint "Registrado: 1,5 kg. Si contaste otra cantidad, escribila: la diferencia queda anotada como un ajuste." Saving a different number sends it with the balance seen when the dialog opened; if the balance moved meanwhile the backend's 409 shows in the Alert and the hint moves to the current figure. Name and stock are two requests; an unchanged one is not sent. When both changed, the name is checked first without saving (not blank: "Escribí un nombre."; not taken by another supply/product, case-insensitive: "Ya existe un insumo llamado 'Queso'" under the field), then the **adjustment goes first** (the request that can answer 409) and the name after it, so a failed adjustment saves nothing. If the name still fails after the adjustment, the Alert says "El stock se ajustó y quedó anotado en Movimientos, pero no se guardó el nombre: … Tocá “Guardar cambios” para volver a intentarlo." and the retry only sends the name. Exception: a new unit together with a new stock (only possible while the unit is editable) saves the **supply first** (name and unit), then the adjustment, counted in the new unit (the field label follows the selected unit), because once the supply has a movement the backend no longer accepts a unit change. If the adjustment fails after that, the Alert says "Se guardaron el nombre y la unidad, pero no se ajustó el stock: … Tocá “Guardar cambios” para volver a intentarlo." and the retry only sends the stock.
- **Egresar** (supply or product): "Hay 1,5 kg." then Cantidad (in the base unit g/ml/u, or whole empanadas) and "Motivo (opcional)". A stock that does not cover it is the backend's 409, shown as is.
- **Supply details** (`/insumos/:id`, title = the supply's name): a Page-tinted definition list like the purchase details: "Se mide en" (Gramos (g)…), Stock, Costo (figure plus per-g/ml detail) or "Sin costo todavía", "Costo actualizado" or "Sin compras", Estado (Activo / Inactivo pill). Footer: Cerrar and "Editar" (pushed, so closing the editor comes back here).
- **Nuevo movimiento** (`/insumos/movimientos/nuevo`, `/productos/movimientos/nuevo`, `NuevoMovimientoDialogo`, wide dialog): one **Operación** select on top (Ingreso / Egreso / Ajuste) for the whole list, with a Soft line saying what it does (Ajuste: "Escribí el stock que contaste…"). Then one bordered block per line: the item select (items already chosen in another line are not offered), "Hay 1,5 kg" (the balance frozen when the item was chosen; an Ajuste sends it as `visto`), the quantity with its unit inside the field (g / ml / u; empanadas whole), a trash icon button (disabled on the only line), "Motivo (opcional)" for Ingreso and Egreso, and for an empanada Ingreso the **"Usar insumos actuales"** checkbox, unchecked by default. For an Ingreso, products without recipe stay in the select but disabled with "(sin receta)" and a Soft line says why. "Agregar insumo / producto" adds a line (up to 100). Everything goes in one request, all saved or none: the backend's error names the line ("Línea 2: No hay stock suficiente…") and on a 409 the lines move to the current balances. The row actions (Egresar, Ingresar stock, the stock count when editing) stay.
- **Ingresar stock** (product): Cantidad (whole empanadas) and the checkbox **"Usar insumos actuales"**, unchecked by default, with a Soft line saying what it does; checked, a Page-tinted block lists what the recipe takes for that quantity. If a supply is short the backend's 409 names it, nothing is saved and the form stays so the owner can uncheck and retry.
- **Closing:** Esc, the close button and "Cancelar" all go through the unsaved-changes check; a dirty form asks "Hay cambios sin guardar. ¿Cerrar y descartarlos?". Links that leave the dialog (`puedeSalir()` in `useDialogo`) ask the same question.
- **Purchase form:** supplier and date, then "Ítems de la compra". From 640px each ítem is **one line** (Insumo, Cantidad, Unidad, "Costo del ítem ($)", a 36px trash icon button) under a single row of 12px uppercase column titles; the field labels stay on each control for assistive tech. Below 640px each ítem is a block divided by a line: Insumo, then Cantidad + Unidad, then Costo with the 44px trash button. Then "Agregar ítem" and the running Total (24px semibold tabular) in the footer.
  - **Remove ("Quitar ítem N"):** with a single ítem left it is `aria-disabled` (keeps focus), its tooltip says "Una compra necesita al menos un ítem", and the same sentence is its accessible description.
  - **"Agregar ítem" disabled** (every loaded supply is already used, because a supply can appear only once per purchase): beside it, "Ya usaste todos los insumos cargados. Creá uno nuevo en Insumos." with the second sentence as a link to `/insumos/nuevo` (it asks before discarding unsaved changes).

### Counter screens (Atención)

The counter is a different density from the back office: it is used standing, by older staff, while a customer talks on the phone. Validated with two prototype artboards, 05 "comanda on screen" and 06 "printed comanda on paper" (01–04 were discarded alternatives); the prototype files were design-tool artifacts and are no longer in the repository (they remain in the git history). The panel's 36px rule does not apply here: counter targets are 48–56px and text 15px or larger.

- **Tomar pedido** (`/pedidos/nuevo`, `features/pedidos/toma`): the "Tomar pedido" button of Pedidos opens it as a **large dialog** over the list (`Dialog` `ancho="xl"`, `cabecera={false}`: min(1366px, 100vw − 1rem) × 100dvh − 1rem, no visible header, the title only for screen readers), so the sidebar never squeezes it. A copy of the paper comanda (artboard 05) split in **two steps** (L14: "para que haya menos informacion en pantalla y sea mas claro"). **Head row, both steps:** "Pedido N°" (34px), then the step's block — step 1 a Wash block "Cantidad empanadas: N" (42–48px, `role="status"`) with "N al horno · N fritas"; step 2 the big "Retira" box (the chosen slot, MOSTRADOR or a dashed accent "Falta la hora") — then, right-aligned, the **step indicator** (a Wash pill, the step's `h2`: "Paso 1 de 2 · Gustos" / "Paso 2 de 2 · Retiro y cliente"; focus moves to it when the step changes) and the **X**: the dialog's only close control, 48px, icon only (`aria-label="Cerrar"` and a native tooltip; no "Cerrar" word anywhere). Closing (X, Esc) with counts, name or phone written asks "Hay cambios sin guardar. ¿Cerrar y descartarlos?". **Step 1 · Gustos:** the grid, a status line (help, the last change, stock warnings, or the error when saving or printing failed) and the footer (2px Ink rule): Total (34–40px, `aria-live`), the applied combo ("Se aplicó: … · ahorra $ X", "Por unidad saldría $ Y") with a "Quitar combo" button, and the primary **"Siguiente"** (arrow icon, 56–68px) — blocked (`aria-disabled`) with the accent sentence "Anotá al menos una empanada." until there is one. **The grid:** products in two columns of ceil(n/2) rows (first half top-down, then the rest) in the owner's comanda order; each row is the short name (24px bold, 21px when dense) with the full name in Soft, a stock line, and two counters under the headers "Horno" and "Frita" (20px extra-bold): − button, count, + button, buttons 56px (48px when a column has more than 6 products, as on the artboard). **It never runs over what is below it** (S11): the grid takes the height left between the head and the footer and scrolls on its own (`overflow-y: auto`) when the rows do not fit, with the Horno / Frita heads pinned (`sticky`); the head, status line and footer keep their height, so total, combo and Siguiente stay visible at any product count (checked at 1366×768 with 4, 9, 12, 16 and 24). **The oven count sits in a circle** (3px Ink border when above 0, Line Strong at 0), exactly like the paper; the fried count is plain. A row with empanadas gets a Page tint. The stock line is information, never a block: "Hay mucho: N" (ok), "Hay: N", "Quedan pocas: N" and "Te pasaste por N" (accent), "No hay hoy" / "Anotaste todas" (Soft); it is the backend's balance minus what this order already has. **Step 2 · Retiro y cliente:** "¿A qué hora retira?" with a "Mostrador" button and, to its right, a native select ("Elegí la hora…") with the **5-minute** slots — every 5-minute mark inside today's intervals of the week's opening hours (S15), both ends included, after now, merged with the server's list (at 13:20 with 12:00–14:00 and 19:00–22:00: 13:25 … 14:00, then 19:00 … 22:00) — and beside them "Son las 20:02" (the server's clock); when none are left the select reads "No quedan horarios" and only Mostrador remains. Then Nombre and Teléfono (both with the hint "Opcional"), a Wash summary of step 1 read-only ("N empanadas · N al horno · N fritas", "Total $ X", the combo line), the status line, and the footer: "Volver" (arrow icon and word, back to step 1 keeping everything) on the left and the primary "Imprimir comanda" (Imprimir icon, `Ctrl+P` hint) on the right, blocked with "Falta la hora: elegila en la lista, o Mostrador." until a time or Mostrador is chosen. Ctrl+P prints only from step 2 when it can (on step 1 it does nothing, never the page). **After a successful print the dialog closes** (S13, L15: "si queda abierta parece que algo fallo") and goes back to Pedidos with the same query string, where the confirmation shows; the print queue keeps running on Pedidos underneath. If saving or printing fails, the dialog stays open with the error in an Alert (when the order was already saved: "Se guardó el pedido N° X, pero no se pudo imprimir: … La comanda sale sola en unos segundos.", and the form is emptied so it is never saved twice).
- **Printed comanda** (`features/pedidos/impresion/ComandaImpresa.tsx`, `.cmd-*` in `index.css`): an 80 mm roll (about 72 mm printable), white paper and Ink, Inter, tabular numerals; it is paper, so the 12px floor does not apply to its captions (10–11px). A product name in the grid takes at most two lines, cut with "…" (11px when it has no short name), so it never runs into the H cell. Two copies, each its own page so an auto-cut printer cuts between them: **COPIA LOCAL** and **COCINA** (boxed caption on top). Then the pickup time as the biggest thing ("RETIRA" over 66px digits, or "SIN HORA" over 40px MOSTRADOR), then "N° 41 · María" on one 17px line ("Sin nombre" when empty), then the grid: every active product in two columns with bordered "Gusto | H | F" cells, as the preprinted paper; oven quantities circled, fried plain, blank cells for what was not ordered. The local copy adds phone, date and taken time above the grid, and below it "N empanadas · TOTAL", the combo detail and "A COBRAR AL RETIRAR" (or PAGADO), all compact. The kitchen copy is only time, number and name, a larger grid (40px rows, 23px numbers) and the empanada count. Circles need the thermal printer in graphics mode.
- **Pedidos** (`/pedidos`, the old "Comandas" screen; S13, L18): **a kanban board**. From 640px the page is exactly the window tall and only the columns scroll; it refreshes every 10 s and, live, from other devices over server-sent events. **Header row:** the date and the time of the last update, tonight's figures as three small read-outs, **Abiertos** (neither delivered nor cancelled), **Vendido hoy** (totals not cancelled) and **Por cobrar** (unpaid totals not cancelled, in the alert tone when above 0), then on the right the **"Cancelados"** switch (off by default, with the count in Soft) and the primary **"Tomar pedido"** (plus icon), which opens the order dialog. From 1024px the page title lives only in the breadcrumb. **Notice after printing** (S13 a): under the header, "Pedido N° X impreso para María (local y cocina)." with the stock warnings, dismissed with an icon-only X (`aria-label="Descartar aviso"`). **Board:** one column per state, left to right **Pendiente** (waiting for the printer), **En preparación**, **Para retirar / En camino** and **Entregado** (and **Cancelado** last when the switch is on), each head with a state dot (decorative: the name and the count go with it); the cards stacked top-down in the backend's order (by when they are due); each column scrolls on its own, narrower screens scroll the board sideways, and below 640px the columns stack. **Card:** collapsed by default and opened or closed with a tap: the pickup time large and tabular (or MOSTRADOR), how the order leaves as a small icon, "#41" and a chevron; the name; then the payment pill (icon plus words: "Pagado · MP" ok, "Por cobrar" accent), the empanada count and the total (the combos in its tooltip). Open, it adds the phone as a `tel:` link, the lines "3 Carne · horno" with the oven count in a circle as on the paper, the combos, the stock warnings in an Accent Wash block, and the actions. **Moving:** dragging a card (mouse, or a long press on touch) to any other column forward or back moves it there by chaining the one-step moves (printing first from Pendiente when it was never printed), never out of Entregado or Cancelado and never onto Cancelado; for the keyboard, ONE primary button moves it one column forward — "Imprimir" in Pendiente ("A preparación" when it was already printed and went back), **"Está listo"** in preparation, **"Entregado"** only from Para retirar / En camino — and icon-only buttons with an `aria-label` naming the order and a tooltip: **"Volver a …"** (one column back), Cobrar (opens Mercado Pago / Efectivo / Volver in place) or Anular cobro once paid, Reimprimir (after the first print) and Cancelar (Danger quiet, with a confirmation; only unpaid and not delivered). A cancelled card has no actions. **Offline**, moves are queued and shown in their new column; the first print of an order needs the connection and says so, and a queued move the server refused later shows on the board as a dismissible notice with the order and the server's message.
- **Cierre de caja** (Finanzas > Cierre de caja, `/finanzas/cierre`, owner-only, title "Finanzas" with the sub-tabs; `/finanzas` and the old `/pedidos/cierre` redirect keeping the query): a date field (today by default), KPI panels Esperado Mercado Pago, Esperado efectivo and Total esperado, orders per state and the unpaid ones, then "Lo que contaste" (Contado Mercado Pago, Contado efectivo, each with its live "Diferencia") or, once saved, "Caja cerrada" with a table Esperado / Contado / Diferencia per method. Closing is final, so "Cerrar caja" first opens a confirmation dialog: "El cierre es definitivo…", the unpaid active orders (N°, name, total) if any, and Esperado / Contado / Diferencia per method; actions "Volver" (focused) and "Cerrar caja".
- **Configuración** (`/configuracion`, owner-only; title "Configuración", sub-tabs "Negocio | Pedidos | Costos fijos | Usuarios"): the shop's basic settings gathered in one place, each still owned by its module. **Negocio** shows one card, "Horario de la jornada" (S15): its h2, a Soft line, then the week as 7 rows (Lunes … Domingo; the day name, then its intervals as "desde – hasta" time inputs in **5-minute** steps, each followed by an icon-only trash "Quitar horario", and an icon-only "+" "Agregar horario" at the end of the row; a day with none reads "Cerrado" in Soft). Icon buttons carry aria-labels such as "Agregar un horario al martes" and a tooltip, never a visible word. Below, the derived "Abre N días por semana" (semibold, live as rows change) and one primary "Guardar" for the whole week (`PUT /api/pedidos/configuracion`; "Guardando…", then "Guardado. Abre N días por semana."; the backend's Spanish message is shown as an Alert). There is no separate "Días que abre" setting: it is derived. **Pedidos** (`/configuracion/pedidos`) holds "Aviso antes del retiro (minutos)": how many minutes before the pickup time the sound alert plays, saved on this device. **Costos fijos** is the list described under Tables, with its dialogs under `/configuracion/costos-fijos/…`. **Usuarios** (`/configuracion/usuarios`, "Nuevo usuario" as the page action): a table Alias, Email, Rol, Estado, Acciones (a row-card list on phones) with icon-only row actions "Editar alias", "Cambiar rol", "Poner contraseña nueva" and Desactivar / Reactivar, each opening a light dialog under the route; an action that is not allowed stays `aria-disabled` with the reason as its tooltip ("No podés desactivarte a vos mismo", "Tiene que quedar al menos un dueño activo").
- **Mi cuenta** (`/cuenta`, every user, from the profile in the sidebar's foot): title "Mi cuenta" with the email and the role as its description, then two cards: the alias ("Cómo te ve el sistema", "Guardar alias") and the password ("Contraseña actual", "Nueva contraseña", "Repetí la nueva", "Cambiar contraseña"; on success "Contraseña cambiada. Se cerraron tus otras sesiones."). Every new-password field shows the rule as live hints ("10 caracteres", "3 números", "Sin espacios"); they only guide, the backend's message decides.
- **Notice of a comanda that could not be marked:** when the paper came out but the order was no longer printable (409/404), one Alert above the order sheet or the Pedidos list "La comanda N° X salió impresa, pero el pedido ya no estaba para imprimir: …" until "Entendido".

### Chart (Gasto por mes)
SVG bar chart, last 6 months of valid purchases, 220px tall, sized to its container so text stays 12px. Previous months Tan, the current month Bordo (its month label semibold Ink), bars 3px rounded, Line gridlines, compact peso ticks ("$ 1,5 M", tabular), value labels on bars when there is room. `role="img"` with an `aria-label` that lists every month, a legend, and a visually hidden data table (Mes, Gasto, Compras).

### Cards, empty, error, loading
- **Panel / Card:** cream, 1px Line, 8px radius, padding 12px (16px from `sm`).
- **Empty state:** dashed Line Strong border, optional 28px Brick icon, 16px semibold title, a 14px Soft sentence that teaches, and the next action. Left aligned on phones, centred from `sm`.
- **Error:** `Alert` (Danger Wash, Danger border and text, alert icon, 14px) with the backend message and a secondary "Reintentar".
- **Loading:** Wash skeleton blocks with `animate-pulse` inside a `role="status"` region with a screen-reader label.

### Icons
Authored inline SVG, 24px box scaled to 14–18px (16px in text buttons, 18px in icon buttons and nav), a single 1.75 stroke, round caps and joins, `currentColor`, decorative (`aria-hidden`). Set: Inicio, Insumos, Compras, Menú, Cerrar, Salir, Más, Editar (pencil), Anular (ban; also Desactivar a supply), Reactivar (undo arrow), Quitar (trash), Flecha, Abajo, Alerta, Reintentar, Check, Filtros, Sube, Baja, Calendario, Personas, Reloj, Moneda, Ojo, Ingresar (arrow into a tray), Egresar (arrow out of a tray). Icon-only controls always carry an accessible name and, for row and item actions, a visible tooltip. **Universal symbols never carry a visible word next to them** (S11, L13 — the owner asked many times): the X that closes a dialog or the drawer, the Configuración gear, Salir and the Menú ☰ are icon only, with the name as `aria-label` and a tooltip (the shared `Tooltip`, or the native `title` where the shared one would be clipped at the top of a dialog). The set also has Engranaje (gear) and the Siguiente and Volver arrows (those two keep their words: an arrow alone is not universal).

### Motion
Only for state, 150–200ms: colour transitions 150ms (buttons, fields, row hover, tooltip fade); drawer, scrim 200ms; dialog entrance `aparecer` 200ms with `cubic-bezier(0.16, 1, 0.3, 1)` (opacity and a 4px drop). `prefers-reduced-motion: reduce` collapses all animation and transition durations to 0.01ms.

### Theming details
`::selection` is Highlighter on Ink; caret and native control accent are Bordo; link underline offset 3px; scrollbars are thin Line Strong on Page; `color-scheme: light`; `theme-color` #541203. Light only; no dark theme.

## Brand slot

The shop's name is in place ("La Casa de las Empanadas", with the favicon drawing as a placeholder mark); no logo exists yet. The palette evokes the brand's yellow and red through bordo, brick and a warm pastel rather than the literal colours. When the logo arrives:
- **Logo** replaces the placeholder in `public/favicon.svg` and `Logo.tsx`: the favicon drawing is the mark of the shell's shop block (`Marca` in `AppLayout`, sidebar and phone top bar) and `Logo` is used on the login screen.
- **A literal brand colour**, if wanted later, maps onto roles: dominant → Bordo and the Rail family (`--color-bordo`, `--color-bordo-strong`, `--color-rail*`), re-checking Rail Ink and white-on-primary at 4.5:1; accent → Brick (`--color-accent`, also the focus ring) only if it reaches 4.5:1 on Panel and 3:1 as a mark.
- Green, red and Highlighter yellow stay semantic and are not brand-assignable; danger must stay distinguishable from the brand.
- If the brand carries a typeface, it replaces Inter as the one face; keep tabular numerals available for money.
Nothing in components hard-codes a colour; they read the tokens.

## Do's and Don'ts

### Do:
- **Do** keep the ERP structure: grouped light sidebar, breadcrumb, page header with Filtros and one primary action, KPI panels, then a table (a row-card list on phones).
- **Do** style phones first: 44px targets and 16px inputs on touch screens; on phones save space on padding, not on targets.
- **Do** show only real data in KPIs and charts; omit a comparison when there is nothing to compare with.
- **Do** open create and edit in route-driven dialogs with focus trapped, Esc and "Cancelar", an unsaved-changes check, and a full-screen sheet on phones.
- **Do** keep filter state in the URL query and give every filter set a count, "Limpiar filtros" and its own empty state.
- **Do** make an edited purchase look like the same purchase: show its code ("CO-12", from the API), no "Editada" badge, no earlier versions.
- **Do** hide voided purchases by default and show them only through the Estado filter, muted, with the "Anulada" pill and only "Ver detalles". Inactive supplies follow the same pattern with the "Inactivo" pill.
- **Do** explain a disabled control next to it or in its tooltip ("Ya usaste todos los insumos cargados.", "Una compra necesita al menos un ítem").
- **Do** use "Ítems" ("Ítems de la compra", "Agregar ítem"), "Editar" and "Anular", in neutral Argentine Spanish.
- **Do** keep text at 12px or larger, inputs 16px, text at 4.5:1 or better, meaningful borders at 3:1.
- **Do** give every screen a skeleton, a teaching empty state, a retry error and pending buttons.

### Don't:
- **Don't** add controls that do nothing: no global search box ("Ir a…" only jumps between existing screens), no notification bell, no links to sections that do not exist yet.
- **Don't** compute stock in the browser: show the backend's balance, and leave "is there enough" to its 409. (The order screen's stock line only subtracts the order being typed from the backend's balance, as a hint; it never blocks.)
- **Don't** use the words "renglón" or "renglones del ticket".
- **Don't** add eyebrows above headings, gradients, glass, hard offset shadows, shadows on panels, colored left-border accents on panels, or a monospace costume.
- **Don't** use emoji or unicode characters as icons. Icon-only controls are for frequent row and item actions with a recognisable icon (eye, pencil, ban, trash) and for universal symbols (X close, gear, Salir, ☰ Menú), always with an accessible name and a tooltip; primary actions, page actions and dialog footers keep visible words. **Don't** put a word next to a universal symbol ("X Cerrar", "⚙ Configuración", "Salir").
- **Don't** render a phone list as a stack of label/value cards; give it a real row-card layout.
- **Don't** use Highlighter yellow for anything that has not changed, or colour alone to signal status; never use danger red without its icon and word.
- **Don't** nest a panel inside a panel, or round beyond 8px (pills excepted).
- **Don't** animate for decoration or beyond 250ms; honour reduced motion.
- **Don't** hard-code hex values in components; use the tokens.
