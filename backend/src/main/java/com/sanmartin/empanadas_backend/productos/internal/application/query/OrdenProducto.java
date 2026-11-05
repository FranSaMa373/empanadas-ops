package com.sanmartin.empanadas_backend.productos.internal.application.query;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.springframework.data.domain.Sort;

/**
 * Sort order of the products list, from {@code orden=nombre,asc}. Only the name sorts: the cost is
 * computed on read for each page (it is not a column), so the database cannot order by it.
 *
 * @param ascendente true = A to Z
 */
public record OrdenProducto(boolean ascendente) {

    public static final OrdenProducto POR_DEFECTO = new OrdenProducto(true);

    /** Parses {@code nombre,<asc|desc>}. Null or blank = {@link #POR_DEFECTO}; anything else is a 400. */
    public static OrdenProducto parse(String orden) {
        if (orden == null || orden.isBlank()) {
            return POR_DEFECTO;
        }
        return switch (orden) {
            case "nombre,asc" -> new OrdenProducto(true);
            case "nombre,desc" -> new OrdenProducto(false);
            default -> throw new DatoInvalidoException(
                    "El orden \"%s\" no es válido: usá nombre,asc o nombre,desc".formatted(orden));
        };
    }

    /** Case-insensitive name, then the id so pages never overlap. */
    public Sort sort() {
        Sort.Direction direccion = ascendente ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(new Sort.Order(direccion, "nombre").ignoreCase(), new Sort.Order(direccion, "id"));
    }
}
