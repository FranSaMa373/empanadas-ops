package com.sanmartin.empanadas_backend.productos.internal.web;

import jakarta.validation.constraints.NotBlank;

public record CrearProductoRequest(@NotBlank String nombre) { }
