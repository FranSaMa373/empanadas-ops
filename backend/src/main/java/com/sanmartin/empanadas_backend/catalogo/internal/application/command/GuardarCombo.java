package com.sanmartin.empanadas_backend.catalogo.internal.application.command;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.util.List;

/**
 * Name, quantity, price and day rules live in Combo; the tarifas are checked by the service.
 *
 * @param dias weekdays the combo applies on, without repeats; null or empty = every day
 */
public record GuardarCombo(String nombre, Integer cantidad, Long precio,
                           @NotNull(message = "Elegí al menos una tarifa") List<Long> tarifaIds,
                           List<DayOfWeek> dias) { }
