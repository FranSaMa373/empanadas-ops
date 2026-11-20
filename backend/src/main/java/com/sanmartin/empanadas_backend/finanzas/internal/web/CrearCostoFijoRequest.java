package com.sanmartin.empanadas_backend.finanzas.internal.web;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.Frecuencia;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * @param monto        centavos, as it is paid (in the given frequency)
 * @param vigenteDesde optional; today when absent, never in the future
 */
public record CrearCostoFijoRequest(@NotBlank(message = "El concepto es obligatorio") String concepto,
                                    @NotNull(message = "La categoría es obligatoria") CategoriaCosto categoria,
                                    @NotNull(message = "La frecuencia es obligatoria") Frecuencia frecuencia,
                                    @NotNull(message = "El monto es obligatorio") Long monto,
                                    LocalDate vigenteDesde) { }
