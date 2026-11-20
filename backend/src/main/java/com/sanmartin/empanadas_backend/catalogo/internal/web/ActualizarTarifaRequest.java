package com.sanmartin.empanadas_backend.catalogo.internal.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ActualizarTarifaRequest(@NotBlank(message = "El nombre es obligatorio") String nombre, Long precioUnidad,
                                      @NotNull(message = "Falta la versión") Long version) { }
