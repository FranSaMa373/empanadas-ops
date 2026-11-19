package com.sanmartin.empanadas_backend.productos.internal.domain;

import com.sanmartin.empanadas_backend.productos.EstadoCosto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;

/**
 * Direct cost of one empanada: Σ(raw quantity × current unit cost) / rinde, rounded ONCE at the end.
 * Pure function: computed on every read, never stored, so it can never be stale.
 *
 * @param centavosPorUnidad null unless {@link EstadoCosto#COMPLETO}: a partial sum would lie
 * @param insumosSinCosto   how many supplies of the recipe were never bought
 */
public record CostoReceta(EstadoCosto estado, Long centavosPorUnidad, int insumosSinCosto) {

    public static CostoReceta sinReceta() {
        return new CostoReceta(EstadoCosto.SIN_RECETA, null, 0);
    }

    /**
     * @param costoUnitarioDe centavos per base unit of a supply; null = never bought
     */
    public static CostoReceta de(int rinde, Collection<LineaReceta> lineas, Function<Long, BigDecimal> costoUnitarioDe) {
        BigDecimal total = BigDecimal.ZERO;
        int sinCosto = 0;
        for (LineaReceta linea : lineas) {
            BigDecimal unitario = costoUnitarioDe.apply(linea.insumoId());
            if (unitario == null) {
                sinCosto++;
            } else {
                total = total.add(linea.cantidad().multiply(unitario)); // exact: no rounding yet
            }
        }
        if (sinCosto > 0) {
            return new CostoReceta(EstadoCosto.INCOMPLETO, null, sinCosto);
        }
        long centavos = total.divide(BigDecimal.valueOf(rinde), 0, RoundingMode.HALF_EVEN).longValueExact();
        return new CostoReceta(EstadoCosto.COMPLETO, centavos, 0);
    }

    public CostoReceta {
        Objects.requireNonNull(estado);
    }
}
