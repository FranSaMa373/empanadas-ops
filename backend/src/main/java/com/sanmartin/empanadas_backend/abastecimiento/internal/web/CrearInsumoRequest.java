package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CrearInsumoRequest(@NotBlank String nombre, @NotNull UnidadBase unidadBase) { }
