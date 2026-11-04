---
name: Empanadas Ops
description: A classic ERP panel for the shop. Navy sidebar, light page, white bordered panels, tables, one blue accent.
colors:
  page: "#f5f7fb"
  panel: "#ffffff"
  wash: "#eef2f8"
  ink: "#0f1c33"
  soft: "#4a5a73"
  navy: "#0f2a52"
  navy-strong: "#0a1d3a"
  accent: "#2b62c4"
  accent-wash: "#e8f0fc"
  rail: "#0b1a33"
  rail-ink: "#e9eff9"
  rail-soft: "#a3b6d4"
  rail-line: "#213558"
  rail-active: "#1a3562"
  line: "#e1e6ef"
  line-strong: "#7c8ba3"
  ok: "#0b6e44"
  ok-wash: "#e3f4eb"
  danger: "#b3261e"
  danger-wash: "#fdecea"
  mark: "#ffec99"
  focus: "#2b62c4"
typography:
  display:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.75rem"
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: "-0.025em"
    fontFeature: "tnum"
  headline:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.5rem"
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: "-0.025em"
  title:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.0625rem"
    fontWeight: 600
    lineHeight: 1.5
  body:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.9375rem"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "0.8125rem"
    fontWeight: 600
    lineHeight: 1.5
    letterSpacing: "0.05em"
  input:
    fontFamily: "Inter Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.5
rounded:
  control: "0.375rem"
  panel: "0.5rem"
  full: "9999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "16px"
  lg: "24px"
  xl: "40px"
components:
  button-primary:
    backgroundColor: "{colors.navy}"
    textColor: "#ffffff"
    rounded: "{rounded.control}"
    padding: "8px 16px"
    height: "44px"
  button-primary-hover:
    backgroundColor: "{colors.navy-strong}"
  button-secondary:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.control}"
    padding: "8px 16px"
    height: "40px"
  button-secondary-hover:
    backgroundColor: "{colors.wash}"
  button-danger:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.danger}"
    rounded: "{rounded.control}"
    padding: "8px 16px"
    height: "40px"
  button-danger-hover:
    backgroundColor: "{colors.danger-wash}"
  button-rail:
    textColor: "{colors.rail-ink}"
    rounded: "{rounded.control}"
    padding: "8px 16px"
    height: "40px"
  input:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    typography: "{typography.input}"
    rounded: "{rounded.control}"
    padding: "0 12px"
    height: "44px"
  nav-link:
    textColor: "{colors.rail-soft}"
    rounded: "{rounded.control}"
    padding: "0 12px"
    height: "44px"
  nav-link-active:
    backgroundColor: "{colors.rail-active}"
    textColor: "#ffffff"
  panel:
    backgroundColor: "{colors.panel}"
    rounded: "{rounded.panel}"
    padding: "20px"
  kpi:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
    padding: "16px"
  table-header:
    backgroundColor: "{colors.wash}"
    textColor: "{colors.soft}"
    typography: "{typography.label}"
    padding: "12px 16px"
  badge-ok:
    backgroundColor: "{colors.ok-wash}"
    textColor: "{colors.ok}"
    rounded: "{rounded.full}"
    padding: "2px 10px"
  badge-voided:
    backgroundColor: "{colors.wash}"
    textColor: "{colors.soft}"
    rounded: "{rounded.full}"
    padding: "2px 10px"
  dialog:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
  changed-mark:
    backgroundColor: "{colors.mark}"
    textColor: "{colors.ink}"
    rounded: "0.125rem"
    padding: "0 6px"
  alert:
    backgroundColor: "{colors.danger-wash}"
    textColor: "{colors.danger}"
    rounded: "{rounded.control}"
    padding: "12px 16px"
---

# Design System: Empanadas Ops

This records what is built in `frontend/src` (tokens in `frontend/src/index.css`, components in `frontend/src/shared/ui`, shell in `frontend/src/app/AppLayout.tsx`). The frontmatter is normative; "Empanadas Ops" is the working name of the system, not the shop's brand (see Brand slot). It replaces the earlier "comanda carbon pad" look, following the user's ERP reference screenshot (spec `odd/tasks/rediseno-erp.md`).

