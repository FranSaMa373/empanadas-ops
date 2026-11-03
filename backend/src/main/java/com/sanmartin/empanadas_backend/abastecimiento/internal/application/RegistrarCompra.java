package com.sanmartin.empanadas_backend.abastecimiento.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadCompra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Command shared by every entry channel (REST today, the owner's chatbot later). */
public record RegistrarCompra(
        LocalDate fecha,
        String proveedor,
        OrigenCompra origen,
        Long registradaPor,
        List<Linea> lineas) {

    public record Linea(Long insumoId, BigDecimal cantidad, UnidadCompra unidad, long costoCentavos) { }
}
