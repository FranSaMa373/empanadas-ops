package com.sanmartin.empanadas_backend.demo;

import com.sanmartin.empanadas_backend.demo.CatalogoDemo.Combo;
import com.sanmartin.empanadas_backend.demo.CatalogoDemo.Insumo;
import com.sanmartin.empanadas_backend.demo.CatalogoDemo.Intervalo;
import com.sanmartin.empanadas_backend.demo.CatalogoDemo.Producto;
import com.sanmartin.empanadas_backend.demo.CatalogoDemo.Unidad;
import com.sanmartin.empanadas_backend.shared.config.ClockConfig;
import com.sanmartin.empanadas_backend.usuarios.CuentasDemo;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Writes the demo shop on a freshly migrated database: the catalog of {@link CatalogoDemo}, then ~13 weeks of
 * history simulated day by day, the way the app would have recorded it:
 * <ul>
 *   <li>purchases every Wednesday from each wholesaler, prices rising ~3 % a month, each one an INGRESO
 *       (COMPRA) per line; one purchase corrected (a new version with the same code and a net
 *       CORRECCION_COMPRA) and one loaded twice and voided (ANULACION_COMPRA);</li>
 *   <li>before the last 4 weeks the owner wrote down what the shop used each week (EGRESO_MANUAL);</li>
 *   <li>in the last 4 weeks, on every open day: the morning's production with "Usar insumos actuales"
 *       (PRODUCCION and its CONSUMO_PRODUCCION, linked by lote), then the night's orders with frozen prices and
 *       the cheapest combos; printing takes the empanadas (PEDIDO), cancelling a printed order gives them back
 *       (CANCELACION_PEDIDO); a cash close per past day;</li>
 *   <li>today a few orders on the live board, one in each active state.</li>
 * </ul>
 * Every movement stores the balance after it, ledger order (id) is time order and no balance goes below zero.
 * Deterministic for a given "now" (fixed seed).
 */
final class GeneradorDemo {

    private static final BigDecimal DOCENA = BigDecimal.valueOf(12);
    private static final int ESCALA_STOCK = 4;
    private static final int ESCALA_COSTO = 6;
    private static final double INFLACION_MENSUAL = 0.03;
    private static final int SEMANAS = 13;
    private static final int DIAS_CON_PEDIDOS = 27;
    private static final String INSUMO = "INSUMO";
    private static final String PRODUCTO = "PRODUCTO";

    private final JdbcTemplate jdbc;
    private final CuentasDemo.Ids usuarios;
    private final Instant ahora;
    private final LocalDate hoy;
    private final LocalDate inicioPedidos;
    private final Random azar = new Random(20_261_213L);

    private final long[] insumoIds = new long[CatalogoDemo.INSUMOS.size()];
    private final Map<String, Integer> insumoPorNombre = new HashMap<>();
    private final long[] productoIds = new long[CatalogoDemo.PRODUCTOS.size()];
    private final long[] precioProducto = new long[CatalogoDemo.PRODUCTOS.size()];
    private final Map<Combo, Long> comboIds = new LinkedHashMap<>();

    private final Map<String, Deque<Long>> ids = new HashMap<>();
    private final Map<String, BigDecimal> saldos = new HashMap<>();
    private final List<Object[]> movimientos = new ArrayList<>();
    private final List<CompraDemo> compras = new ArrayList<>();
    private final Map<LocalDate, List<PedidoDemo>> pedidos = new TreeMap<>();
    private final List<Object[]> cierres = new ArrayList<>();

    GeneradorDemo(JdbcTemplate jdbc, CuentasDemo.Ids usuarios, Instant ahora) {
        this.jdbc = jdbc;
        this.usuarios = usuarios;
        this.ahora = ahora.truncatedTo(ChronoUnit.SECONDS);
        this.hoy = LocalDate.ofInstant(this.ahora, ClockConfig.ZONA_NEGOCIO);
        this.inicioPedidos = hoy.minusDays(DIAS_CON_PEDIDOS);
    }

    void cargar() {
        LocalDate inicio = hoy.minusWeeks(SEMANAS);
        escribirCatalogo(instante(inicio.minusDays(1), LocalTime.of(9, 0)));
        planificarPedidos();
        simular(inicio);
        escribirHistoria();
    }

    // =====================================================================================================
    // Catalog
    // =====================================================================================================

