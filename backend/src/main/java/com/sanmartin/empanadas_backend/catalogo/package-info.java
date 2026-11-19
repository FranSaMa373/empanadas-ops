/**
 * What is sold and at what price: price lists (tarifas) assigned to products, combos built by the
 * owner, the price calculator and the margins (price − recipe cost from {@code productos}).
 */
@ApplicationModule(allowedDependencies = {"shared", "productos"})
package com.sanmartin.empanadas_backend.catalogo;

import org.springframework.modulith.ApplicationModule;
