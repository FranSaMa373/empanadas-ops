---
name: Empanadas Ops
description: The shop's comanda pad made into software. Numbered slips, carbon-blue ink, nothing torn off is lost.
colors:
  paper: "#f7f9fd"
  sheet: "#ffffff"
  ink: "#12203a"
  soft: "#435470"
  carbon: "#1d3a70"
  carbon-strong: "#142a56"
  rail: "#112244"
  rail-ink: "#eef3fc"
  rail-soft: "#aebfdc"
  rail-line: "#2c4170"
  rule: "#cddaee"
  rule-strong: "#6f8bb8"
  copy: "#e2ebfa"
  copy-rule: "#b4c8ea"
  serial: "#b3261e"
  danger: "#a3231b"
  danger-wash: "#fdeceb"
  mark: "#ffe766"
  focus: "#2457d6"
typography:
  display:
    fontFamily: "Archivo Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "3rem"
    fontWeight: 700
    lineHeight: 1
    letterSpacing: "0em"
  headline:
    fontFamily: "Archivo Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "2.25rem"
    fontWeight: 700
    lineHeight: 1.1
    letterSpacing: "-0.025em"
  title:
    fontFamily: "Archivo Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.25rem"
    fontWeight: 700
    lineHeight: 1.4
  body:
    fontFamily: "Archivo Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.0625rem"
    fontWeight: 400
    lineHeight: 1.55
  label:
    fontFamily: "Archivo Variable, ui-sans-serif, system-ui, sans-serif"
    fontSize: "1.0625rem"
    fontWeight: 600
    lineHeight: 1.5
rounded:
  sm: "0.25rem"
  md: "0.375rem"
  slip: "0.375rem"
  full: "9999px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "16px"
  lg: "24px"
  xl: "32px"
components:
  button-primary:
    backgroundColor: "{colors.carbon}"
    textColor: "#ffffff"
    rounded: "{rounded.md}"
    padding: "8px 16px"
    height: "44px"
  button-primary-hover:
    backgroundColor: "{colors.carbon-strong}"
  button-secondary:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    padding: "8px 16px"
    height: "44px"
  button-secondary-hover:
    backgroundColor: "{colors.copy}"
  button-danger:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.danger}"
    rounded: "{rounded.md}"
    padding: "8px 16px"
    height: "44px"
  button-danger-hover:
    backgroundColor: "{colors.danger-wash}"
  button-rail:
    textColor: "{colors.rail-ink}"
    rounded: "{rounded.md}"
    padding: "8px 16px"
    height: "44px"
  input:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    padding: "0 12px"
    height: "48px"
  nav-link:
    textColor: "{colors.rail-ink}"
    rounded: "{rounded.md}"
    padding: "0 12px"
    height: "48px"
  nav-link-current:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
  card:
    backgroundColor: "{colors.sheet}"
    rounded: "{rounded.slip}"
    padding: "24px"
  slip:
    backgroundColor: "{colors.sheet}"
    textColor: "{colors.ink}"
    rounded: "{rounded.slip}"
    padding: "16px 24px"
  carbon-copy:
    backgroundColor: "{colors.copy}"
    textColor: "{colors.ink}"
    rounded: "{rounded.slip}"
    padding: "12px 16px"
  changed-mark:
    backgroundColor: "{colors.mark}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sm}"
    padding: "0 6px"
  alert:
    backgroundColor: "{colors.danger-wash}"
    textColor: "{colors.danger}"
    rounded: "{rounded.md}"
    padding: "12px 16px"
---

# Design System: Empanadas Ops

This records what is built in `frontend/src` (tokens in `frontend/src/index.css`, components in `frontend/src/shared/ui`). The frontmatter is normative; "Empanadas Ops" is the working name of the system, not the shop's brand (see Brand slot).

## Overview

**Creative North Star: "The Comanda Pad"**

The panel is the shop's order pad turned into software. Every record is a numbered slip on white pad paper; what gets edited is not torn off but kept as a blue carbon copy underneath. Ink is carbon blue, serial numbers are printed in pad red, lines are pale pad rules, and the one loud colour is highlighter yellow, used only when something changed.

The density is calm and large: the primary user is an older, non-technical owner on a PC or shop tablet, so body text is 17px, nothing is below 16px, targets are at least 44px, and every icon travels with a word. It deliberately refuses the grey SaaS dashboard with one accent and metric tiles.

**Key Characteristics:**
- Cool white pad paper ground (not cream), carbon-blue ink and sidebar.
- One typeface, Archivo Variable, with its condensed width reserved for serials and big figures.
- Tonal, soft-shadow depth: paper resting on paper.
- Money is always tabular; today's cost is the biggest figure on the row.
- Standard controls only; labels instead of icon-only buttons.

