package com.sanmartin.empanadas_backend.catalogo.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.util.List;

/**
 * @param precio centavos
 * @param dias   weekdays it applies on, Monday first; empty = every day
 */
public record ComboVista(@NotNull Long id, @NotNull String nombre, @NotNull Integer cantidad, @NotNull Long precio,
                         @NotNull List<TarifaAdmitida> tarifas, @NotNull List<DayOfWeek> dias,
                         @NotNull Boolean activo, @NotNull Long version) {

    public record TarifaAdmitida(@NotNull Long id, @NotNull String nombre) { }
}
