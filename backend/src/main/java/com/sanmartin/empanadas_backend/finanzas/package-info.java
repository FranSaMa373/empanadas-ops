/**
 * What the shop pays whether it sells or not: fixed costs with their frequency and amount history,
 * their weekly and monthly totals, the days open and the break-even point against the catalog's
 * contribution margins. Owner only; never exposed to the WhatsApp assistant.
 */
@ApplicationModule(allowedDependencies = {"shared", "catalogo"})
package com.sanmartin.empanadas_backend.finanzas;

import org.springframework.modulith.ApplicationModule;
