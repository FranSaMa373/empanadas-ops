package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/**
 * The cash close of a business day (S7). Centavos.
 *
 * @param esperadoMp       paid orders by Mercado Pago, cancelled ones excluded
 * @param esperadoEfectivo paid orders in cash, cancelled ones excluded
 * @param cantidadPedidos  orders of the day not cancelled
 * @param porEstado        every state, in the order of the flow, with 0 when none
 * @param sinCobrar        not cancelled and not paid (a warning), by number
 * @param cierre           the stored close; null while the day is open
 */
public record CierreCajaVista(@NotNull LocalDate fecha, @NotNull Long esperadoMp, @NotNull Long esperadoEfectivo,
                              @NotNull Long esperadoTotal, @NotNull Integer cantidadPedidos,
                              @NotNull List<CantidadPorEstado> porEstado, @NotNull List<PedidoSinCobrar> sinCobrar,
                              @NotNull Long totalSinCobrar, CierreRegistrado cierre) { }
