package com.sanmartin.empanadas_backend.finanzas.internal.web;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.Frecuencia;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Amounts are not edited here: a new one is added with {@code POST /costos-fijos/{id}/montos}. */
public record ActualizarCostoFijoRequest(@NotBlank(message = "El concepto es obligatorio") String concepto,
                                         @NotNull(message = "La categoría es obligatoria") CategoriaCosto categoria,
                                         @NotNull(message = "La frecuencia es obligatoria") Frecuencia frecuencia,
                                         @NotNull(message = "Falta la versión") Long version) { }