    private void escribirCatalogo(Instant alta) {
        for (int i = 0; i < CatalogoDemo.INSUMOS.size(); i++) {
            Insumo insumo = CatalogoDemo.INSUMOS.get(i);
            insumoIds[i] = jdbc.queryForObject("INSERT INTO insumo (nombre, unidad_base, activo, version, creado_en, "
                    + "actualizado_en) VALUES (?, ?, true, 0, ?, ?) RETURNING id", Long.class,
                    insumo.nombre(), insumo.unidad().name(), ts(alta), ts(alta));
            insumoPorNombre.put(insumo.nombre(), i);
        }

        long comun = jdbc.queryForObject("SELECT id FROM tarifa WHERE comun", Long.class);
        jdbc.update("UPDATE tarifa SET precio_unidad = ?, actualizado_en = ?, version = version + 1 WHERE id = ?",
                CatalogoDemo.PRECIO_COMUN, ts(alta), comun);
        long especial = jdbc.queryForObject("INSERT INTO tarifa (nombre, precio_unidad, comun, activo, version, "
                + "creado_en, actualizado_en) VALUES (?, ?, false, true, 0, ?, ?) RETURNING id", Long.class,
                CatalogoDemo.ESPECIAL, CatalogoDemo.PRECIO_ESPECIAL, ts(alta), ts(alta));

        for (int p = 0; p < CatalogoDemo.PRODUCTOS.size(); p++) {
            Producto producto = CatalogoDemo.PRODUCTOS.get(p);
            productoIds[p] = jdbc.queryForObject("INSERT INTO producto (nombre, activo, receta_actualizada_en, version, "
                    + "creado_en, actualizado_en, nombre_corto, orden_comanda) VALUES (?, true, ?, 0, ?, ?, ?, ?) "
                    + "RETURNING id", Long.class, producto.nombre(), ts(alta), ts(alta), ts(alta), producto.corto(), p + 1);
            jdbc.update("INSERT INTO receta (producto_id, rinde) VALUES (?, ?)", productoIds[p], producto.rinde());
            for (CatalogoDemo.Ingrediente ingrediente : producto.receta()) {
                jdbc.update("INSERT INTO receta_ingrediente (producto_id, insumo_id, cantidad) VALUES (?, ?, ?)",
                        productoIds[p], insumoIds[indiceInsumo(ingrediente.insumo())], ingrediente.cantidad());
            }
            if (producto.especial()) {
                jdbc.update("INSERT INTO producto_tarifa (producto_id, tarifa_id) VALUES (?, ?)", productoIds[p], especial);
            }
            precioProducto[p] = producto.especial() ? CatalogoDemo.PRECIO_ESPECIAL : CatalogoDemo.PRECIO_COMUN;
        }

        for (Combo combo : CatalogoDemo.COMBOS) {
            long id = jdbc.queryForObject("INSERT INTO combo (nombre, cantidad, precio, activo, version, creado_en, "
                    + "actualizado_en) VALUES (?, ?, ?, true, 0, ?, ?) RETURNING id", Long.class,
                    combo.nombre(), combo.cantidad(), combo.precio(), ts(alta), ts(alta));
            jdbc.update("INSERT INTO combo_tarifa (combo_id, tarifa_id) VALUES (?, ?)", id, comun);
            if (combo.admiteEspecial()) {
                jdbc.update("INSERT INTO combo_tarifa (combo_id, tarifa_id) VALUES (?, ?)", id, especial);
            }
            comboIds.put(combo, id);
        }

        for (CatalogoDemo.CostoFijo costo : CatalogoDemo.COSTOS_FIJOS) {
            LocalDate primero = hoy.withDayOfMonth(1).minusMonths(costo.montos().getFirst().mesesAtras());
            long id = jdbc.queryForObject("INSERT INTO costo_fijo (concepto, categoria, frecuencia, activo, version, "
                    + "creado_en, actualizado_en) VALUES (?, ?, ?, true, 0, ?, ?) RETURNING id", Long.class,
                    costo.concepto(), costo.categoria(), costo.frecuencia(), ts(instante(primero, LocalTime.of(10, 0))),
                    ts(alta));
            for (CatalogoDemo.Monto monto : costo.montos()) {
                LocalDate desde = hoy.withDayOfMonth(1).minusMonths(monto.mesesAtras());
                jdbc.update("INSERT INTO costo_fijo_monto (costo_fijo_id, monto_centavos, vigente_desde, creado_en) "
                        + "VALUES (?, ?, ?, ?)", id, monto.centavos(), desde,
                        ts(min(instante(desde, LocalTime.of(10, 0)), ahora)));
            }
        }

        // The app replaces the whole week at once (V20 seeded every day 19:00–23:00).
        jdbc.update("DELETE FROM jornada_intervalo");
        for (Intervalo intervalo : CatalogoDemo.JORNADA) {
            jdbc.update("INSERT INTO jornada_intervalo (dia, desde, hasta) VALUES (?, ?, ?)",
                    intervalo.dia(), intervalo.desde(), intervalo.hasta());
        }
    }

    // =====================================================================================================
    // Orders (planned first: the purchases are sized from them)
    // =====================================================================================================

    private enum Estado { TOMADO, EN_PREPARACION, PARA_RETIRAR, RETIRADO, CANCELADO }

    private static final class PedidoDemo {
        long id;
        int numero;
        LocalDate fecha;
        LocalTime retiraA;
        String nombre;
        Estado estado;
        String medioPago;
        Instant creado;
        Instant impreso;
        Instant cobrado;
        Instant retirado;
        Instant cancelado;
        long creadoPor;
        final int[] horno = new int[CatalogoDemo.PRODUCTOS.size()];
        final int[] frita = new int[CatalogoDemo.PRODUCTOS.size()];
        long total;
        long totalPorUnidad;
        final Map<Combo, Integer> combos = new LinkedHashMap<>();

        int cantidad(int producto) {
            return horno[producto] + frita[producto];
        }

        Instant ultimo() {
            Instant ultimo = creado;
            for (Instant i : new Instant[]{impreso, cobrado, retirado, cancelado}) {
                if (i != null && i.isAfter(ultimo)) {
                    ultimo = i;
                }
            }
            return ultimo;
        }
    }

    private void planificarPedidos() {
        for (LocalDate dia = inicioPedidos; dia.isBefore(hoy); dia = dia.plusDays(1)) {
            List<Intervalo> intervalos = intervalos(dia);
            if (intervalos.isEmpty()) {
                continue;
            }
            int cantidad = switch (dia.getDayOfWeek()) {
                case THURSDAY -> 10 + azar.nextInt(5);
                case FRIDAY -> 16 + azar.nextInt(6);
                case SATURDAY -> 20 + azar.nextInt(7);
                default -> 14 + azar.nextInt(6);
            };
            List<PedidoDemo> delDia = new ArrayList<>();
            for (int i = 0; i < cantidad; i++) {
                PedidoDemo pedido = nuevoPedido(dia);
                Intervalo intervalo = intervalos.get(azar.nextInt(intervalos.size()));
                if (azar.nextDouble() < 0.3) {
                    pedido.creado = instante(dia, enIntervalo(intervalo));
                } else {
                    pedido.retiraA = enIntervalo(intervalo);
                    LocalTime llamado = pedido.retiraA.minusMinutes(15 + azar.nextInt(46));
                    LocalTime temprano = intervalo.desde().minusMinutes(60);
                    pedido.creado = instante(dia, llamado.isBefore(temprano) ? temprano : llamado)
                            .plusSeconds(azar.nextInt(60));
                }
                delDia.add(pedido);
            }
            delDia.sort(Comparator.comparing(p -> p.creado));
            for (PedidoDemo pedido : delDia) {
                cerrarPedidoPasado(pedido);
            }
            numerar(dia, delDia);
        }
        pedidosDeHoy();
    }

