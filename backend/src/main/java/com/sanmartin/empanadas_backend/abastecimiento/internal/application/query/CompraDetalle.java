package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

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
 * @param fecha     when it was bought
 * @param cargadaEn when it was loaded into the system
 */
public record CompraDetalle(
        Long id,
        long codigo,
        LocalDate fecha,
        Instant cargadaEn,
        String proveedor,
        OrigenCompra origen,
        boolean anulada,
        long totalCentavos,
        List<Item> items) {

    /**
     * @param cantidad      in the supply's base unit (1500 g)
     * @param costoCentavos what this line cost in total
     * @param costoUnitario what one base unit cost in THIS purchase (not the supply's current cost)
     */
    public record Item(
            Long insumoId,
            String insumoNombre,
            UnidadBase unidadBase,
            BigDecimal cantidad,
            long costoCentavos,
            BigDecimal costoUnitario) {

        static Item de(CompraItem i) {
            return new Item(i.getInsumo().getId(), i.getInsumo().getNombre(), i.getInsumo().getUnidadBase(),
                    i.getCantidad(), i.getCostoCentavos(), CostoVigente.porUnidad(i.getCostoCentavos(), i.getCantidad()));
        }
    }

    /** Must be called inside the transaction that loaded the purchase: it reads the items. */
    public static CompraDetalle de(Compra c) {
        return new CompraDetalle(c.getId(), c.getCodigo(), c.getFecha(), c.getCreadoEn(), c.getProveedor(),
                c.getOrigen(), c.isAnulada(), c.getTotalCentavos(), c.getItems().stream().map(Item::de).toList());
    }
}
