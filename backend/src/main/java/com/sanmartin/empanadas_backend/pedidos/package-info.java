/**
 * Orders taken at the counter: the order screen, the print queue of the comanda, the night's
 * states (preparation and payment apart), the opening hours that give the pickup slots and the
 * cash close of each business day. Prices come from {@code catalogo} (frozen on the order), the
 * empanadas leave {@code stock} when the comanda is printed and come back when it is cancelled.
 */
@ApplicationModule(allowedDependencies = {"shared", "usuarios", "productos", "catalogo", "stock"})
package com.sanmartin.empanadas_backend.pedidos;

import org.springframework.modulith.ApplicationModule;
