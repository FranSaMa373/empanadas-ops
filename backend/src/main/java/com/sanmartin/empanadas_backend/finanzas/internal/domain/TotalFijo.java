package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A sum of fixed costs kept exact as centavos per year: every frequency is a whole number of
 * payments a year, so weekly = anual / 52 and monthly = anual / 12 (= weekly × 52/12) are exact
 * rationals. Each total is rounded once to centavos (HALF_EVEN) when read, never line by line.
 */
public record TotalFijo(long anual) {

    public static final TotalFijo CERO = new TotalFijo(0);

    private static final BigDecimal SEMANAS = BigDecimal.valueOf(52);
    private static final BigDecimal MESES = BigDecimal.valueOf(12);

    public static TotalFijo de(long monto, Frecuencia frecuencia) {
        return new TotalFijo(Math.multiplyExact(monto, frecuencia.vecesPorAnio()));
    }

    public TotalFijo mas(TotalFijo otro) {
        return new TotalFijo(Math.addExact(anual, otro.anual));
    }

    /** Centavos per week. */
    public long semanal() {
        return BigDecimal.valueOf(anual).divide(SEMANAS, 0, RoundingMode.HALF_EVEN).longValueExact();
    }

    /** Centavos per month. */
    public long mensual() {
        return BigDecimal.valueOf(anual).divide(MESES, 0, RoundingMode.HALF_EVEN).longValueExact();
    }
}
