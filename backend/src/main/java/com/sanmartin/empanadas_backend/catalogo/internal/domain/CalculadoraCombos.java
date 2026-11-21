package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The cheapest price of an order: any number of combos (the same one can repeat) plus the rest by
 * unit ("si un cliente te compra 2 docenas sin lomo y hay una oferta que lo abarca deberias tomarla").
 * Pure function.
 * <p>
 * A combo takes empanadas only of the tarifas it admits, so the search works on how many empanadas
 * of each tarifa are left, not on products: all empanadas of a tarifa cost the same. Exact dynamic
 * programming over every vector of remaining counts per tarifa {@code s ≤ n}:
 * {@code best(s) = min(Σ s_t·precio_t, min over combo c and split d of c's cantidad among its tarifas
 * with d ≤ s of precio_c + best(s − d))}.
 * <p>
 * Cost: {@code O(S · Σ_c D_c)} time and {@code O(S)} memory, where {@code S = Π (n_t + 1)} over the
 * tarifas some useful combo admits and {@code D_c = C(cantidad_c + a_c − 1, a_c − 1)} the ways to split
 * combo {@code c} among its {@code a_c} tarifas present in the order. Combos that can never be cheaper
 * than by unit, or that do not fit, are dropped first. A shop order (≤ ~200 empanadas, ≤ ~10 combos,
 * Común + Lomo) is far below {@link #LIMITE_OPERACIONES} and {@link #MAX_ESTADOS}; beyond them the order is priced by unit and
 * {@link PrecioConCombos#limiteSuperado()} says so.
 * <p>
 * Ties: lower total, then fewer combos, then the lowest combo ids (sorted ids compared in order).
 * Products fill the combos in the order they first appear; the last ones are the loose units.
 */
public final class CalculadoraCombos {

    /** ≈ tens of milliseconds of work. */
    public static final long LIMITE_OPERACIONES = 20_000_000L;

    /** Memory guard: four arrays of this length (≈ 20 MB). */
    static final long MAX_ESTADOS = 1_000_000L;

    private CalculadoraCombos() {
    }

    public static PrecioConCombos optimo(List<LineaTarifada> lineas, List<OpcionCombo> combos, boolean usarCombos) {
        return optimo(lineas, combos, usarCombos, LIMITE_OPERACIONES);
    }

    static PrecioConCombos optimo(List<LineaTarifada> lineas, List<OpcionCombo> combos, boolean usarCombos,
                                  long limiteOperaciones) {
        List<LineaTarifada> productos = juntarPorProducto(lineas);
        Map<Long, Long> precioDeTarifa = new LinkedHashMap<>();
        Map<Long, Integer> cantidadDeTarifa = new LinkedHashMap<>();
        long porUnidad = 0;
        for (LineaTarifada l : productos) {
            Long previo = precioDeTarifa.putIfAbsent(l.tarifaId(), l.precioUnidad());
            if (previo != null && previo != l.precioUnidad()) {
                throw new IllegalArgumentException("La tarifa %d tiene dos precios".formatted(l.tarifaId()));
            }
            cantidadDeTarifa.merge(l.tarifaId(), l.cantidad(), Integer::sum);
            porUnidad = Math.addExact(porUnidad, Math.multiplyExact(l.cantidad(), l.precioUnidad()));
        }
        if (!usarCombos) {
            return porUnidad(productos, porUnidad, false);
        }

        List<OpcionCombo> utiles = utiles(combos, precioDeTarifa, cantidadDeTarifa);
        if (utiles.isEmpty()) {
            return porUnidad(productos, porUnidad, false);
        }

        // Dimensions: tarifas some useful combo admits, in order of appearance. The rest are always loose.
        List<Long> dims = new ArrayList<>();
        for (Long tarifa : cantidadDeTarifa.keySet()) {
            if (utiles.stream().anyMatch(u -> u.tarifaIds().contains(tarifa))) {
                dims.add(tarifa);
            }
        }
        int k = dims.size();
        int[] n = new int[k];
        long[] precio = new long[k];
        int[] paso = new int[k];
        long estados = 1;
        for (int i = 0; i < k; i++) {
            n[i] = cantidadDeTarifa.get(dims.get(i));
            precio[i] = precioDeTarifa.get(dims.get(i));
            paso[i] = (int) Math.min(estados, Integer.MAX_VALUE);
            estados = multiplicar(estados, n[i] + 1L);
        }
        int[][] admitidas = new int[utiles.size()][];
        long porEstado = 0;
        for (int c = 0; c < utiles.size(); c++) {
            OpcionCombo combo = utiles.get(c);
            admitidas[c] = java.util.stream.IntStream.range(0, k)
                    .filter(i -> combo.tarifaIds().contains(dims.get(i))).toArray();
            porEstado = sumar(porEstado, formas(combo.cantidad(), admitidas[c].length));
        }
        if (estados > MAX_ESTADOS || multiplicar(estados, porEstado) > limiteOperaciones) {
            return porUnidad(productos, porUnidad, true);
        }

        BusquedaCombos b = new BusquedaCombos((int) estados, k, n, precio, paso, utiles, admitidas);
        b.resolver();
        int fin = (int) estados - 1;

        int[] usos = b.usos(fin);
        int[] sueltasPorDim = b.vector(b.hoja(fin));
        Map<Long, Integer> enCombos = new LinkedHashMap<>();
        for (int i = 0; i < k; i++) {
            enCombos.put(dims.get(i), n[i] - sueltasPorDim[i]);
        }
        List<UsoCombo> aplicados = new ArrayList<>();
        long total = 0;
        for (int c = 0; c < usos.length; c++) {
            if (usos[c] > 0) {
                aplicados.add(new UsoCombo(utiles.get(c).comboId(), usos[c]));
                total = Math.addExact(total, Math.multiplyExact(usos[c], utiles.get(c).precio()));
            }
        }
        List<SueltasProducto> resultado = new ArrayList<>();
        for (LineaTarifada l : productos) {
            int restantes = enCombos.getOrDefault(l.tarifaId(), 0);
            int alCombo = Math.min(restantes, l.cantidad());
            enCombos.put(l.tarifaId(), restantes - alCombo);
            int sueltas = l.cantidad() - alCombo;
            long subtotal = Math.multiplyExact(sueltas, l.precioUnidad());
            resultado.add(new SueltasProducto(l.productoId(), l.cantidad(), sueltas, l.precioUnidad(), subtotal));
            total = Math.addExact(total, subtotal);
        }
        return new PrecioConCombos(total, porUnidad, List.copyOf(aplicados), List.copyOf(resultado), false);
    }

    // ---------- preparation ----------

    private static List<LineaTarifada> juntarPorProducto(List<LineaTarifada> lineas) {
        Map<Long, LineaTarifada> porProducto = new LinkedHashMap<>();
        for (LineaTarifada l : lineas) {
            if (l.cantidad() <= 0) {
                throw new IllegalArgumentException("Cantidad no positiva del producto %d".formatted(l.productoId()));
            }
            porProducto.merge(l.productoId(), l, (a, b) -> {
                if (!a.tarifaId().equals(b.tarifaId()) || a.precioUnidad() != b.precioUnidad()) {
                    throw new IllegalArgumentException("El producto %d tiene dos tarifas".formatted(a.productoId()));
                }
                return new LineaTarifada(a.productoId(), a.tarifaId(), Math.addExact(a.cantidad(), b.cantidad()),
                        a.precioUnidad());
            });
        }
        return List.copyOf(porProducto.values());
    }

    /**
     * Combos that can lower the price, by id. A combo whose price is ≥ its cantidad × the dearest
     * admitted tarifa in the order never saves anything, and on a tie fewer combos win: dropped.
     */
    private static List<OpcionCombo> utiles(List<OpcionCombo> combos, Map<Long, Long> precioDeTarifa,
                                     Map<Long, Integer> cantidadDeTarifa) {
        return combos.stream()
                .sorted(Comparator.comparing(OpcionCombo::comboId))
                .filter(c -> {
                    long caben = 0;
                    long masCara = 0;
                    for (Long tarifa : c.tarifaIds()) {
                        if (cantidadDeTarifa.containsKey(tarifa)) {
                            caben += cantidadDeTarifa.get(tarifa);
                            masCara = Math.max(masCara, precioDeTarifa.get(tarifa));
                        }
                    }
                    return c.cantidad() > 0 && caben >= c.cantidad()
                            && c.precio() < multiplicar(c.cantidad(), masCara);
                })
                .toList();
    }

    private static PrecioConCombos porUnidad(List<LineaTarifada> productos, long total, boolean limiteSuperado) {
        List<SueltasProducto> sueltas = productos.stream()
                .map(l -> new SueltasProducto(l.productoId(), l.cantidad(), l.cantidad(), l.precioUnidad(),
                        Math.multiplyExact(l.cantidad(), l.precioUnidad())))
                .toList();
        return new PrecioConCombos(total, total, List.of(), sueltas, limiteSuperado);
    }

    /** C(cantidad + a − 1, a − 1): ways to split a combo among a tarifas (saturating). */
    private static long formas(int cantidad, int a) {
        long r = 1;
        for (int i = 1; i < a; i++) {
            r = multiplicar(r, cantidad + i) / i;
            if (r == Long.MAX_VALUE) {
                return r;
            }
        }
        return r;
    }

    private static long multiplicar(long a, long b) {
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    private static long sumar(long a, long b) {
        try {
            return Math.addExact(a, b);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }
}