    private PedidoDemo nuevoPedido(LocalDate dia) {
        PedidoDemo pedido = new PedidoDemo();
        pedido.fecha = dia;
        pedido.creadoPor = azar.nextDouble() < 0.75 ? usuarios.empleado() : usuarios.duenio();
        pedido.nombre = azar.nextDouble() < 0.5
                ? CatalogoDemo.CLIENTES.get(azar.nextInt(CatalogoDemo.CLIENTES.size())) : null;
        int empanadas = cantidadDeEmpanadas();
        int sabores = Math.min(empanadas, 1 + azar.nextInt(empanadas >= 12 ? 4 : 2));
        int[] reparto = new int[sabores];
        for (int i = 0; i < empanadas; i++) {
            reparto[i < sabores ? i : azar.nextInt(sabores)]++;
        }
        for (int cantidad : reparto) {
            int producto = sabor();
            if (azar.nextDouble() < 0.2 && cantidad >= 2) {
                int fritas = Math.max(1, cantidad / (2 + azar.nextInt(2)));
                pedido.frita[producto] += fritas;
                pedido.horno[producto] += cantidad - fritas;
            } else {
                pedido.horno[producto] += cantidad;
            }
        }
        precio(pedido);
        return pedido;
    }

    private int cantidadDeEmpanadas() {
        double r = azar.nextDouble();
        if (r < 0.25) {
            return 6;
        } else if (r < 0.6) {
            return 12;
        } else if (r < 0.75) {
            return 2 + azar.nextInt(4);
        } else if (r < 0.85) {
            return 18;
        } else if (r < 0.92) {
            return 24;
        }
        return 7 + azar.nextInt(5);
    }

    private int sabor() {
        int total = CatalogoDemo.PRODUCTOS.stream().mapToInt(Producto::peso).sum();
        int r = azar.nextInt(total);
        for (int p = 0; p < CatalogoDemo.PRODUCTOS.size(); p++) {
            r -= CatalogoDemo.PRODUCTOS.get(p).peso();
            if (r < 0) {
                return p;
            }
        }
        return 0;
    }

    /** Frozen unit prices and the cheapest combination of combos (Especial goes first into the mixed dozen). */
    private void precio(PedidoDemo pedido) {
        int comunes = 0;
        int especiales = 0;
        for (int p = 0; p < CatalogoDemo.PRODUCTOS.size(); p++) {
            pedido.totalPorUnidad += pedido.cantidad(p) * precioProducto[p];
            if (CatalogoDemo.PRODUCTOS.get(p).especial()) {
                especiales += pedido.cantidad(p);
            } else {
                comunes += pedido.cantidad(p);
            }
        }
        long mejor = pedido.totalPorUnidad;
        int[] eleccion = {0, 0, 0};
        Combo surtida = CatalogoDemo.SURTIDA;
        for (int s = 0; s * surtida.cantidad() <= comunes + especiales; s++) {
            int especialesEnSurtidas = Math.min(especiales, s * surtida.cantidad());
            int comunesEnSurtidas = s * surtida.cantidad() - especialesEnSurtidas;
            if (comunesEnSurtidas > comunes) {
                break;
            }
            int restoComunes = comunes - comunesEnSurtidas;
            for (int d = 0; d * CatalogoDemo.DOCENA.cantidad() <= restoComunes; d++) {
                int sinDocena = restoComunes - d * CatalogoDemo.DOCENA.cantidad();
                for (int m = 0; m * CatalogoDemo.MEDIA_DOCENA.cantidad() <= sinDocena; m++) {
                    int sueltas = sinDocena - m * CatalogoDemo.MEDIA_DOCENA.cantidad();
                    long total = s * surtida.precio() + d * CatalogoDemo.DOCENA.precio()
                            + m * CatalogoDemo.MEDIA_DOCENA.precio() + sueltas * CatalogoDemo.PRECIO_COMUN
                            + (especiales - especialesEnSurtidas) * CatalogoDemo.PRECIO_ESPECIAL;
                    if (total < mejor) {
                        mejor = total;
                        eleccion = new int[]{s, d, m};
                    }
                }
            }
        }
        pedido.total = mejor;
        int[] veces = eleccion;
        List<Combo> orden = List.of(CatalogoDemo.SURTIDA, CatalogoDemo.DOCENA, CatalogoDemo.MEDIA_DOCENA);
        for (int i = 0; i < orden.size(); i++) {
            if (veces[i] > 0) {
                pedido.combos.put(orden.get(i), veces[i]);
            }
        }
    }

    /** A past night: picked up and paid, or cancelled before or after printing. */
    private void cerrarPedidoPasado(PedidoDemo pedido) {
        double r = azar.nextDouble();
        if (r < 0.04) {
            pedido.estado = Estado.CANCELADO;
            pedido.cancelado = pedido.creado.plus(minutos(2, 10));
            return;
        }
        pedido.impreso = pedido.creado.plus(minutos(1, 3));
        if (r < 0.08) {
            pedido.estado = Estado.CANCELADO;
            pedido.cancelado = pedido.impreso.plus(minutos(5, 20));
            return;
        }
        pedido.estado = Estado.RETIRADO;
        Instant listo = pedido.impreso.plus(minutos(10, 25));
        Instant retiro = pedido.retiraA == null ? listo
                : instante(pedido.fecha, pedido.retiraA).plus(Duration.ofMinutes(azar.nextInt(16) - 5));
        pedido.retirado = retiro.isBefore(listo) ? listo : retiro;
        pedido.cobrado = pedido.retirado.minusSeconds(azar.nextInt(120));
        pedido.medioPago = azar.nextDouble() < 0.55 ? "MERCADO_PAGO" : "EFECTIVO";
    }

