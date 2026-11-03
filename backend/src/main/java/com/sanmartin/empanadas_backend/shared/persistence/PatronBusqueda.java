package com.sanmartin.empanadas_backend.shared.persistence;

import java.util.Locale;

/**
 * Turns what a person types in a search box into a SQL LIKE pattern meaning "contains".
 * Queries using it must declare the escape character: {@code ... like :patron escape '\'}.
 */
public final class PatronBusqueda {

    private PatronBusqueda() { }

    /**
     * "Queso " -> "%queso%"; "50%" -> "%50\%%" (the % is literal, not a wildcard).
     *
     * @return null when there is nothing to search for, so the query applies no filter
     */
    public static String contiene(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String escapado = texto.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")   // first the escape char itself, or it would escape what follows
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
