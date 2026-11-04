# Redesign: internal panel ("comanda carbon pad")

Visual redesign of the whole authenticated panel, mobile-first with a sidebar. Direction contract lives in `.impeccable/surfaces/frontend-src.md` (read it). Product truth in `PRODUCT.md`. Read this file up to `## Log`.

## Specs

- **S1 — Shell.** Desktop (≥1024px): fixed carbon-blue sidebar, 256px, with the product name, section links (Inicio, Insumos, Compras) each with a drawn icon AND its text label, current section filled; user name + role and "Salir" at its foot. Below 1024px: top bar with name and a "Menú" button (icon + word) that opens the same sidebar as a drawer (focus trapped, Esc and backdrop close it, closes on navigation). Content column max ~72rem, equal outer margins.
- **S2 — Tokens (index.css @theme).** Pad paper ground (cool white, NOT cream), carbon-blue ink and sidebar, pad-red for serial numbers, pale-blue pad rules, highlighter yellow for "changed". Text ≥4.5:1 contrast. Archivo Variable (`@fontsource-variable/archivo/standard.css`, already installed; supports `font-stretch` 62–125%) as the only face; condensed width for serials and figures; `font-variant-numeric: tabular-nums` on all money. Body 17–18px, never below 16px. Targets ≥44px. Theme `::selection`, caret, focus rings and scrollbars from the palette.
- **S3 — Wording.** The purchase action is **"Editar"** (not "Corregir") everywhere; route `/compras/:id/editar` (keep calling the existing `POST /api/compras/{id}/corregir` API).
- **S4 — Voided purchases hidden.** The purchases list shows only valid purchases by default. A toggle "Ver anuladas" reveals voided ones (not the ones replaced by an edit). An edited purchase shows its earlier versions as blue "carbon copies" stacked under it, collapsed by default ("Ver versiones anteriores (N)"), using `reemplazaA`/`reemplazadaPor` from the API. This is the signature move.
- **S5 — Purchase slips.** Each purchase renders as a numbered slip: red serial (`N.º 000123`, condensed), date and supplier, ruled lines per item (supply, quantity in kg/l/u, line cost), total in large tabular figures; actions "Editar" and "Anular" as standard buttons.
- **S6 — Supplies.** Table/list with today's cost per kg/l/u as the leading figure and per-g detail; a supply whose `costoActualizadoEn` is newer than the last time the owner viewed the list (localStorage) stays highlighted until seen. Creation form beside on desktop, below on mobile.
- **S7 — States.** Every screen: loading skeleton (not centred spinner text), empty state that teaches, error with retry, disabled/pending buttons. Login and the session error screen restyled in the same world. Home keeps owner shortcuts.
- **S8 — Rules (craft floor).** No eyebrows/kickers above headings, no gradients, no glass, no cards-of-icons grid as page structure, no colored border-left accents, no emoji/unicode as icons (author SVG icons, one stroke weight), no hard offset shadows, no monospace costume. Standard controls only. Motion 150–250ms, state only, honours `prefers-reduced-motion`.
- **S9 — No behaviour regressions.** All existing flows keep working: login/logout, create supply, register purchase, edit (correct), void with confirmation, owner-only sections, cache cleared on logout. `npm run lint` and `npm run build` green.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1–S9 | worker (context backstop) | done | 24a0df5 |
| T2 | visual inspection 1440/768/390, critique, fixes, detector, finish review, DESIGN.md | parent + documenter worker | done (finish-reviewer agent unavailable; in-thread critique) | 24a0df5 + next |

## Log

- **L1 (user):** "Quiero que rediseñes la web enfocada en un crm funcional, accesible, intuitivo y bello. Con side bar y mobile first."
- **L2 (user):** devices "Pc + tablet y ocacionalmente celular"; owner "mayor, poco técnico"; "El local tiene marca" (not provided yet).
- **L3 (user):** chose "Talonario de comandas" and: "un "editar" en vez de "corregir" que se usa mas, y si algo se anula no lo deberia ver el cliente el anulado, solo si lo quisiese deshacer." Undoing a void needs a backend feature: out of scope here, to be built class by class with the user.
