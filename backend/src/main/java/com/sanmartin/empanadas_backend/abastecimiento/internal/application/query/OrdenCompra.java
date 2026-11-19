package com.sanmartin.empanadas_backend.abastecimiento.internal.application.query;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Sort order of the purchases list, from {@code orden=fecha,desc}. The field is a whitelist:
 * only the entity paths of {@link Campo} reach the query, never the client's string.
 *
 * @param campo     the column the person clicked
 * @param ascendente false = "de mayor a menor" (the first click)
 */
public record OrdenCompra(Campo campo, boolean ascendente) {

    /** The order the list always had: newest first. */
    public static final OrdenCompra POR_DEFECTO = new OrdenCompra(Campo.FECHA, false);

    public enum Campo {
        FECHA("fecha"),
        CODIGO("codigo"),
        PROVEEDOR("proveedor"),
        TOTAL("total");

        private final String clave;

        Campo(String clave) {
            this.clave = clave;
        }
    }

    /**
     * Parses {@code <campo>,<asc|desc>}. Null or blank = {@link #POR_DEFECTO}; anything else
     * that is not exactly a known field and direction is a 400, never silently ignored.
     */
    public static OrdenCompra parse(String orden) {
        if (orden == null || orden.isBlank()) {
            return POR_DEFECTO;
        }
        String[] partes = orden.split(",", -1);
        if (partes.length == 2 && (partes[1].equals("asc") || partes[1].equals("desc"))) {
            for (Campo campo : Campo.values()) {
                if (campo.clave.equals(partes[0])) {
                    return new OrdenCompra(campo, partes[1].equals("asc"));
                }
            }
        }
        throw new DatoInvalidoException("El orden \"%s\" no es válido: usá <campo>,asc o <campo>,desc con campo %s"
                .formatted(orden, Arrays.stream(Campo.values()).map(c -> c.clave).collect(Collectors.joining(", "))));
    }

    /**
     * The database sort. Ties fall back to the code and then the id, so pages never overlap;
     * purchases without supplier go last in both directions.
     */
    public Sort sort() {
        Sort.Direction direccion = ascendente ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort.Order principal = switch (campo) {
            case FECHA -> new Sort.Order(direccion, "fecha");
            case CODIGO -> new Sort.Order(direccion, "codigo");
            case PROVEEDOR -> new Sort.Order(direccion, "proveedor").ignoreCase().nullsLast();
            case TOTAL -> new Sort.Order(direccion, "totalCentavos");
        };
        return Sort.by(principal, new Sort.Order(direccion, "codigo"), new Sort.Order(direccion, "id"));
    }
}
