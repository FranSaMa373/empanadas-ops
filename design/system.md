# Design system: La Casa de las Empanadas · Gestión

Synced 2026-11-20 by reading only (no project source was edited). Every value below is copied from its source.

Sources read:
- `frontend/src/index.css` (Tailwind v4 `@theme`, base layer, reduced motion)
- `DESIGN.md` (frontmatter tokens and component rules)
- `frontend/src/shared/ui/botonClases.ts`, `controlClases.ts`, `Insignia.tsx`, `Card.tsx`, `Alert.tsx`, `Field.tsx`, `Input.tsx`, `EmptyState.tsx`, `Kpi.tsx`, `icons.tsx`

Light only (`color-scheme: light`), no dark theme.

## Colors

| Token | Value | Usage | Source |
|---|---|---|---|
| `--color-page` | `#faf0e2` | Content ground | `frontend/src/index.css` |
| `--color-panel` | `#fffcf7` | Panels, tables, dialogs, fields | `frontend/src/index.css` |
| `--color-wash` | `#f6e3c8` | Hover fills, disabled fields, quiet pills | `frontend/src/index.css` |
| `--color-pastel` | `#f0d2a8` | Table header, "Datos de ejemplo", selected wash | `frontend/src/index.css` |
| `--color-ink` | `#2b1910` | Body text (14.9:1 on page, 16.4:1 on panel, 11.6:1 on pastel) | `frontend/src/index.css` |
| `--color-soft` | `#6a5244` | Secondary text, column headers (6.4:1 on page, 7.1:1 on panel) | `frontend/src/index.css` |
| `--color-bordo` | `#7a1c08` | Primary actions (white on it 10.5:1) | `frontend/src/index.css` |
| `--color-bordo-strong` | `#541203` | Primary hover/pressed (white on it 14.3:1) | `frontend/src/index.css` |
| `--color-accent` | `#9a3412` | Links, icons, focus ring (7.1:1 on panel) | `frontend/src/index.css` |
| `--color-accent-wash` | `#f9e3d8` | Light accent fills, `aviso` pill ground | `frontend/src/index.css` |
| `--color-rail` | `#541203` | Sidebar rail, phone top bar | `frontend/src/index.css` |
| `--color-rail-ink` | `#fbefe2` | Text on rail (12.7:1) | `frontend/src/index.css` |
| `--color-rail-soft` | `#e6c3ab` | Secondary text on rail (8.7:1) | `frontend/src/index.css` |
| `--color-rail-line` | `#7d3220` | Rail dividers, rail button border | `frontend/src/index.css` |
| `--color-rail-active` | `#74230f` | Active nav item | `frontend/src/index.css` |
| `--color-line` | `#ebdcc6` | Panel and row dividers (decorative) | `frontend/src/index.css` |
| `--color-line-strong` | `#9c8170` | Control borders (3.6:1 on panel, 3.2:1 on page) | `frontend/src/index.css` |
| `--color-ok` | `#2e6a2c` | Status green (5.5:1 on ok-wash) | `frontend/src/index.css` |
| `--color-ok-wash` | `#e5efda` | Status green ground | `frontend/src/index.css` |
| `--color-danger` | `#c8241c` | Errors, always with icon and word (5.5:1 on panel) | `frontend/src/index.css` |
| `--color-danger-wash` | `#fde7e2` | Error ground | `frontend/src/index.css` |
| `--color-tan` | `#b07f5b` | Chart previous months (non-text, 3.4:1) | `frontend/src/index.css` |
| `--color-mark` | `#ffe48a` | Highlighter: "changed since last visit" only | `frontend/src/index.css` |
| `--color-focus` | `#9a3412` | Focus ring | `frontend/src/index.css` |

Other literal colors in the sources: `#ffffff` (text on primary, tooltip text; `DESIGN.md` components), Ink at 50% for backdrops (`DESIGN.md`).

## Typography

| Token | Value | Usage | Source |
|---|---|---|---|
| `--font-sans` | `"Inter Variable", ui-sans-serif, system-ui, sans-serif` | The only face | `frontend/src/index.css` |
| `--text-xs` | `0.75rem` | 12px, line-height 1.4: column headers, pills, captions (floor) | `frontend/src/index.css` |
| `--text-sm` | `0.8125rem` | 13px, line-height 1.45: secondary text, hints, field labels | `frontend/src/index.css` |
| `--text-base` | `0.875rem` | 14px, line-height 1.5: body, cells, buttons, nav | `frontend/src/index.css` |
| `--text-lg` | `1rem` | 16px, line-height 1.4: panel titles | `frontend/src/index.css` |
| `--text-xl` | `1.125rem` | 18px, line-height 1.35: dialog title | `frontend/src/index.css` |
| `--text-2xl` | `1.375rem` | 22px, line-height 1.3: page title | `frontend/src/index.css` |
| `--text-3xl` | `1.5rem` | 24px, line-height 1.25: KPI figure, dialog total | `frontend/src/index.css` |
| `--text-input` | `1rem` | 16px, line-height 1.4: every form control | `frontend/src/index.css` |

