package com.sanmartin.empanadas_backend.catalogo;

/**
 * The margin of one empanada of a product, as other modules see it. Centavos.
 *
 * @param precioUnidad null while its tarifa has no price
 * @param costoUnidad  null unless its recipe cost is complete
 * @param margenUnidad precio − costo; null when either is missing
 */
public record MargenUnidad(Long productoId, String nombre, Long precioUnidad, Long costoUnidad, Long margenUnidad) { }
