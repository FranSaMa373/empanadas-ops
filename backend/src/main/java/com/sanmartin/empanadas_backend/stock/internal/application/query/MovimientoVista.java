package com.sanmartin.empanadas_backend.stock.internal.application.query;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.stock.internal.domain.OrigenMovimiento;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoItem;
import com.sanmartin.empanadas_backend.stock.internal.domain.TipoMovimiento;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One row of the movements screen.
 *
 * @param item       name of the supply or product
 * @param unidadBase the supply's unit; null for products (always units)
 * @param cantidad   signed, what was actually applied
 * @param solicitada signed amount asked when the zero floor cut it; null when nothing was cut
 * @param saldo      balance after this movement
 * @param loteId     the empanada ingress that caused this supply egress
 * @param usuario    name of who registered it
 * @param costoUnitario an AGREGADO_PEDIDO's value, centavos per base unit (the supply's last price);
 *                   null for every other origin and when the supply was never bought
 */
public record MovimientoVista(
        @NotNull Long id,
        @NotNull Instant fecha,
        @NotNull TipoItem tipoItem,
        @NotNull Long itemId,
        @NotNull String item,
        UnidadBase unidadBase,
        @NotNull TipoMovimiento tipo,
        @NotNull OrigenMovimiento origen,
        @NotNull BigDecimal cantidad,
        BigDecimal solicitada,
        @NotNull BigDecimal saldo,
        Long compraId,
        String compraCodigo,
        Long loteId,
        String motivo,
        @NotNull String usuario,
        BigDecimal costoUnitario) { }