Rules (`DESIGN.md`): weights 400 body, 500 nav, 600 for everything that leads; titles tracking -0.025em; label 12px uppercase 0.05em; tabular numerals on money, quantities and dates (`@utility dinero`, `frontend/src/index.css`); phone body 15px (`0.9375rem`, `frontend/src/index.css`).

## Spacing

| Token | Value | Usage | Source |
|---|---|---|---|
| `xs` | `4px` | Tailwind 4px base | `DESIGN.md` |
| `sm` | `8px` | Grid gaps on phones | `DESIGN.md` |
| `md` | `12px` | Grid gaps from 640px, cell padding | `DESIGN.md` |
| `lg` | `16px` | Panel padding | `DESIGN.md` |
| `xl` | `24px` | Page padding from 640px | `DESIGN.md` |

## Radius

| Token | Value | Usage | Source |
|---|---|---|---|
| `--radius-panel` | `0.5rem` | Panels, tables, dialogs (max radius) | `frontend/src/index.css` |
| `--radius-control` | `0.375rem` | Buttons, fields, nav links, tooltips | `frontend/src/index.css` |
| `full` | `9999px` | Pills, count badge | `DESIGN.md` |

## Shadows

| Token | Value | Usage | Source |
|---|---|---|---|
| `--shadow-popover` | `0 4px 12px -2px rgb(43 25 16 / 0.22)` | Tooltips | `frontend/src/index.css` |
| `--shadow-dialog` | `0 24px 48px -12px rgb(43 25 16 / 0.4)` | Modal dialog | `frontend/src/index.css` |

Panels have no shadow (Flat Panel Rule, `DESIGN.md`).

## Motion

| Token | Value | Usage | Source |
|---|---|---|---|
| `--ease-out-expo` | `cubic-bezier(0.16, 1, 0.3, 1)` | Dialog entrance | `frontend/src/index.css` |
| `--animate-aparecer` | `aparecer 200ms var(--ease-out-expo)` | Fade and 4px drop | `frontend/src/index.css` |

Colour transitions 150ms; `prefers-reduced-motion: reduce` collapses durations to 0.01ms (`frontend/src/index.css`).

## Component rules

- **Focus** (`frontend/src/index.css`): `:focus-visible` 2px solid `--color-focus`, offset 2px; on rail surfaces the ring is `--color-rail-ink`.
- **Buttons** (`frontend/src/shared/ui/botonClases.ts`, `DESIGN.md`): radius control, 14px semibold, icon + word with 6px gap; 44px tall below 640px, 36px from 640px; icon buttons square with a required `aria-label`. Primary: bordo fill, white text, hover bordo-strong. Secondary: panel, 1px line-strong border, hover wash. Ghost: transparent ink, hover wash. Danger: panel, danger border and text, hover danger-wash. Danger quiet: line-strong border, danger text. Rail: rail-line border, rail-ink text. Disabled: 50% opacity, `not-allowed`.
- **Fields** (`frontend/src/shared/ui/controlClases.ts`, `Field.tsx`): panel fill, 1px line-strong border (soft on hover, accent on focus), radius control, 12px side padding, 16px text, 44px/38px tall; label above 13px semibold ink; hint below in soft, error below in danger with `aria-describedby`.
- **Status pill** (`frontend/src/shared/ui/Insignia.tsx`): fully round, 12px semibold, 6px dot plus a word, never colour alone. Tones: `ok` (ok on ok-wash), `apagada` (soft on wash), `aviso` (accent on accent-wash).
- **Panel / Card** (`frontend/src/shared/ui/Card.tsx`): panel fill, 1px line, radius panel, 12px/16px padding, no shadow, never nested.
- **Alert** (`frontend/src/shared/ui/Alert.tsx`): danger-wash, danger border and text, alert icon, 14px, `role="alert"`.
- **Empty state** (`frontend/src/shared/ui/EmptyState.tsx`): dashed line-strong border, accent icon, 16px semibold title, soft teaching sentence, next action.
- **Icons** (`frontend/src/shared/ui/icons.tsx`): inline SVG, 24px viewBox, stroke 1.75, round caps and joins, `currentColor`, `aria-hidden`; no emoji or unicode as icons (`DESIGN.md`).
- **Do / Don't** (`DESIGN.md`): no gradients, glass, eyebrows, panel shadows or coloured left borders on panels; never round beyond 8px except pills; danger red only with icon and word; highlighter yellow only for "changed"; text ≥12px and ≥4.5:1; meaningful borders ≥3:1; show only real data, label demo figures "Datos de ejemplo".
