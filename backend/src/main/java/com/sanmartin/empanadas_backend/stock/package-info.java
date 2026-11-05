/**
 * Stock of supplies and empanadas as an immutable ledger of movements; the balance per item is a
 * rebuildable cache. One generic ledger for both item types. Nobody depends on this module: it
 * listens to abastecimiento's purchase events and reads products and users through their public APIs.
 */
@ApplicationModule(allowedDependencies = {"shared", "usuarios", "abastecimiento", "productos"})
package com.sanmartin.empanadas_backend.stock;

import org.springframework.modulith.ApplicationModule;
