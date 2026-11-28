package com.sanmartin.empanadas_backend.catalogo.internal.web;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.util.List;

/**
 * @param precio centavos
 * @param dias   null or empty = every day
 */
public record ActualizarComboRequest(String nombre, Integer cantidad, Long precio, List<Long> tarifaIds,
                                     List<DayOfWeek> dias,
                                     @NotNull(message = "Falta la versión") Long version) { }
