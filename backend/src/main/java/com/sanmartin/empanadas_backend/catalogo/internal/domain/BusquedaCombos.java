package com.sanmartin.empanadas_backend.catalogo.internal.domain;

import java.util.List;

/**
 * The search of {@link CalculadoraCombos}: bottom-up DP; a state is the mixed-radix index of the
 * remaining counts per tarifa.
 */
final class BusquedaCombos {

    private final int k;
    private final int[] n;
    private final long[] precio;
    private final int[] paso;
    private final List<OpcionCombo> utiles;
    private final int[][] admitidas;

    private final long[] costo;
    private final int[] cuantos;
    private final int[] combo;   // last combo applied, −1 = all loose
    private final int[] previo;  // state before that combo

    private final int[] actual;
    private int estado;

    BusquedaCombos(int estados, int k, int[] n, long[] precio, int[] paso, List<OpcionCombo> utiles, int[][] admitidas) {
        this.k = k;
        this.n = n;
        this.precio = precio;
        this.paso = paso;
        this.utiles = utiles;
        this.admitidas = admitidas;
        this.costo = new long[estados];
        this.cuantos = new int[estados];
        this.combo = new int[estados];
        this.previo = new int[estados];
        this.actual = new int[k];
    }

    void resolver() {
        for (estado = 0; estado < costo.length; estado++) {
            int[] v = vector(estado);
            System.arraycopy(v, 0, actual, 0, k);
            long suelto = 0;
            for (int i = 0; i < k; i++) {
                suelto += actual[i] * precio[i];
            }
            costo[estado] = suelto;
            cuantos[estado] = 0;
            combo[estado] = -1;
            previo[estado] = estado;
            for (int c = 0; c < utiles.size(); c++) {
                repartir(c, 0, utiles.get(c).cantidad(), 0);
            }
        }
    }

    /** Every split of the combo's remaining {@code resto} among its admitted tarifas from {@code j} on. */
    private void repartir(int c, int j, int resto, int restar) {
        int[] tarifas = admitidas[c];
        int dim = tarifas[j];
        if (j == tarifas.length - 1) {
            if (resto <= actual[dim]) {
                probar(c, estado - restar - resto * paso[dim]);
            }
            return;
        }
        for (int d = Math.min(resto, actual[dim]); d >= 0; d--) {
            repartir(c, j + 1, resto - d, restar + d * paso[dim]);
        }
    }

    private void probar(int c, int desde) {
        long candidato = costo[desde] + utiles.get(c).precio();
        int cantidad = cuantos[desde] + 1;
        if (candidato < costo[estado]
                || candidato == costo[estado] && cantidad < cuantos[estado]
                || candidato == costo[estado] && cantidad == cuantos[estado] && menoresIds(desde, c, estado)) {
            costo[estado] = candidato;
            cuantos[estado] = cantidad;
            combo[estado] = c;
            previo[estado] = desde;
        }
    }

    /**
     * Whether combos(desde) + c, as sorted ids, come before combos(otro). Combos are indexed by id,
     * so the first index where the counts differ decides: more of the smaller id = smaller list.
     */
    private boolean menoresIds(int desde, int c, int otro) {
        int[] a = usos(desde);
        a[c]++;
        int[] b = usos(otro);
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return a[i] > b[i];
            }
        }
        return false;
    }

    int[] usos(int s) {
        int[] usos = new int[utiles.size()];
        while (combo[s] >= 0) {
            usos[combo[s]]++;
            s = previo[s];
        }
        return usos;
    }

    /** The state reached once every combo of {@code s} is taken out: its loose empanadas. */
    int hoja(int s) {
        while (combo[s] >= 0) {
            s = previo[s];
        }
        return s;
    }

    int[] vector(int s) {
        int[] v = new int[k];
        for (int i = 0; i < k; i++) {
            v[i] = (s / paso[i]) % (n[i] + 1);
        }
        return v;
    }
}
