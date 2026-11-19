package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import jakarta.validation.constraints.NotNull;

/**
 * A tarifa as the screen shows it. Prices in centavos; the dozen and half dozen are computed.
 *
 * @param precioUnidad null only while the seeded Común has no price yet
 */
public record TarifaVista(@NotNull Long id, @NotNull String nombre, Long precioUnidad, Long precioMediaDocena,
                          Long precioDocena, @NotNull Boolean comun, @NotNull Boolean activo, @NotNull Long version) { }
