package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.OrigenCompra;

import java.time.LocalDate;

/**
 * One row of the purchases list. Built straight from a query, never from a loaded
 * entity: listing purchases must not load their items.
 *
 * @param id            technical key, used by the actions (view, edit, void); never shown
 * @param codigo        what people see and say; shared by every version of an edited purchase
 * @param proveedor     free text, may be null
 * @param totalCentavos stored when the purchase was registered (V7)
 * @param cantidadItems counted in SQL, so the items themselves are not fetched
 */
public record CompraResumen(
        Long id,
        long codigo,
        LocalDate fecha,
        String proveedor,
        OrigenCompra origen,
        boolean anulada,
        long totalCentavos,
        int cantidadItems) { }
