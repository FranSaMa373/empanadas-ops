/**
 * What the shop pays whether it sells or not: fixed costs with their frequency and amount history,
 * their weekly and monthly totals and the break-even point against the catalog's contribution
 * margins, per day open. The days open come from {@code pedidos} (its week of opening hours, S15)
 * through the {@code DiasDeAtencion} port: pedidos never depends on finanzas, so the graph stays
 * acyclic. Owner only; never exposed to the WhatsApp assistant.
 */
@ApplicationModule(allowedDependencies = {"shared", "catalogo", "pedidos"})
package com.sanmartin.empanadas_backend.finanzas;

import org.springframework.modulith.ApplicationModule;
