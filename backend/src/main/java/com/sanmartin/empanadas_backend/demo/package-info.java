/**
 * The public demo (S2): under the {@code demo} profile, fictitious data for every area of the panel, loaded once
 * when the app is ready, plus the two demo users (created through {@code usuarios}' public API {@code CuentasDemo}).
 * Nobody depends on this module. The history needs past dates (purchases, orders, stock movements, cash closes)
 * that the use cases cannot write (they stamp "now"), so the data is written with plain SQL that keeps every
 * rule the modules keep: centavos, unit costs per base unit (scale 6), an append-only ledger whose balances add
 * up, frozen order prices, purchase codes shared by their versions.
 */
@ApplicationModule(allowedDependencies = {"shared", "usuarios"})
package com.sanmartin.empanadas_backend.demo;

import org.springframework.modulith.ApplicationModule;
