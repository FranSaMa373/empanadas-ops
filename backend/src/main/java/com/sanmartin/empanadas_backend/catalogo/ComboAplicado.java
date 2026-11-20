package com.sanmartin.empanadas_backend.catalogo;

import jakarta.validation.constraints.NotNull;

/**
 * A combo charged in an order. Centavos.
 *
 * @param cantidad empanadas in one combo
 * @param precio   price of one combo
 * @param veces    how many times it was applied
 */
public record ComboAplicado(@NotNull Long comboId, @NotNull String nombre, @NotNull Integer cantidad,
                            @NotNull Long precio, @NotNull Integer veces) { }
