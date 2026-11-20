package com.sanmartin.empanadas_backend.productos.internal.application.query;

import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import com.sanmartin.empanadas_backend.productos.EstadoCosto;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A product with its recipe (null when it has none) and its direct cost.
 *
 * @param nombreCorto   abbreviation printed in the comanda; null = the comanda prints the name
 * @param ordenComanda  position of the product in the comanda, from 1
 * @param version       send it back on every change; a stale one is a 409
 * @param costoCentavos direct cost of one empanada; null unless estadoCosto is COMPLETO
 */
public record ProductoDetalle(@NotNull Long id,
                              @NotNull String nombre,
                              String nombreCorto,
                              @NotNull Integer ordenComanda,
                              @NotNull Boolean activo,
                              @NotNull Long version,
                              Receta receta,
                              Instant recetaActualizadaEn,
                              @NotNull EstadoCosto estadoCosto,
                              Long costoCentavos,
                              @NotNull Integer insumosSinCosto) {

    public record Receta(@NotNull Integer rinde, @NotNull List<Ingrediente> ingredientes) { }

    /**
     * @param costoUnitario    centavos per base unit; null = never bought
     * @param subtotalCentavos cantidad × costoUnitario for the whole batch, rounded for display only
     *                         (the product cost is rounded once, from the exact values)
     * @param insumoActivo     false = the supply was deactivated after being put in the recipe
     */
    public record Ingrediente(@NotNull Long insumoId,
                              @NotNull String nombre,
                              @NotNull UnidadBase unidadBase,
                              @NotNull BigDecimal cantidad,
                              BigDecimal costoUnitario,
                              Long subtotalCentavos,
                              @NotNull Boolean insumoActivo) { }
}
