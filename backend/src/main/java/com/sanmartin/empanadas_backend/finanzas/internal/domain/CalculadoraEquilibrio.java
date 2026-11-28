package com.sanmartin.empanadas_backend.finanzas.internal.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * How many empanadas cover the fixed costs: weekly fixed costs ÷ margin per empanada, rounded up,
 * shown in dozens per week and per day. The product that leaves the most gives the minimum and the
 * one that leaves the least the maximum.
 */
public final class CalculadoraEquilibrio {

    private static final BigDecimal DOCENA = BigDecimal.valueOf(12);

    private CalculadoraEquilibrio() { }

    /**
     * @param semanal     fixed costs per week, centavos
     * @param diasAbiertos days the shop opens a week (0–7; 0 = closed all week: no per-day figure)
     * @param productos   active products in the order to name them; ties keep the first
     */
    public static PuntoEquilibrio calcular(long semanal, int diasAbiertos, List<ProductoEquilibrio> productos) {
        if (semanal < 0) {
            throw new IllegalArgumentException("Los costos fijos no pueden ser negativos");
        }
        if (diasAbiertos < 0 || diasAbiertos > 7) {
            throw new IllegalArgumentException("Los días abiertos tienen que ser entre 0 y 7");
        }
        List<String> sinMargen = productos.stream().filter(p -> p.margenUnidad() == null)
                .map(ProductoEquilibrio::nombre).toList();
        List<String> noCubren = productos.stream().filter(p -> p.margenUnidad() != null && p.margenUnidad() <= 0)
                .map(ProductoEquilibrio::nombre).toList();

        if (semanal == 0) {
            EscenarioEquilibrio cero = escenario(null, null, 0, diasAbiertos);
            return new PuntoEquilibrio(cero, cero, sinMargen, noCubren);
        }

        List<ProductoEquilibrio> positivos = productos.stream()
                .filter(p -> p.margenUnidad() != null && p.margenUnidad() > 0).toList();
        // Explicit reduce: on equal margins the first product (by the caller's order) wins.
        Optional<ProductoEquilibrio> masDeja = positivos.stream()
                .reduce((a, b) -> b.margenUnidad() > a.margenUnidad() ? b : a);
        Optional<ProductoEquilibrio> menosDeja = positivos.stream()
                .reduce((a, b) -> b.margenUnidad() < a.margenUnidad() ? b : a);

        EscenarioEquilibrio minimo = masDeja.map(p -> escenarioDe(p, semanal, diasAbiertos)).orElse(null);
        EscenarioEquilibrio maximo = noCubren.isEmpty()
                ? menosDeja.map(p -> escenarioDe(p, semanal, diasAbiertos)).orElse(null)
                : null;
        return new PuntoEquilibrio(minimo, maximo, sinMargen, noCubren);
    }

    private static EscenarioEquilibrio escenarioDe(ProductoEquilibrio p, long semanal, int dias) {
        return escenario(p.nombre(), p.margenUnidad(), Math.ceilDiv(semanal, p.margenUnidad()), dias);
    }

    /** Both dozens come from the whole empanadas, so the per-day figure is not a rounding of a rounding. */
    private static EscenarioEquilibrio escenario(String producto, Long margen, long empanadas, int dias) {
        BigDecimal cantidad = BigDecimal.valueOf(empanadas);
        BigDecimal docenasSemana = cantidad.divide(DOCENA, 1, RoundingMode.HALF_UP);
        BigDecimal docenasDia = dias == 0 ? null
                : cantidad.divide(DOCENA.multiply(BigDecimal.valueOf(dias)), 1, RoundingMode.HALF_UP);
        return new EscenarioEquilibrio(producto, margen, empanadas, docenasSemana, docenasDia);
    }
}
