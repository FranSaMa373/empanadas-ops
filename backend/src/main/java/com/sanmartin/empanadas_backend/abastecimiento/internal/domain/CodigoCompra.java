package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The business identifier of a purchase as people see and type it: number 12 is "CO-12".
 * The database keeps the number ({@code compra.codigo}, bigint) for ordering and the sequence;
 * this value object is the only place that knows the text format.
 *
 * @param numero always positive
 */
public record CodigoCompra(long numero) {

    public static final String PREFIJO = "CO-";

    /**
     * Optional "CO-" prefix (any case), then 1 to 18 digits (always fits a long).
     * Leading zeros are accepted so "CO-000012" (how the old screens showed it) still finds 12.
     */
    private static final Pattern TEXTO = Pattern.compile("(?:CO-)?(\\d{1,18})");

    public CodigoCompra {
        if (numero <= 0) {
            throw new IllegalArgumentException("A purchase code must be positive: " + numero);
        }
    }

    public static CodigoCompra de(long numero) {
        return new CodigoCompra(numero);
    }

    /** "CO-12": prefix, no zero padding. */
    public String formato() {
        return PREFIJO + numero;
    }

    /**
     * Reads what a person typed: "CO-12", "co-12", " CO-12 " and the bare "12" are code 12.
     * Anything else ("CO-", "CO-x", "-3", "CO-0") is not a code: empty, never an exception,
     * so a search box can fall back to a text search.
     */
    public static Optional<CodigoCompra> parse(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        var match = TEXTO.matcher(texto.strip().toUpperCase(Locale.ROOT));
        if (!match.matches()) {
            return Optional.empty();
        }
        long numero = Long.parseLong(match.group(1));
        return numero > 0 ? Optional.of(new CodigoCompra(numero)) : Optional.empty();
    }

    @Override
    public String toString() {
        return formato();
    }
}
