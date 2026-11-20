package com.sanmartin.empanadas_backend.pedidos.internal.application.query;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The live price of the order screen, nothing stored (S12). Centavos.
 *
 * @param ahorro         totalPorUnidad − total ("Se aplicó … · ahorra $ X")
 * @param limiteSuperado the order was too big to search combos: priced by unit
 */
public record CotizacionPedido(@NotNull Long total, @NotNull Long totalPorUnidad, @NotNull Long ahorro,
                               @NotNull List<PedidoComboVista> combos, @NotNull Integer cantidadEmpanadas,
                               @NotNull Integer horno, @NotNull Integer fritas, @NotNull Boolean limiteSuperado) { }
