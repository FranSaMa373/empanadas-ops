package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import com.sanmartin.empanadas_backend.abastecimiento.UnidadBase;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/**
 * costoUnitario: centavos per base unit; null until the first purchase.
 * activo: false = soft-deleted (only listed with the estado filter).
 * version: send it back when editing (PUT); a stale one is a 409.
 * unidadEditable: false once the supply has a purchase (even voided) or a stock movement; the PUT
 * would then refuse a unit change, so the form disables it.
 */
public record InsumoResponse(
        @NotNull Long id,
        @NotNull String nombre,
        @NotNull UnidadBase unidadBase,
        BigDecimal costoUnitario,
        Instant costoActualizadoEn,
        @NotNull Boolean activo,
        @NotNull Long version,
        @NotNull Boolean unidadEditable) {

    /** {@code unidadesFijas}: ids whose unit can no longer change (see {@code UnidadesFijas}). */
    static InsumoResponse de(Insumo i, Set<Long> unidadesFijas) {
        return new InsumoResponse(i.getId(), i.getNombre(), i.getUnidadBase(),
                i.getCostoUnitario(), i.getCostoActualizadoEn(), i.isActivo(), i.getVersion(),
                !unidadesFijas.contains(i.getId()));
    }
}
