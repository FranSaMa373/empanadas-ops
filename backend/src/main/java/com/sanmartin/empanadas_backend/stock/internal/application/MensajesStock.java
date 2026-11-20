package com.sanmartin.empanadas_backend.stock.internal.application;

import com.sanmartin.empanadas_backend.abastecimiento.CostoInsumo;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.stock.InsumoFaltantePedido;
import com.sanmartin.empanadas_backend.stock.internal.domain.StockInsuficiente;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Every text the stock commands show the user, built from the data the exceptions carry. One place,
 * so a second channel (the owner's bot) can word them differently without touching the rules.
 */
public final class MensajesStock {

    static final String SIN_RECETA = "No se puede agregar stock a un producto sin receta";
    static final String UNIDADES = "u";

    private MensajesStock() { }

    /**
     * The detail of a failed line when the user sent a list ("Línea 2: …"). In a list the line
     * number alone does not say which product has no recipe, so its name is added.
     */
    public static String enLinea(ErrorEnLinea error) {
        RuntimeException causa = error.getCausa();
        String texto = causa instanceof ProductoSinReceta sinReceta
                ? "%s ('%s')".formatted(SIN_RECETA, sinReceta.getProducto())
                : causa.getMessage();
        return "Línea %d: %s".formatted(error.getIndice() + 1, texto);
    }

    static String stockInsuficiente(ItemDeLinea item, StockInsuficiente e) {
        return "No hay stock suficiente de '%s': hay %s y se quieren egresar %s"
                .formatted(item.nombre(), item.formato(e.getDisponible()), item.formato(e.getPedido()));
    }

    /** One supply a batch of empanadas cannot take: "Queso (se necesitan 300 g, hay 100 g)". */
    static String insumoFaltante(CostoInsumo insumo, StockInsuficiente e) {
        String unidad = unidad(insumo.unidadBase());
        return "%s (se necesitan %s, hay %s)".formatted(insumo.nombre(),
                formato(e.getPedido(), unidad), formato(e.getDisponible(), unidad));
    }

    static String insumosInsuficientes(String lote, List<String> faltantes) {
        return "No alcanzan los insumos para %s: %s. Si querés cargarlas igual, destildá \"Usar insumos actuales\"."
                .formatted(lote, String.join("; ", faltantes));
    }

    static String stockCambiado(ItemDeLinea item, BigDecimal actual) {
        return "El stock de '%s' cambió mientras lo editabas: ahora hay %s. Revisá el número y volvé a intentar."
                .formatted(item.nombre(), item.formato(actual));
    }

    /** "3 × Carne": the motivo of the supplies an empanada batch spent. */
    static String lote(BigDecimal cantidad, String producto) {
        return "%s × %s".formatted(cantidad.stripTrailingZeros().toPlainString(), producto);
    }

    /** The motivo of an order's movements: "Pedido N° 37". */
    static String pedido(int numeroDelDia) {
        return "Pedido N° %d".formatted(numeroDelDia);
    }

    static String pedidoCancelado(int numeroDelDia) {
        return pedido(numeroDelDia) + " cancelado";
    }

    /** "Verdura no tiene receta: se sumaron 2 para el pedido sin descontar insumos". */
    static String avisoSinReceta(String producto, BigDecimal producidas) {
        return "%s no tiene receta: se sumaron %s para el pedido sin descontar insumos"
                .formatted(producto, producidas.stripTrailingZeros().toPlainString());
    }

    /**
     * "Carne: se produjeron 3 para el pedido y no alcanzaron los insumos: Queso (se necesitaban
     * 300 g, se descontaron 100 g)".
     */
    static String avisoInsumosFaltantes(String producto, BigDecimal producidas, List<InsumoFaltantePedido> faltantes) {
        String detalle = faltantes.stream()
                .map(f -> "%s (se necesitaban %s, se descontaron %s)".formatted(f.insumo(),
                        formato(f.necesario(), f.unidad()), formato(f.descontado(), f.unidad())))
                .collect(Collectors.joining("; "));
        return "%s: se produjeron %s para el pedido y no alcanzaron los insumos: %s"
                .formatted(producto, producidas.stripTrailingZeros().toPlainString(), detalle);
    }

    static String unidad(UnidadBase unidadBase) {
        return switch (unidadBase) {
            case GRAMO -> "g";
            case MILILITRO -> "ml";
            case UNIDAD -> UNIDADES;
        };
    }

    /** "1000 g", "416.6667 g", "3 u": no trailing zeros, never scientific notation. */
    static String formato(BigDecimal cantidad, String unidad) {
        return cantidad.stripTrailingZeros().toPlainString() + " " + unidad;
    }
}
