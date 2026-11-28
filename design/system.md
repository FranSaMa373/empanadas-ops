# Design system: La Casa de las Empanadas · Gestión

Synced 2026-11-22 by reading only (no project source was edited). Every value below is copied from its source.

Sources read:
- `frontend/src/index.css` (Tailwind v4 `@theme`, `@utility dinero`, base layer, reduced motion, print ticket)
- `frontend/src/shared/ui/botonClases.ts`, `Button.tsx`, `controlClases.ts`, `Field.tsx`, `Insignia.tsx`, `Card.tsx`, `Kpi.tsx`, `Alert.tsx`, `Dialog.tsx`, `Tooltip.tsx`, `Skeleton.tsx`, `EmptyState.tsx`, `SubPestanias.tsx`, `PageHeader.tsx`, `Tabla.tsx`, `icons.tsx`
- `frontend/src/app/AppLayout.tsx` (sidebar link classes only)

`DESIGN.md` was deliberately not used as a source this time: the user asked to set aside their earlier general UI instructions for the redesign. The spacing scale below is therefore taken from the component classes, not from `DESIGN.md`.

Light only (`color-scheme: light`, `frontend/src/index.css`), no dark theme. Font package: `@fontsource-variable/inter/wght.css` (imported at the top of `frontend/src/index.css`).

## Colors

| Token | Value | Usage | Source |
|---|---|---|---|
| `--color-page` | `#faf0e2` | Content ground (tint of `#f0d2a8`) | `frontend/src/index.css` |
| `--color-panel` | `#fffcf7` | Panels, tables, dialogs, fields | `frontend/src/index.css` |
| `--color-wash` | `#f6e3c8` | Hover fills, disabled fields, quiet pills, skeleton blocks | `frontend/src/index.css` |
| `--color-pastel` | `#f0d2a8` | Table header, "Datos de ejemplo", selected wash, active-rail marker | `frontend/src/index.css` |
| `--color-ink` | `#2b1910` | Body text (14.9:1 on page, 16.4:1 on panel, 11.6:1 on pastel); tooltip ground | `frontend/src/index.css` |
| `--color-soft` | `#6a5244` | Secondary text, column headers (6.4:1 on page, 7.1:1 on panel, 5.8:1 on wash, 5.0:1 on pastel) | `frontend/src/index.css` |
| `--color-bordo` | `#7a1c08` | Primary actions, current month, brand marks, active sub-tab underline (white on it 10.5:1; 7.3:1 on pastel) | `frontend/src/index.css` |
| `--color-bordo-strong` | `#541203` | Primary hover/pressed (white on it 14.3:1) | `frontend/src/index.css` |
| `--color-accent` | `#9a3412` | Links, KPI icons, empty-state icon, focused field border (7.1:1 on panel, 6.5:1 on page, 5.0:1 on pastel) | `frontend/src/index.css` |
| `--color-accent-wash` | `#f9e3d8` | `aviso` pill ground | `frontend/src/index.css` |
| `--color-rail` | `#541203` | Sidebar rail and phone top bar | `frontend/src/index.css` |
| `--color-rail-ink` | `#fbefe2` | Text on rail (12.7:1); focus ring on rail | `frontend/src/index.css` |
| `--color-rail-soft` | `#e6c3ab` | Secondary text on rail (8.7:1 on rail, 6.4:1 on rail-active) | `frontend/src/index.css` |
| `--color-rail-line` | `#7d3220` | Rail dividers, rail button border | `frontend/src/index.css` |
| `--color-rail-active` | `#74230f` | Active nav item (rail-ink 9.3:1 on it) | `frontend/src/index.css` |
| `--color-line` | `#ebdcc6` | Panel and row dividers (decorative) | `frontend/src/index.css` |
| `--color-line-strong` | `#9c8170` | Control borders (3.6:1 on panel, 3.2:1 on page); scrollbar thumb | `frontend/src/index.css` |
| `--color-ok` | `#2e6a2c` | Status green (5.5:1 on ok-wash) | `frontend/src/index.css` |
| `--color-ok-wash` | `#e5efda` | Status green ground | `frontend/src/index.css` |
| `--color-danger` | `#c8241c` | Errors, always with an icon and a word (5.5:1 on panel, 4.8:1 on danger-wash) | `frontend/src/index.css` |
| `--color-danger-wash` | `#fde7e2` | Error ground | `frontend/src/index.css` |
| `--color-tan` | `#b07f5b` | Chart previous months (non-text, 3.4:1 on panel) | `frontend/src/index.css` |
| `--color-mark` | `#ffe48a` | Highlight "cost changed since last visit"; `::selection` (ink on it 13.4:1) | `frontend/src/index.css` |
| `--color-focus` | `#9a3412` | Focus ring | `frontend/src/index.css` |