## Colors

A restrained, cool palette: white paper, one deep blue, one red that means "serial" (and danger), one yellow that means "changed".

### Primary
- **Carbon Blue** (#1d3a70): primary buttons, caret, accent-color of native controls, the "on" switch. **Carbon Pressed** (#142a56) is its hover/active state.

### Secondary
- **Pad Red** (#b3261e): serial numbers (`N.º 000123`) only. **Danger Red** (#a3231b) with **Danger Wash** (#fdeceb): errors, Anular, the Anulada tag. The two reds are close on purpose: the pad's red ink doubles as the warning colour.

### Tertiary
- **Highlighter** (#ffe766): a value that changed (an edited line's cost, a supply cost not yet seen) and text selection. Always under dark ink; never a button or a background for a block.

### Neutral
- **Pad Paper** (#f7f9fd): page ground. **Sheet** (#ffffff): slips, cards, inputs.
- **Ink** (#12203a): body text, 15.4:1 on paper. **Soft Ink** (#435470): secondary text, 7.3:1.
- **Pad Rule** (#cddaee): ruled lines, dividers, card borders. **Rule Strong** (#6f8bb8): control borders, 3.3:1 on white; also scrollbar thumb and the off switch knob.
- **Carbon Copy** (#e2ebfa) with **Copy Rule** (#b4c8ea): earlier versions; also the hover wash for secondary and ghost buttons.
- **Rail** (#112244), **Rail Ink** (#eef3fc, 14:1), **Rail Soft** (#aebfdc, 7:1), **Rail Line** (#2c4170): the sidebar and the login brand panel.
- **Focus Blue** (#2457d6): the focus ring (turns Highlighter on the rail).

### Named Rules
**The Highlighter Rule.** Yellow means "this changed" and nothing else. If nothing changed, there is no yellow on the screen.
**The Red Is Ink Rule.** Pad red prints serial numbers and signals danger. It is never decoration and never a fill for primary actions.
**The Contrast Floor Rule.** Text is at least 4.5:1; control borders use Rule Strong, not Pad Rule.

## Typography

**Display / Body / Label Font:** Archivo Variable (fallback `ui-sans-serif, system-ui, sans-serif`), imported from `@fontsource-variable/archivo/standard.css`. It is the only face.

**Character:** a workhorse grotesque. Its width axis does the expressive work: condensed (`font-stretch: 75%`, utility `cifra`) for serials, the product name and large figures; normal width for everything else.

### Hierarchy
- **Display** (700, 3rem/48px, condensed, tabular): purchase total on a slip at `sm` and up (`text-4xl`); login brand name goes to 6xl on desktop only.
- **Headline** (700, 1.5rem→2.25rem, tracking -0.025em): page `h1` (24px mobile, 36px from `sm`), also supply cost figures (2xl/3xl, condensed).
- **Title** (700, 1.25rem/20px to 1.5rem): row names, slip date and supplier, serial on a slip (2xl condensed), card titles (xl).
- **Body** (400, 1.0625rem/17px, 1.55): all running text; descriptions capped at `max-w-prose`.
- **Label** (600, 17px): button text, field labels, row figures, tags. The `xs` and `sm` steps are both set to 16px, so no text is ever smaller than 16px.

Scale tokens: xs 1rem, sm 1rem, base 1.0625rem, lg 1.25rem, xl 1.5rem, 2xl 1.875rem, 3xl 2.25rem, 4xl 3rem.

### Named Rules
**The Tabular Money Rule.** Every peso amount and quantity uses `font-variant-numeric: tabular-nums` (utility `dinero`, or `cifra` for the condensed version).
**The 16px Floor Rule.** No size token is smaller than 1rem.

## Layout

Mobile-first with a fixed left rail at 1024px and up. Content sits in a column with `max-width: 72rem`, centred, with padding 16px (mobile), 24px (`sm`), 40px (`lg`); the column is offset 256px from the left on desktop to clear the rail. Spacing uses Tailwind's 4px base (4, 8, 12, 16, 24, 32 are the working steps); lists of slips are spaced 32px apart and capped at `max-w-3xl`.

Page rhythm: `h1` with optional one-sentence description, one primary action aligned right (stacked under on mobile), then the work area. The supplies page is a two-column grid at `lg` (list, then a 22rem sticky creation form) and stacks on mobile with the form below. The login is a two-panel split at `lg` (rail-blue brand panel, form panel) and a top band plus form on small screens.

Responsive breakpoint that matters: 1024px, where the shell switches from top bar plus drawer to permanent rail.

## Elevation & Depth

Hybrid and gentle: borders do most of the work, soft shadows with blur suggest paper resting on paper. No hard offset shadows, glass or gradients.

### Shadow Vocabulary
- **Slip** (`box-shadow: 0 1px 2px rgb(18 32 58 / 0.08), 0 6px 14px -8px rgb(18 32 58 / 0.18)`): slips, cards, the supplies list container.
- **Copy** (`box-shadow: 0 1px 1px rgb(18 32 58 / 0.08)`): carbon copies, barely lifted.
- The mobile drawer scrim is Ink at 50% (`bg-ink/50`).

### Named Rules
**The Paper On Paper Rule.** Depth is a sheet over a sheet: Slip shadow plus Pad Rule border. Never nest a card inside a card.

## Shapes

Soft but plain: one radius, 6px (`--radius-slip`, same as `rounded-md`), for slips, cards, buttons, inputs, tags and alerts; 4px for the highlighter mark; fully round only for the switch. Carbon copies have only their bottom corners rounded so they read as tucked under the slip. Empty states use a 2px dashed Rule Strong border; slip headers use a 2px dashed Pad Rule perforation line; slip totals sit under a 2px solid Ink rule.

## Components

### Buttons
- **Shape:** 6px radius, minimum height 44px, padding 8px 16px, 17px semibold, icon (24px) plus word with 8px gap.
- **Primary:** Carbon Blue fill, white text. **Secondary:** white with Rule Strong border. **Ghost:** transparent, ink. **Danger:** white with Danger border and text. **Rail:** transparent with Rail Line border, for the dark sidebar.
- **States:** hover and active shift to Carbon Pressed (primary), Carbon Copy (secondary, ghost), Danger Wash (danger), 10% white (rail), over 150ms colour transition. Disabled and `aria-disabled`: 50% opacity, `not-allowed`. Pending buttons change their label ("Guardando…", "Anulando…") and disable.
- Links styled as buttons (`ButtonLink`) use the same classes.

### Fields
- **Style:** `Input` and `Select`: 48px high, white, 1px Rule Strong border, 6px radius, 12px side padding; label above in 17px semibold; hint or error below in 17px.
- **Focus:** border becomes Carbon Blue plus the global 3px Focus Blue outline, 2px offset.
- **Error / Disabled:** `aria-invalid` gives a Danger border and a Danger message linked by `aria-describedby`; disabled is Pad Paper fill with Soft text.

### Navigation (shell)
- **Rail:** fixed, 256px (`w-64`) from 1024px, Rail background. Product name at top in condensed 24px bold; links in a list; user name and role plus a Rail "Salir" button at the foot. Links: 48px high, 12px padding, icon (24px) plus label (Inicio, Insumos, Compras; the last two owner-only). Default Rail Ink on Rail; hover 10% white; **current is filled Pad Paper with Ink text**.
- **Below 1024px:** sticky top bar (Pad Paper, bottom Pad Rule border) with the condensed name and a secondary "Menú" button (icon plus word) that opens the same rail as a 288px drawer (max 85vw), sliding in over 200ms. While open it is a modal dialog: focus moves in and is trapped, Esc and scrim click close it, it closes on navigation, body scroll is locked, focus returns to the Menú button; closed, it is `inert`.
- A "Saltar al contenido" skip link appears on focus.

### Slip (signature)
- **Purchase slip** (`TalonCompra`): Sheet, Pad Rule border, Slip shadow. Header: red condensed serial `N.º 000123` (24px), date and supplier (20px bold), origin line in Soft; tags "Editada" and "Anulada" (32px high, 1px border; Anulada in Danger with an icon); separated from the lines by a 2px dashed perforation. Lines: name over quantity (kg/l/u), cost at right, ruled with 1px Pad Rule. Footer: 2px Ink rule, "Total" and the total in condensed bold 30/36px; Editar (secondary) and Anular (danger) buttons, hidden when voided. A voided slip uses Pad Paper ground and a struck-through, Soft total.
- **Changed line:** a line whose cost differs from the version it replaced shows the cost in a Highlighter `mark` (with screen-reader text "(cambió)").
- **Carbon copies:** under an edited slip a ghost button "Ver versiones anteriores (N)" (`aria-expanded`) reveals the earlier versions, newest first, each a Carbon Copy block with a smaller serial, "Versión anterior · date · supplier", its ruled lines (Copy Rule) and total. Each copy is indented 8px more per level up to 32px, so they step in like stacked pads. They appear with a 200ms fade-and-drop.

### Supply row
Row in a bordered, shadowed list: name (20px bold) and "Actualizado …" in Soft at left; today's cost as the leading figure at right (condensed 24/30px bold) with per-g detail in Soft beneath. A cost not yet seen sits on a Highlighter background and the row adds "Cambió desde tu última visita" in text, so colour is never the only signal.

### Switch
"Ver anuladas (N)": 44px-high button with `role="switch"`; a 48×28px pill track (Sheet off, Carbon on) with a knob that slides 200ms.

### Cards, empty, error, loading
- **Card:** Sheet, Slip radius and shadow, padding 16px (24px from `sm`). Used for the creation form.
- **Empty state:** dashed border, optional 32px icon in Carbon Blue, 20px bold title, explanatory sentence that teaches, and the next action button.
- **Error:** `Alert` (Danger Wash, Danger border and text, alert icon) with the backend message and a secondary "Reintentar" button.
- **Loading:** skeleton blocks in Pad Rule with `animate-pulse` inside a `role="status"` region carrying a screen-reader label; no centred spinner text.

### Icons
Authored inline SVG, 24px box, a single 1.75 stroke, round caps and joins, `currentColor`, decorative (`aria-hidden`). Set: Inicio, Insumos, Compras, Menú, Cerrar, Salir, Más, Editar, Anular, Quitar, Copias, Flecha, Abajo, Alerta, Reintentar, Check. Always beside a visible label, except the drawer close button, which carries a screen-reader label.

### Motion
Only for state, 150–250ms: colour transitions 150ms; drawer, scrim, switch knob and chevron rotation 200ms; the carbon copy reveal `aparecer` 200ms with `cubic-bezier(0.16, 1, 0.3, 1)` (opacity and a 4px drop). `prefers-reduced-motion: reduce` collapses all animation and transition durations to 0.01ms.

### Theming details
`::selection` is Highlighter on Ink; caret and native control accent are Carbon Blue; scrollbars use Rule Strong on Pad Paper (thin); `color-scheme: light`. Light only; there is no dark theme.

## Brand slot

The shop's real brand (name, logo, colours) is **not provided yet**; "Empanadas Ops" is a working name and no logo exists. When it arrives, map it onto roles rather than adding new colours:
- **Name / logo** replaces the text in the rail header (`AppLayout`), the mobile top bar and the login brand panel; keep the condensed treatment only if the logo is a wordmark.
- **Brand dominant colour** replaces Rail and Carbon Blue (`--color-rail`, `--color-carbon`, `--color-carbon-strong`, `--color-rail-line`); re-check Rail Ink 14:1 and primary-button contrast at 4.5:1.
- **Brand accent** may replace Pad Red only if it still reads as a serial and a danger signal; otherwise keep the red.
- **Pale tints** (Pad Rule, Carbon Copy, Copy Rule, Pad Paper) should be re-derived from the brand hue at low chroma, keeping the paper cool-or-neutral and white-based.
- Highlighter yellow stays semantic and is not brand-assignable.
- If the brand carries a typeface, it should replace Archivo as the one face; keep a condensed cut for serials if available.
Nothing in components should hard-code a colour; they already read the tokens.

## Do's and Don'ts

### Do:
- **Do** keep every record a numbered slip: red condensed serial, perforated header, ruled lines, a ruled total.
- **Do** show an edited record's earlier versions as blue carbon copies, collapsed by default, never delete them.
- **Do** lead rows with today's figure in large condensed tabular numerals.
- **Do** pair every icon with a visible word; use 44px minimum targets (48px for fields and nav links).
- **Do** keep body text at 17px and nothing under 16px; keep text at 4.5:1 or better.
- **Do** give every screen a skeleton, a teaching empty state, a retry error and pending buttons.
- **Do** use "Editar" (not "Corregir") and neutral Argentine Spanish in UI copy.

### Don't:
- **Don't** build the grey SaaS dashboard: no metric tiles, no single-accent card grid, no cards-of-icons as page structure.
- **Don't** add eyebrows or kickers above headings, gradients, glass, hard offset shadows, colored left-border accents, or a monospace costume.
- **Don't** use emoji or unicode characters as icons, or icon-only controls.
- **Don't** use Highlighter yellow for anything that has not changed, or Pad Red for decoration.
- **Don't** nest a card inside a card, or round things beyond 6px (except the switch).
- **Don't** animate for decoration or beyond 250ms; honour reduced motion.
- **Don't** hard-code hex values in components; use the tokens.
