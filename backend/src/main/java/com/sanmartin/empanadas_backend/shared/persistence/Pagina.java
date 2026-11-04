package com.sanmartin.empanadas_backend.shared.persistence;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * One page of results, in our own shape. Services return this instead of Spring's
 * {@link Page}: its JSON is not a stable contract, and callers should not depend on Spring Data.
 *
 * @param contenido    the rows of this page
 * @param pagina       zero-based index of this page
 * @param tamanio      requested rows per page (the last page may hold fewer)
 * @param total        rows matching the filters, across every page ("de 47 compras")
 * @param totalPaginas how many pages those rows fill (0 when there are none)
 */
public record Pagina<T>(List<T> contenido, int pagina, int tamanio, long total, int totalPaginas) {

    public static <T> Pagina<T> de(Page<T> page) {
        return new Pagina<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
