package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraItem;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CompraResponse(
        @NotNull Long id,
        @NotNull Long codigo,
        @NotNull LocalDate fecha,
        String proveedor,
        @NotNull OrigenCompra origen,
        @NotNull Boolean anulada,
        @NotNull Long totalCentavos,
        @NotNull List<Item> items,
        Long reemplazaA,
        Long reemplazadaPor) {

    /** cantidad is already in the supply's base unit. */
    public record Item(
            @NotNull Long insumoId,
            @NotNull String insumoNombre,
            @NotNull UnidadBase unidadBase,
            @NotNull BigDecimal cantidad,
            @NotNull Long costoCentavos) {

        static Item de(CompraItem i) {
            return new Item(i.getInsumo().getId(), i.getInsumo().getNombre(), i.getInsumo().getUnidadBase(),
                    i.getCantidad(), i.getCostoCentavos());
        }
    }

    /** @param reemplazadaPor id of the correction that replaced this purchase, or null */
    static CompraResponse de(Compra c, Long reemplazadaPor) {
        return new CompraResponse(c.getId(), c.getCodigo(), c.getFecha(), c.getProveedor(), c.getOrigen(), c.isAnulada(),
                c.getTotalCentavos(), c.getItems().stream().map(Item::de).toList(), c.getReemplazaA(), reemplazadaPor);
    }
}