## Overview

**Creative North Star: "The Back-Office Ledger"**

A classic ERP panel: a dark navy sidebar with grouped navigation, a light grey page, and white panels with a 1px border and a small radius. Everything is a table, a KPI panel or a dialog. It is plain on purpose: the owner already knows how an ERP reads, so the screen should look like the tools they expect, with Inter at ordinary business sizes.

The density is moderate: body 15px, table cells 14px, nothing below 13px, form controls 16px (so iOS does not zoom), touch targets at least 40px and 44px for primary actions. One blue accent and one navy for primary actions. Statuses are a pill with a dot and a word, never colour alone.

Product rules that shape the UI: only real data is shown (no invented numbers, no stock until the backend models it, no controls that do nothing); an edited purchase looks like the same purchase (it keeps the number of its first version, shows no "Editada" badge and no earlier versions); voided purchases are hidden until the Estado filter asks for them.

**Key Characteristics:**
- Navy rail with group labels, filled active item, user block and "Salir" at the foot; breadcrumb top bar on desktop.
- Light page, white bordered panels, 1px lines, almost no shadow.
- Inter Variable only; tabular numerals on money, quantities and dates.
- KPI panels, tables with uppercase column headers, a paginator under paged tables, and a read-only detail dialog for a row's full record.
- Create and edit happen in route-driven dialogs; filters live in the URL.
- Highlighter yellow only for a cost that changed since the last visit.

## Colors

A restrained cool palette: navy, one accent blue, greys with a blue cast, green and red for status, yellow for "changed".

