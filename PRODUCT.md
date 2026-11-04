# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **Owner (primary):** an older, non-technical owner of a long-running family empanada shop. He loads purchases from supplier tickets, checks what each supply costs today, and will manage the menu, recipes and costs. He needs readable text, few steps and no technical jargon.
- **Employees (secondary):** a couple of staff with mixed comfort with technology. Today they have no access to costs or purchases (owner-only); later they will load phone and counter orders.

## Product Purpose

An internal management system (a CRM for a small food business) that replaces phone-and-paper with: purchase and supply cost tracking, recipe costing (cost per empanada and per dozen), and later orders, a live kitchen board and WhatsApp intake. Success: the owner knows his real costs and margins without spreadsheets, and the shop takes orders with fewer errors.

## Positioning

Built alongside one real family business, not a generic SaaS: pragmatic decisions, a manual plan B that always works, and human review of anything an AI interprets. Modular so the core can be reused for another food business later.

## Operating Context

- Used mostly on a **PC and a tablet in the shop**; occasionally on a phone.
- The shop opens Thursday to Sunday; orders arrive by phone and in person, WhatsApp is planned.
- Purchases come from paper tickets from wholesalers: several supplies per ticket, prices in Argentine pesos (format `10.000`, `10000,50`), quantities in kg, l or units.
- Strong inflation: supply prices change often, so "what does it cost today" is the key question.
- The panel runs on a VPS reached over a VPN; a public ordering site for customers is planned separately.

## Capabilities and Constraints

- Today: login (owner/employee roles), supplies with their current replacement cost, purchases (register, edit, void) with automatic cost recalculation. The purchases list is paged, filtered and sorted in the backend; a purchase's items load only when its detail is opened.
- Editing a purchase is invisible to the user: it keeps its code (`codigo`, the number people see; the database id is never shown) and the earlier version is kept only as history.
- Next: recipes and cost per empanada/dozen, catalog with prices, fixed costs and break-even, metrics for the dashboard, orders and kitchen board (real time), WhatsApp.
- Planned, not yet defined: **stock control** of supplies. How stock is measured is still undecided; the owner will provide more details.
- Money is shown in pesos and handled in centavos; unit costs are shown per kg / l / unit.
- Purchases are never edited in place or deleted: an edit replaces the row and a void marks it (the history is kept).
- Owner-only areas: costs, purchases, users, finances. Employees must never see them.
- UI copy is in neutral Spanish (Argentina).
- Stack: React 19, TypeScript, Vite, Tailwind CSS 4, React Router, TanStack Query.

## Brand Commitments

- The shop is **"La Casa de las Empanadas"**. Its brand colours are **yellow and red**. Whether the panel adopts them as its own palette is undecided: the owner is open to well-chosen tones that evoke them rather than the literal colours.
- The logo does not exist yet: leave room for it.
- "Empanadas Ops" remains the working name of the system; the shop's name is what its users recognise.

## Evidence on Hand

- No real business figures are committed to the repository: menu, prices and costs in examples are fictitious.
- No customer testimonials, metrics or logos exist; none may be invented.
- **Exception, temporary:** until a metrics endpoint exists, the dashboard and the KPI panels show fixed example figures, and every such panel carries a clearly visible "Datos de ejemplo" label so the owner never mistakes them for his real numbers. Remove the label and the figures together when real metrics arrive.

## Product Principles

1. **The owner can do it alone.** Every task is doable by a non-technical older user without help.
2. **Nothing is lost.** Mistakes are corrected, not erased; the history stays.
3. **Today's number first.** Show the current cost or state up front; detail and history after.
4. **Plan B always works.** The system never blocks the shop; paper and phone remain valid.
5. **Rules live in the backend.** The UI guides and previews; the server decides.

## Accessibility & Inclusion

- Primary user is older and non-technical: generous text sizes (base 15px, nothing below 13px, form inputs 16px), high contrast, large touch and click targets (44px for primary actions and fields, 40px minimum for secondary buttons), plain language, and confirmation before destructive actions.
- The owner wants frequent row actions to be more visual: a recognisable icon (an eye for "Ver detalles") may replace the word, always with an accessible name and a tooltip. Primary and destructive actions (Nueva compra, Guardar, Anular) keep visible words.
- Target WCAG 2.2 AA.
