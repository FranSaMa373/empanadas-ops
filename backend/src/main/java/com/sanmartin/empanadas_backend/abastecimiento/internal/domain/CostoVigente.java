package com.sanmartin.empanadas_backend.abastecimiento.internal.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;

/**
 * Replacement-cost policy: a supply costs what its most recent purchase cost.
 * Pure function over the purchase history, so the cached value on the supply
 * can always be rebuilt from the facts.
 */
public final class CostoVigente {

    public static final int ESCALA = 6;

    private static final Comparator<CompraHistorica> MAS_RECIENTE =
            Comparator.comparing(CompraHistorica::fecha).thenComparing(CompraHistorica::compraId);

    private CostoVigente() { }

    /** @param validas purchase lines of one supply, voided purchases already excluded */
    public static Optional<BigDecimal> de(Collection<CompraHistorica> validas) {
        return validas.stream()
                .max(MAS_RECIENTE)
                .map(c -> porUnidad(c.costoCentavos(), c.cantidad()));
    }

    /**
     * Cost of one base unit (g, ml, u) for a line that cost {@code costoCentavos} in total.
     * The single place where this division and its rounding live.
     */
    public static BigDecimal porUnidad(long costoCentavos, BigDecimal cantidad) {
        return BigDecimal.valueOf(costoCentavos).divide(cantidad, ESCALA, RoundingMode.HALF_EVEN);
    }
}