### Primary
- **Navy** (#0f2a52): primary buttons, the count badge on Filtros, the current month's bar in the chart, caret and native control accent. **Navy Pressed** (#0a1d3a) is its hover/active state.
- **Accent Blue** (#2b62c4, 5.9:1 on white): links ("Ver todas"), KPI icons, empty-state icons, past-month bars, the product mark, the focus ring and the focused field border. **Accent Wash** (#e8f0fc) is reserved for light accent fills.

### Secondary
- **Status Green** (#0b6e44) on **Green Wash** (#e3f4eb): the "Vigente" pill only.
- **Danger Red** (#b3261e) on **Danger Wash** (#fdecea): errors, Anular, alerts.

### Tertiary
- **Highlighter** (#ffec99): a supply cost not yet seen by the user, and text selection. Always under dark ink, always with a text cue ("Cambió desde tu última visita").

### Neutral
- **Page** (#f5f7fb): content ground. **Panel** (#ffffff): panels, tables, dialogs, inputs. **Wash** (#eef2f8): table header, hover fills, disabled fields, the voided pill.
- **Ink** (#0f1c33, 16.6:1 on page): body text. **Soft Ink** (#4a5a73, 6.7:1): secondary text, column headers, captions.
- **Line** (#e1e6ef): panel borders and row dividers. **Line Strong** (#7c8ba3, 3.4:1 on white): control borders, dashed empty-state border, scrollbar thumb.
- **Rail** (#0b1a33), **Rail Ink** (#e9eff9, 15:1), **Rail Soft** (#a3b6d4, 8:1), **Rail Line** (#213558), **Rail Active** (#1a3562): the sidebar, the user avatar tile and the login brand surface.

### Named Rules
**The Highlighter Rule.** Yellow means "this cost changed since you last looked" and nothing else.
**The One Accent Rule.** Navy acts, Accent Blue links and marks; there is no third brand colour. Green and red are status only.
**The Contrast Floor Rule.** Text is at least 4.5:1; control borders use Line Strong, not Line.

## Typography

**Font:** Inter Variable (fallback `ui-sans-serif, system-ui, sans-serif`), from `@fontsource-variable/inter/wght.css`. The only face; no condensed width.

**Character:** neutral business sans. Hierarchy comes from size and weight (400 body, 600 for everything that leads), not from a second face.

### Hierarchy
- **Display / KPI figure** (600, 1.75rem/28px from `sm`, 24px on phones, tracking -0.025em, tabular): the figure in a KPI panel.
- **Headline / page title** (600, 1.5rem/24px, tracking -0.025em): the page `h1`; the dialog title is 20px (`text-xl`, 600).
- **Title** (600, 1.0625rem/17px): panel titles ("Gasto por mes", "Últimas compras"), empty-state titles.
- **Body** (400, 0.9375rem/15px, 1.5): running text. Table cells, buttons, secondary text and nav links are 14px (`text-sm`); button text is 600, nav 500.
- **Label** (600, 0.8125rem/13px, uppercase, tracking 0.05em): table column headers, KPI labels, sidebar group labels. 13px is the smallest size in the system; captions, details and pills use it.
- **Input** (400, 1rem/16px): every field, select and date input.

Scale tokens: xs 0.8125rem, sm 0.875rem, base 0.9375rem, lg 1.0625rem, xl 1.25rem, 2xl 1.5rem, 3xl 1.75rem, input 1rem. Chart axis and value text is 13px.

### Named Rules
**The Tabular Money Rule.** Every peso amount, quantity, count and date uses `font-variant-numeric: tabular-nums` (utility `dinero`).
**The 13px Floor Rule.** No text is smaller than 0.8125rem; inputs are never smaller than 1rem.

## Layout

Mobile-first. From 1024px a fixed 256px sidebar on the left and a sticky 56px top bar (breadcrumb) over the content; the content column is centred at `max-width: 80rem` with padding 16px (mobile), 24px (`sm`), 40px (`lg`), offset 256px. Below 1024px the sidebar becomes a drawer opened from a sticky top bar that carries the product mark and a "Menú" button. Spacing is Tailwind's 4px base; KPI grids and panel grids use 12–16px gaps; KPI rows have a 24px bottom margin.

Page rhythm: breadcrumb (desktop), then a page header (title and one-line subtitle at left; on the right a secondary "Filtros" button and the primary "+ Nueva compra" / "+ Nuevo insumo"; stacked on phones), then KPI panels, then the filter bar when open, then the results summary when filters are active, then the table. Inicio (owner) is KPIs, then a two-column grid at `xl` (chart 3fr, last purchases 2fr). KPI grids are 2 columns from phones, 4 (or 3) at `xl`.

Tables are real tables from 640px; below that each row becomes a stacked block (column label on the left, value on the right), with no horizontal scroll. Dialogs are a centred panel (max 32rem, or 48rem for the purchase form) from 640px and a full-screen sheet below.

## Elevation & Depth

Flat. Borders do the work; depth is a 1px Line border on white over the light page.

### Shadow Vocabulary
- **Panel** (`box-shadow: 0 1px 2px rgb(15 28 51 / 0.04)`): panels, KPI panels, tables, filter bar. Barely visible.
- **Dialog** (`box-shadow: 0 24px 48px -12px rgb(15 28 51 / 0.35)`): the modal dialog, over a backdrop of Ink at 50%.
- The mobile drawer scrim is Ink at 50% (`bg-ink/50`).

### Named Rules
**The Flat Panel Rule.** A panel is white, 1px Line, 8px radius, hairline shadow. Never nest a panel inside a panel; inside a panel use dividers.

## Shapes

Small and plain: panels, tables and dialogs 8px (`--radius-panel`); buttons, fields, nav links and the avatar tile 6px (`--radius-control`); pills and the filter count badge fully round; chart bars 3px; the highlighter mark 2px. Empty states use a 1px dashed Line Strong border.

## Components

### Buttons
- **Shape:** 6px radius, padding 8px 16px, 14px semibold, icon (20px) plus word with 8px gap. Primary is 44px high; secondary, ghost, danger and rail are 40px.
- **Primary:** Navy fill, white text. **Secondary:** white with Line Strong border. **Ghost:** transparent, ink. **Danger:** white with Danger border and text. **Rail:** transparent with Rail Line border, for the sidebar.
- **States:** hover and active go to Navy Pressed (primary), Wash (secondary, ghost), Danger Wash (danger), 10% white (rail), over 150ms. Disabled and `aria-disabled`: 50% opacity, `not-allowed`. Pending buttons change their label ("Guardando…", "Anulando…") and disable. Links styled as buttons (`ButtonLink`) share the classes.
- Row actions in tables ("Editar", "Anular") carry an `aria-label` with the purchase number.

### Fields
- **Style:** `Input` and `Select`: 44px high, white, 1px Line Strong border, 6px radius, 12px side padding, 16px text. Label above, 14px semibold; hint or error below, 14px.
- **Focus:** border becomes Accent Blue plus the global 3px focus ring (Accent Blue, 2px offset; Rail Ink on the sidebar).
- **Error / Disabled:** `aria-invalid` gives a Danger border and a Danger message linked by `aria-describedby`; disabled is Wash fill with Soft text.

### Navigation (shell)
- **Sidebar:** fixed 256px from 1024px, Rail background. Product block at top (36px Accent tile "EO", "Empanadas Ops" semibold and "Gestión del local" in Rail Soft 13px), a Rail Line divider, then grouped nav: a group label (13px uppercase Rail Soft) over its links ("General": Inicio; "Abastecimiento": Insumos, Compras, owner-only; groups with no visible links disappear). Links: 44px high, 12px padding, 20px icon plus label; default Rail Soft, hover 5% white and Rail Ink, **active is filled Rail Active with white text and a 2px white bar on the left**. At the foot: a user block (initials avatar tile, name, role "Dueño" / "Empleado" when different from the name) and a Rail "Salir" button.
- **Breadcrumb:** desktop top bar, `ol` with "/" separators, e.g. "Abastecimiento / Compras"; the last item is semibold Ink with `aria-current="page"`, earlier ones Soft. Derived from the first URL segment.
- **Below 1024px:** sticky white top bar with the product block and a secondary "Menú" button that opens the same sidebar as a drawer (288px, max 85vw, 200ms slide). While open it is a modal dialog: focus moves in and is trapped, Esc and scrim click close it, it closes on navigation, body scroll is locked, focus returns to Menú; closed, it is `inert`.
- A "Saltar al contenido" skip link appears on focus.

### Page header and filters
- `PageHeader`: `h1` 24px, one-line subtitle in Soft 14px, actions at right.
- **Filtros button** (secondary, `aria-expanded`): shows or hides the filter bar; with active filters it shows a round Navy count badge (with screen-reader text "activo/activos"). The bar is a Panel with a 1–2–4 column grid of fields.
- **State lives in the URL query** (Compras: `q`, `desde`, `hasta`, `estado`, `pagina` (1-based in the URL); Insumos: `q`, `unidad`, `costo`); Compras filters and the page are sent to the API (server-side); Insumos still filters client-side. The bar starts open when the URL already carries filters.
- **Results summary** (only with active filters): "Mostrando N de M compras" and a ghost "Limpiar filtros".
- **Filtered-empty state:** "Ninguna compra coincide con los filtros" / "Ningún insumo coincide…" with a "Limpiar filtros" button.

### KPI panels
`Kpi`: Panel with a 13px uppercase Soft label, an Accent icon at top right (20px, decorative), a 24/28px semibold tabular figure, and one 13px Soft line of real context (a comparison, a count basis). Only values computed from the loaded API data are shown; a comparison appears only when there is data to compare ("Sin gasto el mes anterior para comparar" otherwise). Compras: gastado este mes (with % vs previous month, arrow icon plus signed number), compras este mes, proveedores este mes, última compra (date, total and supplier). Insumos: activos, sin costo cargado, costos actualizados (last 7 days). Inicio: gasto del mes, compras del mes, insumos sin costo.

### Tables
- **Panel wrapper:** white, 1px Line, 8px radius, hairline shadow, `overflow: hidden`.
- **Header cells:** Wash fill, 13px uppercase semibold Soft, tracking 0.05em, 12px 16px padding. Cells: 14px, 12px 16px padding, vertically centred, row dividers 1px Line; one `tbody` per record.
- **Compras columns:** N.º (the purchase `codigo`, never the id), Fecha, Proveedor, Ítems (count only: "3 ítems"), Total (right), Estado, Acciones (right). Rows do not expand. Actions: an **eye icon button** for "Ver detalles" (icon only, with an `aria-label` naming the purchase and a dark tooltip on hover and focus), then "Editar" and "Anular" with words; voided rows only get the eye.
- **Paginator:** under the table, "Mostrando 21–40 de 47 compras" (`aria-live`), "Anterior" / "Siguiente" (`aria-disabled` at the ends so focus is kept) and "Página 2 de 3". Hidden when everything fits in one page. While the next page loads, the previous one stays on screen dimmed to 60% (`aria-busy`).
- **Detail dialog** (`/compras/:id`, route-driven like the other dialogs): read-only; title "Compra N.º 000123" with date and supplier; a definition grid (Fecha, Proveedor, Estado, Cargada el, Origen); the items table (insumo, cantidad in kg/l/u, costo del ítem, costo unitario per kg/l/u with the per-g detail); footer with the total first, then "Editar" (only if vigente) and "Cerrar".
- **"Datos de ejemplo" badge:** a quiet pill (13px semibold, sentence case, accent on accent-wash) on every KPI panel or chart that shows fixed example figures. Required while the metrics endpoint does not exist (PRODUCT.md, Evidence on Hand); remove the badge and the figures together.
- **Insumos columns:** Insumo, Unidad, Costo actual (right; main figure plus per-g/ml detail in Soft 13px), Actualizado. A supply with an unseen cost change has the figure on Highlighter and the line "Cambió desde tu última visita". A "Stock" column is deliberately absent until the backend models it; adding it is one header cell and one cell.
- **Below 640px:** the header is visually hidden, rows are stacked blocks with `data-label` shown as a 13px uppercase label at left and the value at right.
- **Voided row:** page-grey ground, Soft text, struck-through total, "Anulada" pill, no actions.
- **Status pill** (`Insignia`): fully round, 13px semibold, a 6px dot plus a word. "Vigente" is Green on Green Wash; "Anulada" is Soft on Wash.

### Dialogs (create / edit)
- Native `<dialog>` with `showModal()`: focus trapped, the page behind inert, body scroll locked. Opened by routes (`/compras/nueva`, `/compras/:id/editar`, `/insumos/nuevo`) rendered over the list via `Outlet`, so browser back closes it. Focus goes to the first `[data-autofocus]` control and returns to the trigger.
- **Structure:** header (title 20px semibold, optional Soft description, ghost close button with screen-reader label "Cerrar"), scrollable body (16–24px padding), fixed footer with actions (stacked, primary last on phones; side by side from `sm`). Panel 8px radius, Dialog shadow, Ink 50% backdrop, 200ms fade-and-drop (`aparecer`). Full-screen sheet on phones (`h-dvh`).
- **Closing:** Esc, the close button and "Cancelar" all go through the unsaved-changes check; a dirty form asks "Hay cambios sin guardar. ¿Cerrar y descartarlos?".
- **Purchase form:** supplier and date, then "Ítems de la compra" with one fieldset per ítem (Insumo, Cantidad, Unidad, "Costo del ítem ($)", Quitar), "Agregar ítem", and the running Total (24px semibold tabular) in the footer.

### Chart (Gasto por mes)
SVG bar chart, last 6 months of valid purchases, sized to its container so text stays 13px. Past months Accent Blue, the current month Navy, bars 3px rounded, Line gridlines, compact peso ticks ("$ 1,5 M"), value labels on bars when there is room. `role="img"` with an `aria-label` that lists every month, a legend, and a visually hidden data table (Mes, Gasto, Compras).

### Cards, empty, error, loading
- **Panel / Card:** white, 1px Line, 8px radius, padding 16px (20px from `sm`).
- **Empty state:** dashed Line Strong border, optional 32px Accent icon, 17px semibold title, a 14px Soft sentence that teaches, and the next action. Left aligned on phones, centred from `sm`.
- **Error:** `Alert` (Danger Wash, Danger border and text, alert icon) with the backend message and a secondary "Reintentar".
- **Loading:** Wash skeleton blocks with `animate-pulse` inside a `role="status"` region with a screen-reader label.

### Icons
Authored inline SVG, 24px box scaled to 16–20px, a single 1.75 stroke, round caps and joins, `currentColor`, decorative (`aria-hidden`). Set: Inicio, Insumos, Compras, Menú, Cerrar, Salir, Más, Editar, Anular, Quitar, Flecha, Abajo, Alerta, Reintentar, Check, Filtros, Sube, Baja, Calendario, Personas, Reloj, Moneda. Always beside a visible word, except the close buttons, which carry a screen-reader label.

### Motion
Only for state, 150–200ms: colour transitions 150ms; drawer, scrim, and chevron rotation 200ms; dialog entrance `aparecer` 200ms with `cubic-bezier(0.16, 1, 0.3, 1)` (opacity and a 4px drop). `prefers-reduced-motion: reduce` collapses all animation and transition durations to 0.01ms.

### Theming details
`::selection` is Highlighter on Ink; caret and native control accent are Navy; scrollbars are thin Line Strong on Page; `color-scheme: light`. Light only; no dark theme.

## Brand slot

The shop's real brand (name, logo, colours) is **not provided yet**; "Empanadas Ops" is a working name, the "EO" tile is a placeholder mark and no logo exists. When it arrives, map it onto roles rather than adding new colours:
- **Name / logo** replaces the product block in the sidebar and the mobile top bar (`Producto` in `AppLayout`) and the login brand panel.
- **Brand dominant colour** replaces Navy and the Rail family (`--color-navy`, `--color-navy-strong`, `--color-rail`, `--color-rail-line`, `--color-rail-active`); re-check Rail Ink contrast (15:1 now) and primary-button contrast at 4.5:1.
- **Brand accent** replaces Accent Blue (`--color-accent`, also the focus ring) only if it reaches 4.5:1 on white and 3:1 as a non-text mark.
- **Pale tints** (Page, Wash, Line, Accent Wash) should be re-derived from the brand hue at low chroma, keeping them cool-or-neutral and white-based.
- Green, red and Highlighter yellow stay semantic and are not brand-assignable.
- If the brand carries a typeface, it replaces Inter as the one face; keep tabular numerals available for money.
Nothing in components should hard-code a colour; they already read the tokens.

## Do's and Don'ts

### Do:
- **Do** keep the ERP structure: grouped navy sidebar, breadcrumb, page header with Filtros and one primary action, KPI panels, then a table.
- **Do** show only real data in KPIs and charts; omit a comparison when there is nothing to compare with.
- **Do** open create and edit in route-driven dialogs with focus trapped, Esc and "Cancelar", an unsaved-changes check, and a full-screen sheet on phones.
- **Do** keep filter state in the URL query and give every filter set a count, "Limpiar filtros" and its own empty state.
- **Do** make an edited purchase look like the same purchase: show the root's number, no "Editada" badge, no earlier versions.
- **Do** hide voided purchases by default and show them only through the Estado filter, muted, with the "Anulada" pill and no actions.
- **Do** use "Ítems" ("Ítems de la compra", "Agregar ítem"), "Editar" and "Anular", in neutral Argentine Spanish.
- **Do** keep body 15px, nothing below 13px, inputs 16px, targets 40px (44px primary), text at 4.5:1 or better.
- **Do** give every screen a skeleton, a teaching empty state, a retry error and pending buttons.

### Don't:
- **Don't** add controls that do nothing: no global search box, no notification bell, no links to sections that do not exist yet.
- **Don't** show stock numbers or a Stock column until the backend models stock.
- **Don't** use the words "renglón" or "renglones del ticket".
- **Don't** add eyebrows above headings, gradients, glass, hard offset shadows, colored left-border accents on panels, or a monospace costume.
- **Don't** use emoji or unicode characters as icons. Icon-only controls only for frequent row actions with a universally recognisable icon (the eye for "Ver detalles"), always with an accessible name and a tooltip; primary and destructive actions keep visible words.
- **Don't** use Highlighter yellow for anything that has not changed, or colour alone to signal status.
- **Don't** nest a panel inside a panel, or round beyond 8px (pills excepted).
- **Don't** animate for decoration or beyond 250ms; honour reduced motion.
- **Don't** hard-code hex values in components; use the tokens.