    /** Today's board: done and cancelled ones first, then one in each active state, the newest still pending. */
    private void pedidosDeHoy() {
        List<Estado> estados = List.of(Estado.RETIRADO, Estado.RETIRADO, Estado.RETIRADO, Estado.CANCELADO,
                Estado.PARA_RETIRAR, Estado.PARA_RETIRAR, Estado.EN_PREPARACION, Estado.EN_PREPARACION, Estado.TOMADO);
        Instant inicioDelDia = instante(hoy, LocalTime.MIDNIGHT);
        Instant desde = max(ahora.minus(Duration.ofMinutes(100)), inicioDelDia.plusSeconds(60));
        Instant hasta = ahora.minusSeconds(60);
        long paso = Math.max(1, Duration.between(desde, hasta).getSeconds() / estados.size());
        List<LocalTime> turnos = turnosLibresDeHoy();
        List<PedidoDemo> delDia = new ArrayList<>();
        for (int i = 0; i < estados.size(); i++) {
            PedidoDemo pedido = nuevoPedido(hoy);
            pedido.estado = estados.get(i);
            pedido.creado = desde.plusSeconds(paso * i);
            Instant tope = ahora.minusSeconds(5);
            if (pedido.estado != Estado.TOMADO) {
                pedido.impreso = min(pedido.creado.plusSeconds(30 + azar.nextInt(30)), tope);
            }
            switch (pedido.estado) {
                case RETIRADO -> {
                    pedido.retirado = min(pedido.impreso.plus(minutos(8, 15)), tope);
                    pedido.cobrado = pedido.retirado;
                    pedido.medioPago = i % 2 == 0 ? "EFECTIVO" : "MERCADO_PAGO";
                }
                case CANCELADO -> pedido.cancelado = min(pedido.impreso.plus(minutos(2, 5)), tope);
                case PARA_RETIRAR -> {
                    if (i == 4) {
                        pedido.cobrado = min(pedido.impreso.plusSeconds(60), tope);
                        pedido.medioPago = "MERCADO_PAGO";
                    }
                    pedido.retiraA = turnos.isEmpty() ? null : turnos.getFirst();
                }
                default -> pedido.retiraA = turnos.isEmpty() ? null : turnos.get(Math.min(i - 5, turnos.size() - 1));
            }
            delDia.add(pedido);
        }
        numerar(hoy, delDia);
    }

    /** Pickup times after now inside today's opening hours, every 5 minutes. */
    private List<LocalTime> turnosLibresDeHoy() {
        LocalTime ya = LocalTime.ofInstant(ahora, ClockConfig.ZONA_NEGOCIO);
        List<LocalTime> turnos = new ArrayList<>();
        if (ya.isAfter(LocalTime.of(23, 30))) {
            return turnos; // "now + 10 minutes" would wrap past midnight
        }
        for (Intervalo intervalo : intervalos(hoy)) {
            // Every 15 minutes is enough for the board; the intervals end before midnight, so no wrap-around.
            for (LocalTime t = intervalo.desde(); !t.isAfter(intervalo.hasta()); t = t.plusMinutes(15)) {
                if (t.isAfter(ya.plusMinutes(10)) && turnos.size() < 4) {
                    turnos.add(t);
                }
            }
        }
        return turnos;
    }

    private void numerar(LocalDate dia, List<PedidoDemo> delDia) {
        for (int i = 0; i < delDia.size(); i++) {
            delDia.get(i).numero = i + 1;
            delDia.get(i).id = id("pedido");
        }
        pedidos.put(dia, delDia);
    }

    // =====================================================================================================
    // Simulation, day by day
    // =====================================================================================================

    private static final class CompraDemo {
        long id;
        long codigo;
        LocalDate fecha;
        String proveedor;
        Instant creada;
        Instant actualizada;
        Long reemplazaA;
        boolean anulada;
        final Map<Integer, BigDecimal> cantidades = new LinkedHashMap<>();
        final Map<Integer, Long> costos = new LinkedHashMap<>();

        long total() {
            return costos.values().stream().mapToLong(Long::longValue).sum();
        }
    }

    private void simular(LocalDate inicio) {
        int semana = 0;
        for (LocalDate dia = inicio; !dia.isAfter(hoy); dia = dia.plusDays(1)) {
            if (dia.getDayOfWeek() == DayOfWeek.WEDNESDAY && dia.isBefore(hoy)) {
                comprasDeLaSemana(dia, semana++);
            }
            if (dia.getDayOfWeek() == DayOfWeek.SUNDAY && esSemanaSinPedidos(dia.minusDays(4)) && dia.isBefore(hoy)) {
                usoDeLaSemana(dia);
            }
            List<PedidoDemo> delDia = pedidos.get(dia);
            if (delDia != null) {
                producir(dia, delDia);
                moverPedidos(delDia);
                if (dia.isBefore(hoy)) {
                    cerrarCaja(dia, delDia);
                }
            }
        }
    }

    /** True when none of the Thursday–Sunday after this Wednesday has orders in the demo. */
    private boolean esSemanaSinPedidos(LocalDate miercoles) {
        for (int d = 1; d <= 7; d++) {
            if (pedidos.containsKey(miercoles.plusDays(d))) {
                return false;
            }
        }
        return true;
    }

