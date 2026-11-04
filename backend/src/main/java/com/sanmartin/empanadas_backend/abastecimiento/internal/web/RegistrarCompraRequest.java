package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadCompra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Shape checks only; business rules (positive amounts, future date...) live in the domain. */
public record RegistrarCompraRequest(
        @NotNull LocalDate fecha,
        String proveedor,
        @NotNull List<@Valid @NotNull Linea> items) {

    public record Linea(
            @NotNull Long insumoId,
            @NotNull BigDecimal cantidad,
            @NotNull UnidadCompra unidad,
            @NotNull Long costoCentavos) { }
}
