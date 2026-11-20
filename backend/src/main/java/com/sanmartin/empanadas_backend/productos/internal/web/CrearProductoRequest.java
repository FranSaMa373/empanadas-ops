package com.sanmartin.empanadas_backend.productos.internal.web;

import jakarta.validation.constraints.NotBlank;

/** @param nombreCorto abbreviation printed in the comanda, up to 12 letters; absent or blank = none */
public record CrearProductoRequest(@NotBlank String nombre, String nombreCorto) { }
