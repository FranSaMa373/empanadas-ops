package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;

/** @param monto centavos, in the cost's frequency */
public record MontoHistorico(@NotNull Long id, @NotNull Long monto, @NotNull LocalDate vigenteDesde,
                             @NotNull Instant creadoEn) { }