Other literal colors in the sources: `white` (text on primary and on active nav, tooltip text — `botonClases.ts`, `Tooltip.tsx`, `AppLayout.tsx`; ticket paper — `frontend/src/index.css`), `white/8` and `white/10` hover fills on the rail (`AppLayout.tsx`, `botonClases.ts`), `ink/50` dialog backdrop (`Dialog.tsx`), `wash/45` table row hover (`Tabla.tsx`).

## Typography

| Token | Value | Usage | Source |
|---|---|---|---|
| `--font-sans` | `"Inter Variable", ui-sans-serif, system-ui, sans-serif` | The only face | `frontend/src/index.css` |
| `--text-xs` | `0.75rem` | 12px: column headers, pills, captions, tooltips, KPI label (floor) | `frontend/src/index.css` |
| `--text-xs--line-height` | `1.4` | Line height of `xs` | `frontend/src/index.css` |
| `--text-sm` | `0.8125rem` | 13px: secondary text, hints, field labels, descriptions | `frontend/src/index.css` |
| `--text-sm--line-height` | `1.45` | Line height of `sm` | `frontend/src/index.css` |
| `--text-base` | `0.875rem` | 14px: body from 640px, table cells, buttons, nav, sub-tabs | `frontend/src/index.css` |
| `--text-base--line-height` | `1.5` | Line height of `base` | `frontend/src/index.css` |
| `--text-lg` | `1rem` | 16px: panel titles, empty-state title, compact dialog title | `frontend/src/index.css` |
| `--text-lg--line-height` | `1.4` | Line height of `lg` | `frontend/src/index.css` |
| `--text-xl` | `1.125rem` | 18px: dialog title, page title and KPI figure on phones | `frontend/src/index.css` |
| `--text-xl--line-height` | `1.35` | Line height of `xl` | `frontend/src/index.css` |
| `--text-2xl` | `1.375rem` | 22px: page title from 640px | `frontend/src/index.css` |
| `--text-2xl--line-height` | `1.3` | Line height of `2xl` | `frontend/src/index.css` |
| `--text-3xl` | `1.5rem` | 24px: KPI figure from 640px, dialog total | `frontend/src/index.css` |
| `--text-3xl--line-height` | `1.25` | Line height of `3xl` | `frontend/src/index.css` |
| `--text-input` | `1rem` | 16px: every form control (no iOS zoom) | `frontend/src/index.css` |
| `--text-input--line-height` | `1.4` | Line height of `input` | `frontend/src/index.css` |

Rules from the sources:
- Phone body `0.9375rem` (15px), line-height `1.5`; `--text-base` from `40rem` (640px) (`frontend/src/index.css`).
- Weights: `font-medium` (500) on nav links, `font-semibold` (600) on buttons, labels, titles, pills, headers and the active nav (`botonClases.ts`, `AppLayout.tsx`, `Field.tsx`, `PageHeader.tsx`).
- Titles and KPI figures `tracking-tight`; column headers and KPI labels `uppercase tracking-wider` (`PageHeader.tsx`, `Dialog.tsx`, `Kpi.tsx`, `Tabla.tsx`).
- Tabular numerals on money, quantities and dates via `@utility dinero` → `font-variant-numeric: tabular-nums` (`frontend/src/index.css`).
- `h1, h2, h3 { text-wrap: balance }`; links `text-underline-offset: 3px` (`frontend/src/index.css`).

## Spacing

No custom spacing tokens in `frontend/src/index.css`; components use Tailwind's default 4px step. Values in use:

