package com.sanmartin.empanadas_backend.catalogo.internal.web;

import jakarta.validation.constraints.NotBlank;

/** @param precioUnidad centavos; the dozen and half dozen are computed from it */
public record TarifaRequest(@NotBlank(message = "El nombre es obligatorio") String nombre, Long precioUnidad) { }
