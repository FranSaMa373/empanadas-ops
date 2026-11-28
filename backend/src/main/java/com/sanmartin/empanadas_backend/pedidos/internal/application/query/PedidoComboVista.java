package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

/**
 * A combo applied automatically (S12). Centavos.
 *
 * @param cantidad empanadas in one combo
 * @param precio   price of one combo
 * @param veces    how many times it was applied
 */
public record PedidoComboVista(@NotNull Long comboId, @NotNull String nombre, @NotNull Integer cantidad,
                               @NotNull Long precio, @NotNull Integer veces) { }
