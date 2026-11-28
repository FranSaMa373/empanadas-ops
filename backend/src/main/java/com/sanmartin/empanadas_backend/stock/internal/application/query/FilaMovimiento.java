package com.sanmartin.empanadas_backend.stock.internal.application.query;

import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;

import java.math.BigDecimal;
import java.time.Instant;

/** One movement as the database returns it, before item and user names are added. */
public record FilaMovimiento(Long id, Instant fecha, TipoItem tipoItem, Long itemId, TipoMovimiento tipo,
                             OrigenMovimiento origen, BigDecimal cantidad, BigDecimal solicitada, BigDecimal saldo,
                             Long compraId, String compraCodigo, Long loteId, String motivo, Long registradoPor,
                             BigDecimal costoUnitario) { }
