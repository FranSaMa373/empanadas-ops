package com.sanmartin.empanadas_backend.catalogo.internal.web;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** @param precio centavos */
public record ActualizarComboRequest(String nombre, Integer cantidad, Long precio, List<Long> tarifaIds,
                                     @NotNull(message = "Falta la versión") Long version) { }
