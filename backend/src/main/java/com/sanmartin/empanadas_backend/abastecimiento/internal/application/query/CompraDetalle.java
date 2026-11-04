package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

import jakarta.validation.constraints.NotNull;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CodigoCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Compra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CompraItem;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.CostoVigente;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything about one purchase, for the "Ver detalles" dialog. Only requested
 * when it is opened, so the list never pays for loading items.
 *
 * @param codigoVisible the code as people see it ("CO-12"); {@code codigo} is its number
 * @param fecha     when it was bought
 * @param cargadaEn when it was loaded into the system
 */
public record CompraDetalle(
        @NotNull Long id,
        @NotNull long codigo,
        @NotNull String codigoVisible,
        @NotNull LocalDate fecha,
        @NotNull Instant cargadaEn,
        String proveedor,
        @NotNull OrigenCompra origen,
        @NotNull boolean anulada,
        @NotNull long totalCentavos,
        @NotNull List<Item> items) {

    /**
     * @param cantidad      in the supply's base unit (1500 g)
     * @param costoCentavos what this line cost in total
     * @param costoUnitario what one base unit cost in THIS purchase (not the supply's current cost)
     */
    public record Item(
            @NotNull Long insumoId,
            @NotNull String insumoNombre,
            @NotNull UnidadBase unidadBase,
            @NotNull BigDecimal cantidad,
            @NotNull long costoCentavos,
            @NotNull BigDecimal costoUnitario) {

        static Item de(CompraItem i) {
            return new Item(i.getInsumo().getId(), i.getInsumo().getNombre(), i.getInsumo().getUnidadBase(),
                    i.getCantidad(), i.getCostoCentavos(), CostoVigente.porUnidad(i.getCostoCentavos(), i.getCantidad()));
        }
    }

    /** Must be called inside the transaction that loaded the purchase: it reads the items. */
    public static CompraDetalle de(Compra c) {
        return new CompraDetalle(c.getId(), c.getCodigo(), CodigoCompra.de(c.getCodigo()).formato(), c.getFecha(), c.getCreadoEn(), c.getProveedor(),
                c.getOrigen(), c.isAnulada(), c.getTotalCentavos(), c.getItems().stream().map(Item::de).toList());
    }
}
