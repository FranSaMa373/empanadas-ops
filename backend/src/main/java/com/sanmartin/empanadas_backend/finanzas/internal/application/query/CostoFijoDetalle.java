package com.sanmartin.empanadas_backend.finanzas.internal.application.query;

import com.sanmartin.empanadas_backend.finanzas.internal.domain.CategoriaCosto;
import com.sanmartin.empanadas_backend.finanzas.internal.domain.Frecuencia;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/** {@link CostoFijoFila} plus every amount it had, newest first. */
public record CostoFijoDetalle(@NotNull Long id, @NotNull String concepto, @NotNull CategoriaCosto categoria,
                               @NotNull Frecuencia frecuencia, @NotNull Long montoActual,
                               @NotNull LocalDate vigenteDesde, @NotNull Long semanal, @NotNull Long mensual,
                               @NotNull Boolean activo, @NotNull Long version,
                               @NotNull List<MontoHistorico> historial) { }
