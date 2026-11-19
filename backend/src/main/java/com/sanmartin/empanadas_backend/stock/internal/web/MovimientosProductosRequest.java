package com.sanmartin.empanadas_backend.stock.internal.web;

import com.sanmartin.empanadas_backend.stock.internal.application.ComandosStock;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Several empanadas in one transaction, applied in order. */
public record MovimientosProductosRequest(
        @NotNull(message = "Faltan las líneas")
        @Size(min = 1, max = ComandosStock.MAXIMO_LINEAS, message = "Cargá entre 1 y " + ComandosStock.MAXIMO_LINEAS + " líneas")
        List<@NotNull @Valid LineaProductoRequest> lineas) { }
