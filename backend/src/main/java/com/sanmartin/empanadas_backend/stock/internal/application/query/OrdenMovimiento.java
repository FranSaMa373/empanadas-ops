package com.sanmartin.empanadas_backend.stock.internal.application.query;

import com.sanmartin.empanadas_backend.shared.exception.DatoInvalidoException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Sort order of the movements list, from {@code orden=fecha,desc}. The field is a whitelist: only
 * the entity paths of {@link Campo} reach the query, never the client's string. Item and user
 * names come from other modules (added after the page is read), so the database cannot sort by them.
 *
 * @param campo      the column the person clicked
 * @param ascendente false = "de mayor a menor" (the first click)
 */
public record OrdenMovimiento(Campo campo, boolean ascendente) {

    /** The order the list always had: newest first. */
    public static final OrdenMovimiento POR_DEFECTO = new OrdenMovimiento(Campo.FECHA, false);

    public enum Campo {
        FECHA("fecha"),
        TIPO("tipo"),
        ORIGEN("origen"),
        CANTIDAD("cantidad"),
        SALDO("saldo");

        private final String clave;

        Campo(String clave) {
            this.clave = clave;
        }
    }

    /**
     * Parses {@code <campo>,<asc|desc>}. Null or blank = {@link #POR_DEFECTO}; anything else
     * that is not exactly a known field and direction is a 400, never silently ignored.
     */
    public static OrdenMovimiento parse(String orden) {
        if (orden == null || orden.isBlank()) {
            return POR_DEFECTO;
        }
        String[] partes = orden.split(",", -1);
        if (partes.length == 2 && (partes[1].equals("asc") || partes[1].equals("desc"))) {
            for (Campo campo : Campo.values()) {
                if (campo.clave.equals(partes[0])) {
                    return new OrdenMovimiento(campo, partes[1].equals("asc"));
                }
            }
        }
        throw new DatoInvalidoException("El orden \"%s\" no es válido: usá <campo>,asc o <campo>,desc con campo %s"
                .formatted(orden, Arrays.stream(Campo.values()).map(c -> c.clave).collect(Collectors.joining(", "))));
    }

    /**
     * The origin as the table words it, alphabetically: Agregado por pedido, Ajuste, Anulación de, Cancelación de pedido,
     * Compra, Corrección de, Manual (both manual origins), Pedido, Producción (the empanadas made and
     * the supplies they used), Producción por pedido. The codes' own order would put "Producción"
     * (CONSUMO_PRODUCCION) between Compra and Corrección.
     * Keep in step with the frontend's labels (stockVista.ts). In parentheses: Spring Data only
     * leaves an unsafe sort unqualified when it does not look like a property ("case" would get "m.").
     */
    private static final String ORIGEN_COMO_SE_LEE = """
            (case m.origen
                when 'AGREGADO_PEDIDO' then 0
                when 'AJUSTE' then 1
                when 'ANULACION_COMPRA' then 2
                when 'CANCELACION_PEDIDO' then 3
                when 'COMPRA' then 4
                when 'CORRECCION_COMPRA' then 5
                when 'EGRESO_MANUAL' then 6
                when 'INGRESO_MANUAL' then 6
                when 'PEDIDO' then 7
                when 'PRODUCCION' then 8
                when 'CONSUMO_PRODUCCION' then 8
                when 'PRODUCCION_PEDIDO' then 9
            end)""";

    /**
     * The database sort, always ending in the id so pages never overlap. The date is the ledger
     * order (the id: movements are written in time order, and the index covers it). The quantity
     * sorts by its size, not its sign: the table shows ingress and egress without sign.
     */
    public Sort sort() {
        Sort.Direction direccion = ascendente ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort principal = switch (campo) {
            case FECHA -> Sort.unsorted();
            case TIPO -> Sort.by(direccion, "tipo");
            // Expressions, not paths: "m" is the alias of MovimientoRepository.search.
            case ORIGEN -> JpaSort.unsafe(direccion, ORIGEN_COMO_SE_LEE);
            case CANTIDAD -> JpaSort.unsafe(direccion, "abs(m.cantidad)");
            case SALDO -> Sort.by(direccion, "saldo");
        };
        return principal.and(Sort.by(direccion, "id"));
    }
}
