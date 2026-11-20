package com.sanmartin.empanadas_backend.finanzas.internal.web;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * @param monto        centavos, in the cost's frequency
 * @param vigenteDesde optional; today when absent, never in the future nor repeated
 */
public record AgregarMontoRequest(@NotNull(message = "El monto es obligatorio") Long monto, LocalDate vigenteDesde) { }
