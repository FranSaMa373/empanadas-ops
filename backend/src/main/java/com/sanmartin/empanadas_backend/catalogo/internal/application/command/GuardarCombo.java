package com.sanmartin.empanadas_backend.catalogo.internal.application.command;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Name, quantity and price rules live in Combo; the tarifas are checked by the service. */
public record GuardarCombo(String nombre, Integer cantidad, Long precio,
                           @NotNull(message = "Elegí al menos una tarifa") List<Long> tarifaIds) { }
