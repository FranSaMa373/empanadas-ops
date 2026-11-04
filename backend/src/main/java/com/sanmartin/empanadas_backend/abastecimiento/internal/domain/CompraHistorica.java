package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One valid purchase line of a supply: the input of the cost calculation. */
public record CompraHistorica(LocalDate fecha, Long compraId, BigDecimal cantidad, Long costoCentavos) { }
