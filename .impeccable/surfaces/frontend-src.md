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

THESIS: The panel is the shop's comanda pad made into software: every record is a numbered slip, and nothing torn off is lost, it stays as the carbon copy underneath. It refuses the grey SaaS dashboard with one accent and metric tiles.

OWN-WORLD: White pad paper ground, carbon-blue ink and a carbon-blue sidebar, serial numbers printed in pad red, pale blue pad rules separating lines, highlighter yellow for a cost that changed. One workhorse grotesque (Archivo) with its condensed width for serials and figures; tabular numerals everywhere money appears.

STORY: The owner opens the panel, sees the sections named in words in the sidebar, reads today's cost per kg in large figures, loads a ticket line by line, and edits it without fear because the previous version is kept as a carbon copy.

FIRST VIEWPORT: Desktop: carbon-blue sidebar (name, section links with labels, user and exit at the foot); content column with an h1, one primary action at the right, then the work area (supplies table or purchase slips). Phone and tablet portrait: top bar with the name and a "Menú" button opening the same sidebar as a drawer.

FORM: Grounded candidate 6 of 7 (comanda carbon pad), seed:e2ae6b3629cc3015. Signature move: purchases are numbered slips (red serial, ruled lines) and an edited purchase shows its earlier versions as blue carbon copies stacked under it, on request. Raise from the gate board (declined challenger): a supply whose cost changed since the last visit stays highlighted until the owner has seen it. Raise from the acetate manual (declined): each section keeps its own place and title in the rail, the current one filled.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