    private void comprasDeLaSemana(LocalDate miercoles, int semana) {
        BigDecimal[] necesarios = esSemanaSinPedidos(miercoles)
                ? escalar(consumoSemanalPromedio(), 0.85 + azar.nextDouble() * 0.15)
                : escalar(consumoDe(empanadasPedidas(miercoles.plusDays(1), miercoles.plusDays(7))), 1.25);
        List<CompraDemo> delDia = new ArrayList<>();
        for (int mayorista = 0; mayorista < CatalogoDemo.MAYORISTAS.size(); mayorista++) {
            Map<Integer, BigDecimal> lineas = new LinkedHashMap<>();
            for (int i = 0; i < insumoIds.length; i++) {
                Insumo insumo = CatalogoDemo.INSUMOS.get(i);
                if (insumo.mayorista() != mayorista) {
                    continue;
                }
                BigDecimal falta = necesarios[i].subtract(saldo(INSUMO, insumoIds[i]));
                if (falta.signum() > 0) {
                    lineas.put(i, redondearAlPaso(falta, insumo.paso()));
                }
            }
            if (!lineas.isEmpty()) {
                Instant cuando = instante(miercoles, LocalTime.of(10, 0)).plus(Duration.ofMinutes(50L * mayorista));
                delDia.add(comprar(miercoles, cuando, mayorista, lineas));
            }
        }
        if (delDia.isEmpty()) {
            return;
        }
        // In the afternoon, after every ticket of the day: one fixed, one that had been loaded twice voided.
        if (semana == 1) {
            corregir(delDia.getFirst(), instante(miercoles, LocalTime.of(16, 0)));
        } else if (semana == 2) {
            CompraDemo original = delDia.getFirst();
            CompraDemo repetida = comprar(miercoles, instante(miercoles, LocalTime.of(16, 30)),
                    CatalogoDemo.MAYORISTAS.indexOf(original.proveedor), original.cantidades);
            anular(repetida, instante(miercoles, LocalTime.of(16, 50)));
        }
    }

    private CompraDemo comprar(LocalDate fecha, Instant cuando, int mayorista, Map<Integer, BigDecimal> lineas) {
        CompraDemo compra = new CompraDemo();
        compra.id = id("compra");
        compra.codigo = jdbc.queryForObject("SELECT nextval('compra_codigo_seq')", Long.class);
        compra.fecha = fecha;
        compra.proveedor = CatalogoDemo.MAYORISTAS.get(mayorista);
        compra.creada = cuando;
        compra.actualizada = cuando;
        lineas.forEach((i, cantidad) -> {
            compra.cantidades.put(i, cantidad);
            compra.costos.put(i, costo(i, cantidad, fecha));
        });
        compras.add(compra);
        compra.cantidades.forEach((i, cantidad) -> mover(INSUMO, insumoIds[i], cantidad, null, "COMPRA", compra, null,
                null, null, usuarios.duenio(), cuando));
        return compra;
    }

    /** An edit: the first line gets 2 more purchase units; a new version with the same code, one net movement. */
    private void corregir(CompraDemo original, Instant cuando) {
        CompraDemo nueva = new CompraDemo();
        nueva.id = id("compra");
        nueva.codigo = original.codigo;
        nueva.fecha = original.fecha;
        nueva.proveedor = original.proveedor;
        nueva.creada = cuando;
        nueva.actualizada = cuando;
        nueva.reemplazaA = original.id;
        int corregido = original.cantidades.keySet().iterator().next();
        BigDecimal extra = BigDecimal.valueOf(2L * CatalogoDemo.INSUMOS.get(corregido).unidad().factor);
        original.cantidades.forEach((i, cantidad) -> {
            BigDecimal nuevaCantidad = i == corregido ? cantidad.add(extra) : cantidad;
            nueva.cantidades.put(i, nuevaCantidad);
            nueva.costos.put(i, i == corregido
                    ? BigDecimal.valueOf(original.costos.get(i)).multiply(nuevaCantidad)
                            .divide(cantidad, 0, RoundingMode.HALF_UP).longValueExact()
                    : original.costos.get(i));
        });
        original.anulada = true;
        original.actualizada = cuando;
        compras.add(nueva);
        mover(INSUMO, insumoIds[corregido], extra, null, "CORRECCION_COMPRA", nueva, null, null, null,
                usuarios.duenio(), cuando);
    }

    /** Voiding takes back what is left of each line (never below zero). */
    private void anular(CompraDemo compra, Instant cuando) {
        compra.anulada = true;
        compra.actualizada = cuando;
        compra.cantidades.forEach((i, cantidad) -> {
            BigDecimal quitado = saldo(INSUMO, insumoIds[i]).min(cantidad);
            BigDecimal solicitada = quitado.compareTo(cantidad) < 0 ? cantidad.negate() : null;
            mover(INSUMO, insumoIds[i], quitado.negate(), solicitada, "ANULACION_COMPRA", compra, null, null, null,
                    usuarios.duenio(), cuando);
        });
    }

    /** Before orders were taken in the panel, the owner wrote down each Sunday what the week used. */
    private void usoDeLaSemana(LocalDate domingo) {
        BigDecimal[] promedio = consumoSemanalPromedio();
        Instant cuando = instante(domingo, LocalTime.of(23, 30));
        for (int i = 0; i < insumoIds.length; i++) {
            BigDecimal usado = promedio[i].multiply(BigDecimal.valueOf(0.85 + azar.nextDouble() * 0.15))
                    .setScale(0, RoundingMode.DOWN).min(saldo(INSUMO, insumoIds[i]));
            if (usado.signum() > 0) {
                mover(INSUMO, insumoIds[i], usado.negate(), null, "EGRESO_MANUAL", null, null, null, "Uso de la semana",
                        usuarios.duenio(), cuando);
            }
        }
    }

