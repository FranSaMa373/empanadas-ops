package com.sanmartin.empanadas_backend.productos.internal.application.query;

/** One row of the list page as the database returns it, before the cost is added. */
public record FilaProducto(Long id, String nombre, String nombreCorto, int ordenComanda, boolean activo) { }
