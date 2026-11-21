# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **Owner (primary):** an older, non-technical owner of a long-running family empanada shop. He loads purchases from supplier tickets, checks what each supply costs today, and will manage the menu, recipes and costs. He needs readable text, few steps and no technical jargon.
- **Employees (secondary):** a couple of staff with mixed comfort with technology. They take phone and counter orders, follow them on the Comandas screen and charge them; they have no access to costs, purchases, stock, the catalog or the cash close (owner-only). Most are older, so taking an order must be the easiest part of the system to teach.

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
- **Catalog with prices** (owner-only): each empanada has a price list ("tarifa"): Común by default (seeded without a price until the owner sets it) or another one such as Lomo, chosen when creating or editing the product. A tarifa only has a unit price; the dozen (× 12) and half dozen (× 6) are computed, and any mix of empanadas is the sum of their unit prices. Discounts exist only as combos the owner builds (number of empanadas, fixed price, admitted tarifas). The Catálogo screen has Márgenes (contribution margin = price − empanada cost, not net profit; a combo shows a best/worst range), Tarifas, Combos and Cotizar (try a price without saving). Out of scope for now: non-empanada items, availability, menu categories, aliases and price history.
- **Fixed costs and break-even** (owner-only): what the shop pays whether it sells or not (services, rent, salaries as one line per person, …), each loaded as it is paid (weekly, fortnightly, monthly, bimonthly, yearly) and shown per week and per month, in total and per category. Changing an amount keeps the earlier one in a dated history; costs are deactivated, never deleted. The Equilibrio tab shows how many dozens per day and per week cover the fixed costs, as a range from the empanada that leaves the most to the one that leaves the least (using the catalog's contribution margins), with the days the shop opens configurable (6 by default). Products without price or complete cost are left out and named. The break-even with the real sales mix waits for orders; an employee record is planned later.
- **Orders at the counter** (staff and owner, "Atención" menu group): **Tomar pedido** is the shop's paper comanda on screen: every active product in two columns in the owner's comanda order, each with an Horno counter (oven count circled, as on paper) and a Frita counter, today's stock per product (information only), the empanada count, the server's time, pickup time (15-minute slots after now up to closing) or Mostrador, optional name and phone, the order number of the day, and the total with the cheapest combination of combos applied automatically ("Quitar combo" prices it by unit). "Imprimir comanda" needs a time or Mostrador and at least one empanada. Prices and combos are frozen on the order. Products get a short name (up to 12 characters) and an order for the comanda.
- **Printed comanda:** two 80 mm copies (local and kitchen) from the counter PC's browser to a thermal printer; with Chrome's kiosk printing they print without a dialog. Orders wait in a print queue and print on their own while the order screen or Comandas is open; printing moves the order to En preparación and takes its empanadas out of stock. Going over stock is allowed only on this manual screen: the shortfall is recorded as production that uses supplies without ever blocking, with a warning.
- **Comandas:** tonight's orders, the ones due soonest first, with Listo, Retirado, Cobrar (Mercado Pago or cash), Anular cobro, Reimprimir and Cancelar (returns the stock; a paid order must be un-charged first). Payment is a state of its own, apart from preparation.
- **Cash close** (owner-only): per business day, what paid orders say should be in Mercado Pago and in cash, what the owner counted, and the difference, stored once per day.
- Opening and closing hours (19:00–23:00 by default) can be set through the API; a screen and the full design of the shop's working day, nights past midnight, a second counter PC printing the same queue, and orders from WhatsApp or the bot (which will have to ask before going over stock) are still pending.
- Next: margin per channel, metrics for the dashboard, a real-time kitchen board, WhatsApp.
- **Stock** of supplies and empanadas, kept as a ledger of movements (in, out, adjustment) that is never edited or deleted. Purchases add stock on their own; voiding or editing a purchase moves only the difference and never takes stock below zero. The owner records what was used ("gasté X de queso") and corrects a count by editing the number on the supply or empanada; the difference is kept as an adjustment. Loading empanadas with "Usar insumos actuales" checked uses up their recipe's supplies; if a supply is short, the owner is warned and nothing is saved (unchecking loads them without touching supplies). Empanadas without a recipe cannot get stock. Everything starts at 0: the first count is an adjustment. Insumos and Productos each have a Movimientos sub-tab. Still planned: how many empanadas the stock allows ("cantidad previsible") and availability for sale.
- Money is shown in pesos and handled in centavos; unit costs are shown per kg / l / unit.
- Purchases are never edited in place or deleted: an edit replaces the row and a void marks it (the history is kept).
- Owner-only areas: costs, purchases, users, finances. Employees must never see them.
- UI copy is in neutral Spanish (Argentina).
- Stack: React 19, TypeScript, Vite, Tailwind CSS 4, React Router, TanStack Query.

## Brand Commitments

- The shop is **"La Casa de las Empanadas"**. Its brand colours are **yellow and red**. The panel evokes them rather than using them literally: the owner chose a bordo (`#541203`) for the sidebar and primary actions and a warm pastel (`#F0D2A8`) for the page and washes (redesign v3). The screens show the shop's name, "La Casa de las Empanadas".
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

- Primary user is older and non-technical: readable text at a compact business density (body 14px on PC and tablet and 15px on phones, nothing below 12px, form inputs always 16px), high contrast (text 4.5:1, meaningful borders 3:1), plain language, and confirmation before destructive actions. The owner asked for a denser panel ("todo está demasiado grande"), so on PC and tablet buttons and fields are 36–38px; on phones every button, icon button and field stays 44px.
- The owner wants row actions to be visual, without words ("si vas a hacer los botones editar y anular no hace falta escribirlo"): in lists, "Ver detalles", "Editar" and "Anular" are icon buttons (eye, pencil, ban), each with an accessible name that names the record and a tooltip; Anular keeps its danger colour and its confirmation. Page actions (Nueva compra), form actions (Guardar, Cancelar) and dialog footers keep visible words.
- A disabled control says why, next to it or in its tooltip.
- Target WCAG 2.2 AA.