    /**
     * The morning batch with "Usar insumos actuales": the dozens the printed orders need beyond what is left.
     * A short supply is bought first (a restock from its wholesaler), so the batch never fails.
     */
    private void producir(LocalDate dia, List<PedidoDemo> delDia) {
        int[] faltan = new int[productoIds.length];
        for (PedidoDemo pedido : delDia) {
            if (pedido.impreso != null) {
                for (int p = 0; p < productoIds.length; p++) {
                    faltan[p] += pedido.cantidad(p);
                }
            }
        }
        int[] lote = new int[productoIds.length];
        for (int p = 0; p < productoIds.length; p++) {
            BigDecimal falta = BigDecimal.valueOf(faltan[p]).subtract(saldo(PRODUCTO, productoIds[p]));
            if (falta.signum() > 0) {
                lote[p] = redondearAlPaso(falta, 12).intValueExact();
            }
        }
        Instant primero = delDia.stream().map(p -> p.creado).min(Comparator.naturalOrder()).orElseThrow();
        Instant cuando = max(primero.minus(Duration.ofMinutes(90)), instante(dia, LocalTime.MIDNIGHT).plusSeconds(10));

        List<Map<Integer, BigDecimal>> consumos = new ArrayList<>();
        BigDecimal[] total = ceros();
        for (int p = 0; p < productoIds.length; p++) {
            Map<Integer, BigDecimal> consumo = necesariosPara(p, lote[p]);
            consumos.add(consumo);
            consumo.forEach((i, c) -> total[i] = total[i].add(c));
        }
        reponerFaltantes(dia, cuando.minusSeconds(5), total);

        for (int p = 0; p < productoIds.length; p++) {
            if (lote[p] == 0) {
                continue;
            }
            Producto producto = CatalogoDemo.PRODUCTOS.get(p);
            long ingreso = mover(PRODUCTO, productoIds[p], BigDecimal.valueOf(lote[p]), null, "PRODUCCION", null, null,
                    null, "Producción del día", usuarios.duenio(), cuando);
            String motivo = lote[p] + " × " + producto.nombre();
            consumos.get(p).forEach((i, c) -> mover(INSUMO, insumoIds[i], c.negate(), null, "CONSUMO_PRODUCCION",
                    null, ingreso, null, motivo, usuarios.duenio(), cuando));
        }
    }

    private void reponerFaltantes(LocalDate dia, Instant cuando, BigDecimal[] necesarios) {
        for (int mayorista = 0; mayorista < CatalogoDemo.MAYORISTAS.size(); mayorista++) {
            Map<Integer, BigDecimal> lineas = new LinkedHashMap<>();
            for (int i = 0; i < insumoIds.length; i++) {
                Insumo insumo = CatalogoDemo.INSUMOS.get(i);
                BigDecimal falta = necesarios[i].subtract(saldo(INSUMO, insumoIds[i]));
                if (insumo.mayorista() == mayorista && falta.signum() > 0) {
                    lineas.put(i, redondearAlPaso(falta.multiply(BigDecimal.valueOf(1.5)), insumo.paso()));
                }
            }
            if (!lineas.isEmpty()) {
                comprar(dia, cuando, mayorista, lineas);
            }
        }
    }

    /** Printing takes the order's empanadas; cancelling a printed one gives them back; in time order. */
    private void moverPedidos(List<PedidoDemo> delDia) {
        record Evento(Instant cuando, PedidoDemo pedido, boolean devolucion) { }
        List<Evento> eventos = new ArrayList<>();
        for (PedidoDemo pedido : delDia) {
            if (pedido.impreso != null) {
                eventos.add(new Evento(pedido.impreso, pedido, false));
                if (pedido.cancelado != null) {
                    eventos.add(new Evento(pedido.cancelado, pedido, true));
                }
            }
        }
        eventos.sort(Comparator.comparing(Evento::cuando));
        for (Evento evento : eventos) {
            PedidoDemo pedido = evento.pedido();
            String motivo = "Pedido N° " + pedido.numero + (evento.devolucion() ? " cancelado" : "");
            for (int p = 0; p < productoIds.length; p++) {
                int cantidad = pedido.cantidad(p);
                if (cantidad > 0) {
                    BigDecimal c = BigDecimal.valueOf(evento.devolucion() ? cantidad : -cantidad);
                    mover(PRODUCTO, productoIds[p], c, null, evento.devolucion() ? "CANCELACION_PEDIDO" : "PEDIDO",
                            null, null, pedido.id, motivo, pedido.creadoPor, evento.cuando());
                }
            }
        }
    }

    /** What the owner counted at the end of the night; now and then the cash is a little off. */
    private void cerrarCaja(LocalDate dia, List<PedidoDemo> delDia) {
        long mp = 0;
        long efectivo = 0;
        for (PedidoDemo pedido : delDia) {
            if ("MERCADO_PAGO".equals(pedido.medioPago)) {
                mp += pedido.total;
            } else if ("EFECTIVO".equals(pedido.medioPago)) {
                efectivo += pedido.total;
            }
        }
        long contadoEfectivo = efectivo;
        String nota = null;
        double r = azar.nextDouble();
        if (r < 0.15 && efectivo >= 100_000) {
            contadoEfectivo -= 50_000;
            nota = "Faltó cambio en la caja";
        } else if (r < 0.22) {
            contadoEfectivo += 20_000;
            nota = "Sobró una propina";
        }
        Instant ultimo = delDia.stream().map(PedidoDemo::ultimo).max(Comparator.naturalOrder()).orElseThrow();
        cierres.add(new Object[]{dia, mp, efectivo, mp, contadoEfectivo, 0L, contadoEfectivo - efectivo, nota,
                usuarios.duenio(), ts(ultimo.plus(Duration.ofMinutes(15)))});
    }

    // =====================================================================================================
    // Writing the history
    // =====================================================================================================

