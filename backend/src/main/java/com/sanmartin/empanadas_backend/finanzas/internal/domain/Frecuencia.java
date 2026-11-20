package com.sanmartin.empanadas_backend.finanzas.internal.domain;

/**
 * How often a fixed cost is paid. Amounts are loaded as they come and normalized with a year of
 * 52 weeks and 12 months (a month = 52/12 ≈ 4,33 weeks), see {@link TotalFijo}.
 */
public enum Frecuencia {
    SEMANAL(52),
    /**
     * Twice a month: in Argentina a "quincena" is half a month (sueldos on the 15th and the last
     * day), not every two weeks. So 24 payments a year, not 26.
     */
    QUINCENAL(24),
    MENSUAL(12),
    BIMESTRAL(6),
    ANUAL(1);

    private final int vecesPorAnio;

    Frecuencia(int vecesPorAnio) {
        this.vecesPorAnio = vecesPorAnio;
    }

    public int vecesPorAnio() {
        return vecesPorAnio;
    }
}
