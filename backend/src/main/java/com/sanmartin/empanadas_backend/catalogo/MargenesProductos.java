package com.sanmartin.empanadas_backend.catalogo;

import java.util.List;

/**
 * Public read port: the contribution margin of one empanada of each active product, for modules
 * that need it (break-even in {@code finanzas}). Same figures as the catalog's margins screen.
 */
public interface MargenesProductos {

    /** Every active product, sorted by name. */
    List<MargenUnidad> margenesPorUnidad();
}