    private void escribirHistoria() {
        List<Object[]> filasCompras = new ArrayList<>();
        List<Object[]> items = new ArrayList<>();
        for (CompraDemo compra : compras) {
            filasCompras.add(new Object[]{compra.id, compra.fecha, compra.proveedor, compra.anulada, usuarios.duenio(),
                    ts(compra.creada), ts(compra.actualizada), compra.reemplazaA, compra.total(), compra.codigo});
            compra.cantidades.forEach((i, cantidad) ->
                    items.add(new Object[]{compra.id, insumoIds[i], cantidad, compra.costos.get(i)}));
        }
        jdbc.batchUpdate("INSERT INTO compra (id, fecha, proveedor, origen, anulada, registrada_por, creado_en, "
                + "actualizado_en, reemplaza_a, total_centavos, codigo) VALUES (?, ?, ?, 'MANUAL', ?, ?, ?, ?, ?, ?, ?)",
                filasCompras);
        jdbc.batchUpdate("INSERT INTO compra_item (compra_id, insumo_id, cantidad, costo_centavos) VALUES (?, ?, ?, ?)",
                items);
        costosVigentes();

        List<Object[]> filasPedidos = new ArrayList<>();
        List<Object[]> lineas = new ArrayList<>();
        List<Object[]> combos = new ArrayList<>();
        List<Object[]> numeros = new ArrayList<>();
        pedidos.forEach((dia, delDia) -> {
            numeros.add(new Object[]{dia, delDia.size()});
            for (PedidoDemo p : delDia) {
                filasPedidos.add(new Object[]{p.id, p.numero, p.fecha, p.retiraA, p.nombre, p.estado.name(),
                        p.cobrado == null ? "SIN_PAGAR" : "PAGADO", p.medioPago, p.total, p.totalPorUnidad,
                        ts(p.impreso), ts(p.cobrado), ts(p.retirado), ts(p.cancelado), p.creadoPor, ts(p.creado),
                        ts(p.ultimo())});
                for (int i = 0; i < productoIds.length; i++) {
                    if (p.cantidad(i) > 0) {
                        Producto producto = CatalogoDemo.PRODUCTOS.get(i);
                        lineas.add(new Object[]{p.id, productoIds[i], producto.nombre(), producto.corto(), p.horno[i],
                                p.frita[i], precioProducto[i]});
                    }
                }
                p.combos.forEach((combo, veces) -> combos.add(new Object[]{p.id, comboIds.get(combo), combo.nombre(),
                        combo.cantidad(), combo.precio(), veces}));
            }
        });
        jdbc.batchUpdate("INSERT INTO pedido (id, numero_del_dia, fecha, canal, retira_a, nombre, estado, pago, "
                + "medio_pago, total_centavos, total_por_unidad_centavos, usar_combos, impreso_en, cobrado_en, "
                + "retirado_en, cancelado_en, creado_por, version, creado_en, actualizado_en) "
                + "VALUES (?, ?, ?, 'MANUAL', ?, ?, ?, ?, ?, ?, ?, true, ?, ?, ?, ?, ?, 0, ?, ?)", filasPedidos);
        jdbc.batchUpdate("INSERT INTO pedido_linea (pedido_id, producto_id, nombre, nombre_corto, horno, frita, "
                + "precio_unidad_centavos) VALUES (?, ?, ?, ?, ?, ?, ?)", lineas);
        jdbc.batchUpdate("INSERT INTO pedido_combo (pedido_id, combo_id, nombre, cantidad, precio_centavos, veces) "
                + "VALUES (?, ?, ?, ?, ?, ?)", combos);
        jdbc.batchUpdate("INSERT INTO pedido_numero_dia (fecha, ultimo) VALUES (?, ?)", numeros);
        jdbc.batchUpdate("INSERT INTO cierre_caja (fecha, esperado_mp, esperado_efectivo, contado_mp, contado_efectivo, "
                + "diferencia_mp, diferencia_efectivo, nota, cerrado_por, creado_en) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                cierres);

        // Balance rows first: every movement points to its item's balance (V12).
        List<Object[]> filasSaldos = new ArrayList<>();
        saldos.forEach((clave, cantidad) -> {
            String[] partes = clave.split(":");
            filasSaldos.add(new Object[]{partes[0], Long.parseLong(partes[1]), cantidad});
        });
        jdbc.batchUpdate("INSERT INTO saldo_stock (tipo_item, item_id, cantidad, version) VALUES (?, ?, ?, 0)",
                filasSaldos);
        jdbc.batchUpdate("INSERT INTO movimiento_stock (id, tipo_item, item_id, tipo, origen, cantidad, solicitada, "
                + "saldo, compra_id, compra_codigo, lote_id, pedido_id, motivo, registrado_por, registrado_en) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", movimientos);
    }

    /** Replacement cost: each supply costs what its latest valid purchase line cost per base unit. */
    private void costosVigentes() {
        Map<Integer, CompraDemo> ultima = new HashMap<>();
        for (CompraDemo compra : compras) {
            if (compra.anulada) {
                continue;
            }
            compra.cantidades.keySet().forEach(i -> ultima.merge(i, compra, (a, b) ->
                    b.fecha.isAfter(a.fecha) || (b.fecha.equals(a.fecha) && b.id > a.id) ? b : a));
        }
        ultima.forEach((i, compra) -> jdbc.update("UPDATE insumo SET costo_unitario = ?, costo_actualizado_en = ?, "
                + "actualizado_en = ? WHERE id = ?", BigDecimal.valueOf(compra.costos.get(i))
                .divide(compra.cantidades.get(i), ESCALA_COSTO, RoundingMode.HALF_EVEN), ts(compra.creada),
                ts(compra.creada), insumoIds[i]));
    }

    // =====================================================================================================
    // Ledger
    // =====================================================================================================

    /**
     * Applies one movement to the in-memory balance and records it with the balance after it.
     *
     * @return the movement id (a batch's supplies point to it)
     */
    private long mover(String tipo, long itemId, BigDecimal cantidad, BigDecimal solicitada, String origen,
                       CompraDemo compra, Long lote, Long pedido, String motivo, long usuario, Instant cuando) {
        String clave = tipo + ":" + itemId;
        BigDecimal saldo = saldos.getOrDefault(clave, BigDecimal.ZERO).add(cantidad).setScale(ESCALA_STOCK,
                RoundingMode.UNNECESSARY);
        if (saldo.signum() < 0) {
            throw new IllegalStateException("La demo dejaría el stock de " + clave + " en " + saldo);
        }
        saldos.put(clave, saldo);
        long id = id("movimiento_stock");
        movimientos.add(new Object[]{id, tipo, itemId, cantidad.signum() > 0 ? "INGRESO" : "EGRESO", origen, cantidad,
                solicitada, saldo, compra == null ? null : compra.id, compra == null ? null : "CO-" + compra.codigo, lote,
                pedido, motivo, usuario, ts(cuando)});
        return id;
    }

    private BigDecimal saldo(String tipo, long itemId) {
        return saldos.getOrDefault(tipo + ":" + itemId, BigDecimal.ZERO);
    }

    /** Ids from the table's own identity sequence, fetched in blocks, in increasing order. */
    private long id(String tabla) {
        Deque<Long> libres = ids.computeIfAbsent(tabla, t -> new ArrayDeque<>());
        if (libres.isEmpty()) {
            List<Long> bloque = new ArrayList<>(jdbc.queryForList("SELECT nextval(pg_get_serial_sequence(?, 'id')) "
                    + "FROM generate_series(1, 200)", Long.class, tabla));
            bloque.sort(Comparator.naturalOrder());
            libres.addAll(bloque);
        }
        return libres.removeFirst();
    }

    // =====================================================================================================
    // Quantities and prices
    // =====================================================================================================

    /** Each supply a batch of {@code cantidad} takes: recipe quantity × cantidad / yield, at the ledger's scale. */
    private Map<Integer, BigDecimal> necesariosPara(int producto, int cantidad) {
        Map<Integer, BigDecimal> necesarios = new TreeMap<>(Comparator.comparingLong(i -> insumoIds[i]));
        if (cantidad == 0) {
            return necesarios;
        }
        Producto p = CatalogoDemo.PRODUCTOS.get(producto);
        for (CatalogoDemo.Ingrediente ingrediente : p.receta()) {
            BigDecimal necesario = BigDecimal.valueOf(ingrediente.cantidad()).multiply(BigDecimal.valueOf(cantidad))
                    .divide(BigDecimal.valueOf(p.rinde()), ESCALA_STOCK, RoundingMode.HALF_UP);
            if (necesario.signum() > 0) {
                necesarios.put(indiceInsumo(ingrediente.insumo()), necesario);
            }
        }
        return necesarios;
    }

    /** Empanadas ordered per product between two dates (inclusive), up to today. */
    private int[] empanadasPedidas(LocalDate desde, LocalDate hasta) {
        int[] cantidades = new int[productoIds.length];
        pedidos.forEach((dia, delDia) -> {
            if (!dia.isBefore(desde) && !dia.isAfter(hasta)) {
                delDia.forEach(pedido -> {
                    for (int p = 0; p < cantidades.length; p++) {
                        cantidades[p] += pedido.cantidad(p);
                    }
                });
            }
        });
        return cantidades;
    }

    private BigDecimal[] consumoDe(int[] empanadas) {
        BigDecimal[] consumo = ceros();
        for (int p = 0; p < empanadas.length; p++) {
            necesariosPara(p, empanadas[p]).forEach((i, c) -> consumo[i] = consumo[i].add(c));
        }
        return consumo;
    }

    /** What an average week of the order history uses. */
    private BigDecimal[] consumoSemanalPromedio() {
        BigDecimal[] total = consumoDe(empanadasPedidas(inicioPedidos, hoy));
        BigDecimal semanas = BigDecimal.valueOf(DIAS_CON_PEDIDOS + 1).divide(BigDecimal.valueOf(7), 4, RoundingMode.HALF_UP);
        for (int i = 0; i < total.length; i++) {
            total[i] = total[i].divide(semanas, ESCALA_STOCK, RoundingMode.HALF_UP);
        }
        return total;
    }

    /**
     * Centavos for a purchase line: today's price per kg / l / u deflated ~3 % a month back to {@code fecha},
     * ±1 % from one ticket to the next, rounded to whole pesos.
     */
    private long costo(int insumo, BigDecimal cantidadBase, LocalDate fecha) {
        Insumo i = CatalogoDemo.INSUMOS.get(insumo);
        double meses = ChronoUnit.DAYS.between(fecha, hoy) / 30.0;
        double precio = i.precioHoy() / Math.pow(1 + INFLACION_MENSUAL, meses) * (0.99 + azar.nextDouble() * 0.02);
        long precioPesos = Math.max(100, Math.round(precio / 100.0) * 100);
        return cantidadBase.multiply(BigDecimal.valueOf(precioPesos))
                .divide(BigDecimal.valueOf(i.unidad().factor), 0, RoundingMode.HALF_UP).longValueExact();
    }

    private static BigDecimal redondearAlPaso(BigDecimal cantidad, int paso) {
        BigDecimal p = BigDecimal.valueOf(paso);
        return cantidad.divide(p, 0, RoundingMode.CEILING).multiply(p);
    }

    private BigDecimal[] escalar(BigDecimal[] valores, double factor) {
        BigDecimal[] escalados = new BigDecimal[valores.length];
        for (int i = 0; i < valores.length; i++) {
            escalados[i] = valores[i].multiply(BigDecimal.valueOf(factor));
        }
        return escalados;
    }

    private BigDecimal[] ceros() {
        BigDecimal[] ceros = new BigDecimal[insumoIds.length];
        java.util.Arrays.fill(ceros, BigDecimal.ZERO);
        return ceros;
    }

    private int indiceInsumo(String nombre) {
        Integer i = insumoPorNombre.get(nombre);
        if (i == null) {
            throw new IllegalStateException("La receta demo usa un insumo que no existe: " + nombre);
        }
        return i;
    }

    // =====================================================================================================
    // Time
    // =====================================================================================================

    private static List<Intervalo> intervalos(LocalDate dia) {
        return CatalogoDemo.JORNADA.stream().filter(i -> i.dia() == dia.getDayOfWeek().getValue()).toList();
    }

    /** A 5-minute mark inside the interval. */
    private LocalTime enIntervalo(Intervalo intervalo) {
        long marcas = Duration.between(intervalo.desde(), intervalo.hasta()).toMinutes() / 5;
        return intervalo.desde().plusMinutes(5L * azar.nextInt((int) marcas + 1));
    }

    private Duration minutos(int desde, int hasta) {
        return Duration.ofSeconds(60L * desde + azar.nextInt(60 * (hasta - desde) + 1));
    }

    private static Instant instante(LocalDate dia, LocalTime hora) {
        return dia.atTime(hora).atZone(ClockConfig.ZONA_NEGOCIO).toInstant();
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static Instant max(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static OffsetDateTime ts(Instant instante) {
        return instante == null ? null : instante.atOffset(ZoneOffset.UTC);
    }
}