| Token | Value | Usage | Source |
|---|---|---|---|
| `1` | `4px` | Field label→control gap (`space-y-1`), sub-tab gap | `Field.tsx`, `SubPestanias.tsx` |
| `1.5` | `6px` | Button icon→word gap, pill dot gap, tooltip offset | `botonClases.ts`, `Insignia.tsx`, `Tooltip.tsx` |
| `2` | `8px` | KPI grid gap on phones, header-cell vertical padding, page-header action gap | `Kpi.tsx`, `Tabla.tsx`, `PageHeader.tsx` |
| `2.5` | `10px` | Alert gap and vertical padding, nav link padding, empty-state gap | `Alert.tsx`, `AppLayout.tsx`, `EmptyState.tsx` |
| `3` | `12px` | Panel padding on phones, cell padding, field side padding, KPI gap from 640px | `Card.tsx`, `Tabla.tsx`, `controlClases.ts`, `Kpi.tsx` |
| `3.5` | `14px` | Button side padding | `botonClases.ts` |
| `4` | `16px` | Panel padding from 640px, dialog body padding, page-header bottom margin | `Card.tsx`, `Dialog.tsx`, `PageHeader.tsx` |
| `5` | `20px` | Dialog side padding from 640px, section bottom margin from 640px | `Dialog.tsx`, `SubPestanias.tsx` |
| `8` | `32px` | Empty-state padding from 640px | `EmptyState.tsx` |

Touch targets: `min-h-11` (44px) on phones, `sm:min-h-9` (36px) buttons/nav/tabs and `sm:min-h-9.5` (38px) fields from 640px (`botonClases.ts`, `controlClases.ts`, `SubPestanias.tsx`, `AppLayout.tsx`).

## Radius

| Token | Value | Usage | Source |
|---|---|---|---|
| `--radius-panel` | `0.5rem` | Panels, tables, KPI, dialogs from 640px, empty state | `frontend/src/index.css` |
| `--radius-control` | `0.375rem` | Buttons, fields, nav links, tooltips, alerts, skeletons | `frontend/src/index.css` |
| `rounded-full` | `9999px` | Pills and their dot, active-rail marker | `Insignia.tsx`, `AppLayout.tsx` |

## Shadows

| Token | Value | Usage | Source |
|---|---|---|---|
| `--shadow-popover` | `0 4px 12px -2px rgb(43 25 16 / 0.22)` | Tooltips | `frontend/src/index.css` |
| `--shadow-dialog` | `0 24px 48px -12px rgb(43 25 16 / 0.4)` | Modal dialog | `frontend/src/index.css` |

Only floating surfaces cast a shadow; panels are flat with a 1px `--color-line` border (`frontend/src/index.css` comment, `Card.tsx`).

## Motion

| Token | Value | Usage | Source |
|---|---|---|---|
| `--ease-out-expo` | `cubic-bezier(0.16, 1, 0.3, 1)` | Dialog entrance easing | `frontend/src/index.css` |
| `--animate-aparecer` | `aparecer 200ms var(--ease-out-expo)` | Dialog entrance: fade + 4px drop (`translateY(-4px)`) | `frontend/src/index.css` |

Colour/opacity transitions `duration-150` (`botonClases.ts`, `controlClases.ts`, `Tooltip.tsx`); skeleton `animate-pulse` (`Skeleton.tsx`); `prefers-reduced-motion: reduce` collapses animation and transition durations to `0.01ms` (`frontend/src/index.css`).

## Component rules

