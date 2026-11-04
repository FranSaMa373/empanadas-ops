package com.sanmartin.empanadas_backend.abastecimiento.internal.web;

import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.Insumo;
import com.sanmartin.empanadas_backend.abastecimiento.internal.domain.UnidadBase;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * costoUnitario: centavos per base unit; null until the first purchase.
 * activo: false = soft-deleted (only listed with the estado filter).
 * version: send it back when editing (PUT); a stale one is a 409.
 */
public record InsumoResponse(
        @NotNull Long id,
        @NotNull String nombre,
        @NotNull UnidadBase unidadBase,
        BigDecimal costoUnitario,
        Instant costoActualizadoEn,
        @NotNull Boolean activo,
        @NotNull Long version) {

    static InsumoResponse de(Insumo i) {
        return new InsumoResponse(i.getId(), i.getNombre(), i.getUnidadBase(),
                i.getCostoUnitario(), i.getCostoActualizadoEn(), i.isActivo(), i.getVersion());
    }
}