- **Focus** (`frontend/src/index.css`): `:focus-visible` 2px solid `--color-focus`, offset 2px; inside `[data-rail]` the ring is `--color-rail-ink`.
- **Buttons** (`botonClases.ts`, `Button.tsx`): `rounded-control`, `text-base` semibold, icon + word with 6px gap, 14px × 6px padding; 44px tall on phones, 36px from 640px. `icono` → square 44/36 with a required `aria-label`. Variants: `primary` bordo / white, hover bordo-strong; `secondary` panel + line-strong border, hover wash; `ghost` ink, hover wash; `danger` panel + danger border and text, hover danger-wash; `danger-quiet` line-strong border, danger text, hover danger border + danger-wash; `rail` rail-line border, rail-ink text, hover `white/10`. Disabled/`aria-disabled`: 50% opacity, `not-allowed`. `ButtonLink` shares the same classes.
- **Fields** (`controlClases.ts`, `Field.tsx`): panel fill, 1px line-strong border (hover soft, focus accent), `rounded-control`, 12px side padding, `text-input` 16px, 44/38px tall; disabled wash + soft. Label above `text-sm` semibold ink; hint `text-sm` soft or error `text-sm` danger, linked with `aria-describedby`, `aria-invalid` on error.
- **Status pill** (`Insignia.tsx`): `rounded-full`, `text-xs` semibold, 8px × 2px padding, 6px dot + word (never colour alone). Tones: `ok` (ok on ok-wash), `apagada` (soft on wash), `aviso` (accent on accent-wash, 5.9:1).
- **Panel / Card** (`Card.tsx`): panel fill, 1px line, `rounded-panel`, 12px / 16px from 640px padding, no shadow, never nested.
- **KPI** (`Kpi.tsx`): card shell; `text-xs` uppercase `tracking-wider` soft label, decorative accent icon top right (hidden on phones); `dinero` semibold `tracking-tight` figure `text-xl` → `text-3xl` from 640px; one `text-xs`/`text-sm` soft detail line; grid 2 cols → 3 or 4 at `xl`, gap 8 → 12px.
- **Alert** (`Alert.tsx`): `role="alert"`, danger-wash ground, 1px danger border, danger text, `rounded-control`, 12px × 10px padding, 18px alert icon + message, gap 10px.
- **Dialog** (`Dialog.tsx`): native `<dialog>` with `showModal()`, backdrop `ink/50`, `shadow-dialog`, `animate-aparecer`, `rounded-panel` from 640px, full-screen sheet on phones. Widths `md` (`max-w-lg`), `lg` (`max-w-3xl`), `xl` (`min(1366px, 100vw − 1rem)`). Header: title `text-xl` semibold tight (`text-lg` for `xl`), `text-sm` soft description, close = ghost icon button "Cerrar" with X only. Body scrolls (16/20px padding); footer fixed with line border-top, total first then actions. Esc and close ask before discarding unsaved changes.
- **Tooltip** (`Tooltip.tsx`): for icon-only controls; ink ground, white `text-xs` semibold, `rounded-control`, 8px × 4px padding, `shadow-popover`, 6px above the control, max `min(18rem, 100vw − 2rem)`; shows on hover and keyboard focus, Esc dismisses, `aria-hidden` (repeats the accessible name).
- **Skeleton** (`Skeleton.tsx`): `Esqueleto` = wash block, `rounded-control`, `animate-pulse`, `aria-hidden`; wrapped in `Cargando` (`role="status"`, `aria-live="polite"`, sr-only label).
- **Sub-tabs (pestañas)** (`SubPestanias.tsx`): links in a labelled `<nav>`, not an ARIA tablist; 1px line bottom border; each tab `text-base` semibold, 12px side padding, 44/36px tall, 2px bottom border; current = bordo underline + ink + `aria-current="page"`; others soft, hover line-strong underline + ink.
- **Sidebar link** (`AppLayout.tsx`): 44/36px rows, `rounded-control`, `text-base` medium, icon + label 10px gap; active = rail-active ground, white semibold, 3px pastel bar at the left; others rail-soft, hover `white/8` + rail-ink. Folded rail hides the label (`sr-only`) and keeps a title.
- **Table** (`Tabla.tsx`): panel inside `rounded-panel` + line border, horizontal scroll; header cells pastel ground, `text-xs` semibold uppercase `tracking-wider` soft, 12px × 8px; cells 12px padding; identity columns left, the rest right-aligned; row hover `wash/45`; sortable headers with arrow and `aria-sort`; stacked label/value rows on phones.
- **Page header** (`PageHeader.tsx`): title `text-xl` → `text-2xl` semibold tight, one `text-sm` soft line, actions on the right (stacked on phones), gap 8px.
- **Empty state** (`EmptyState.tsx`): dashed line-strong border, panel, `rounded-panel`, 16 → 32px padding, accent icon, `text-lg` semibold title, soft `text-base` sentence, next action.
- **Icons** (`icons.tsx`): inline SVG, 24 viewBox, stroke 1.75, round caps/joins, `currentColor`, `aria-hidden`, default 24px; icon-only controls carry their own accessible name.
